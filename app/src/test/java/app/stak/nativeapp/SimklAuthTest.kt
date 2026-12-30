package app.stak.nativeapp

import app.stak.nativeapp.data.cloud.cloudBackupKey
import app.stak.nativeapp.data.net.SimklClient
import app.stak.nativeapp.data.net.SimklHttp
import app.stak.nativeapp.data.net.SimklHttpResult
import app.stak.nativeapp.data.simkl.SimklAuth
import app.stak.nativeapp.data.simkl.SimklError
import app.stak.nativeapp.data.simkl.SimklGateway
import app.stak.nativeapp.data.simkl.SimklPollResult
import app.stak.nativeapp.data.simkl.SimklSettings
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SimklAuthTest {
    private class MemorySettings : SimklSettings {
        var access: String? = null
        var refresh: String? = null
        var expires: Long = 0
        var scope: String? = null
        override fun accessToken(): String? = access
        override fun refreshToken(): String? = refresh
        override fun tokenExpiresAt(): Long = expires
        override fun tokenScope(): String? = scope
        override fun saveTokens(accessToken: String, refreshToken: String, expiresAt: Long, scope: String) {
            access = accessToken; refresh = refreshToken; expires = expiresAt; this.scope = scope
        }
        override fun clearTokens() { access = null; refresh = null; expires = 0; scope = null }
        override var rewatchEnabled: Boolean = false
        override var lastSyncAttempt: Long = 0
        override var backfillState: String? = null
        override var jellyfinMirrorCheckpoint: Long = 0
        override var unwatchTombstones: String? = null
    }

    private class FakeHttp(var handler: (method: String, url: String, headers: Map<String, String>, body: String?) -> SimklHttpResult) : SimklHttp {
        val calls = mutableListOf<Triple<String, String, String?>>()
        override suspend fun execute(method: String, url: String, headers: Map<String, String>, body: String?, contentType: String?): SimklHttpResult {
            calls += Triple(method, url, body)
            return handler(method, url, headers, body)
        }
    }

    private val tokenJson = """{"access_token":"simkl_at_new","refresh_token":"simkl_rt_ref","scope":"media:read media:write","expires_in":604800}"""

    @Test fun deviceFlowRequestsWriteScopeAndStoresTokens() = runBlocking {
        val settings = MemorySettings()
        val http = FakeHttp { _, url, _, _ ->
            if (url.contains("/oauth2/device")) SimklHttpResult(200, """{"device_code":"dev","user_code":"ABCD-EFGH","verification_uri":"https://simkl.com/pin","verification_uri_complete":"https://simkl.com/pin?user_code=ABCD-EFGH","expires_in":900,"interval":5}""")
            else SimklHttpResult(200, tokenJson)
        }
        val client = SimklClient(http, "client", "stak", "1.0")
        val auth = SimklAuth(client, settings) { 1_000_000L }
        val code = auth.startDeviceFlow()
        assertEquals("ABCD-EFGH", code.userCode)
        assertTrue(http.calls.first().third.orEmpty().contains("media%3Awrite"))
        val poll = auth.pollDevice("dev")
        assertTrue(poll is SimklPollResult.Tokens)
        assertEquals("simkl_at_new", settings.access)
        assertEquals("simkl_rt_ref", settings.refresh)
        assertEquals(1_000_000L + 604800_000L, settings.expires)
        assertTrue(auth.scopeHasWrite())
    }

    @Test fun pollHandlesPendingSlowDownExpiredAndInvalidClient() = runBlocking {
        val settings = MemorySettings()
        val responses = ArrayDeque(listOf(
            SimklHttpResult(400, """{"error":"authorization_pending"}"""),
            SimklHttpResult(400, """{"error":"slow_down"}"""),
            SimklHttpResult(400, """{"error":"expired_token"}"""),
            SimklHttpResult(401, """{"error":"invalid_client"}"""),
        ))
        val http = FakeHttp { _, _, _, _ -> responses.removeFirst() }
        val auth = SimklAuth(SimklClient(http, "client"), settings)
        assertEquals(SimklPollResult.Pending, auth.pollDevice("d"))
        assertEquals(SimklPollResult.SlowDown, auth.pollDevice("d"))
        assertEquals(SimklPollResult.Expired, auth.pollDevice("d"))
        assertEquals(SimklPollResult.InvalidClient, auth.pollDevice("d"))
    }

    @Test fun missingWriteScopeIsRejectedAndNotStored() = runBlocking {
        val settings = MemorySettings()
        val http = FakeHttp { _, _, _, _ -> SimklHttpResult(200, """{"access_token":"a","refresh_token":"r","scope":"media:read","expires_in":100}""") }
        val auth = SimklAuth(SimklClient(http, "client"), settings)
        try {
            auth.pollDevice("d")
            fail("expected InsufficientScope")
        } catch (expected: SimklError.InsufficientScope) {
            assertEquals(null, settings.access)
        }
    }

    @Test fun gatewayRefreshesOnceOn401AndRetries() = runBlocking {
        val settings = MemorySettings().apply { access = "old"; refresh = "rt"; expires = Long.MAX_VALUE / 2; scope = "media:read media:write" }
        var activityCalls = 0
        val http = FakeHttp { _, url, headers, _ ->
            when {
                url.contains("/oauth2/token") -> SimklHttpResult(200, tokenJson)
                url.contains("/sync/activities") -> {
                    activityCalls++
                    if (activityCalls == 1) SimklHttpResult(401, """{"error":"invalid_token"}""")
                    else SimklHttpResult(200, """{"all":"2026-01-01T00:00:00Z"}""")
                }
                else -> SimklHttpResult(200, "{}")
            }
        }
        val client = SimklClient(http, "client")
        val auth = SimklAuth(client, settings)
        val gateway = SimklGateway(client, auth)
        val result = gateway.read { token -> client.activities(token) }
        assertEquals("2026-01-01T00:00:00Z", result.get("all").asString)
        assertEquals(2, activityCalls)
        assertEquals("simkl_at_new", settings.access)
    }

    @Test fun clientAddsRequiredParamsAndMapsErrors() = runBlocking {
        var lastUrl = ""
        var lastHeaders: Map<String, String> = emptyMap()
        val http = FakeHttp { _, url, headers, _ ->
            lastUrl = url; lastHeaders = headers
            SimklHttpResult(200, """{"shows":[]}""")
        }
        val client = SimklClient(http, "myclient", "stak", "1.2.3")
        client.allItems("tok", type = "shows", dateFrom = "2026-01-01T00:00:00Z")
        assertTrue(lastUrl.contains("client_id=myclient"))
        assertTrue(lastUrl.contains("app-name=stak"))
        assertTrue(lastUrl.contains("app-version=1.2.3"))
        assertTrue(lastUrl.contains("date_from=2026-01-01T00%3A00%3A00Z"))
        assertTrue(lastUrl.contains("/sync/all-items/shows"))
        assertEquals("Bearer tok", lastHeaders["Authorization"])
        assertEquals("stak/1.2.3 (Android)", lastHeaders["User-Agent"])

        val daily = FakeHttp { _, _, _, _ -> SimklHttpResult(429, """{"error":"user_limit_exceeded"}""", mapOf("retry-after" to "3600")) }
        try {
            SimklClient(daily, "c").activities("tok")
            fail("expected rate limit")
        } catch (expected: SimklError.RateLimited) {
            assertTrue(expected.daily)
            assertEquals(3600L, expected.retryAfterSeconds)
        }

        val premium = FakeHttp { _, _, _, _ -> SimklHttpResult(200, """{"error":"premium_only","message":"Upgrade"}""") }
        try {
            SimklClient(premium, "c").userLists("tok", 1)
            fail("expected premium")
        } catch (expected: SimklError.PremiumOnly) {
            assertNotNull(expected.message)
        }
    }

    @Test fun simklTokensAreExcludedFromBackups() {
        assertFalse(cloudBackupKey("simkl_access_token"))
        assertFalse(cloudBackupKey("simkl_refresh_token"))
        assertFalse(cloudBackupKey("simkl_token_expires_at"))
        assertFalse(cloudBackupKey("simkl_token_scope"))
        assertTrue(cloudBackupKey("simkl_rewatch_enabled"))
    }
}
