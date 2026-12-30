package app.stak.nativeapp.data.simkl

import app.stak.nativeapp.data.net.SimklClient
import app.stak.nativeapp.data.net.stringOrNull
import com.google.gson.JsonParser
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Device flow / token lifecycle for Simkl AUTH V2. */
class SimklAuth(
    private val client: SimklClient,
    private val settings: SimklSettings,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val refreshLock = Mutex()

    fun hasTokens(): Boolean = !settings.accessToken().isNullOrBlank() && !settings.refreshToken().isNullOrBlank()
    fun scopeHasWrite(): Boolean = settings.tokenScope().orEmpty().split(' ').contains("media:write")
    fun needsRefresh(): Boolean = settings.tokenExpiresAt() - clock() < REFRESH_WINDOW_MS

    suspend fun startDeviceFlow(scope: String = SimklClient.SCOPE): SimklDeviceCode {
        val obj = client.requestDeviceCode(scope)
        val deviceCode = obj.stringOrNull("device_code") ?: throw SimklError.Api("Simkl did not return a device code.")
        val userCode = obj.stringOrNull("user_code") ?: throw SimklError.Api("Simkl did not return a user code.")
        val verification = obj.stringOrNull("verification_uri") ?: "https://simkl.com/pin"
        val complete = obj.stringOrNull("verification_uri_complete") ?: "$verification?user_code=$userCode"
        return SimklDeviceCode(
            deviceCode = deviceCode,
            userCode = userCode,
            verificationUri = verification,
            verificationUriComplete = complete,
            expiresIn = runCatching { obj.get("expires_in")?.asLong }.getOrNull() ?: 900L,
            interval = runCatching { obj.get("interval")?.asLong }.getOrNull() ?: 5L,
        )
    }

    suspend fun pollDevice(deviceCode: String): SimklPollResult {
        val result = client.pollDeviceToken(deviceCode)
        if (result.code in 200..299) {
            val pair = SimklParser.parseToken(result) ?: throw SimklError.Api("Simkl returned an incomplete token response.")
            if (!pair.scope.orEmpty().split(' ').contains("media:write")) throw SimklError.InsufficientScope()
            val refresh = pair.refreshToken ?: throw SimklError.Api("Simkl did not return a refresh token.")
            settings.saveTokens(pair.accessToken, refresh, clock() + pair.expiresInSeconds * 1000L, pair.scope.orEmpty())
            return SimklPollResult.Tokens(pair.accessToken, refresh, pair.scope.orEmpty(), pair.expiresInSeconds)
        }
        val error = runCatching { JsonParser.parseString(result.body).asJsonObject.stringOrNull("error") }.getOrNull()
        return when (error) {
            "authorization_pending" -> SimklPollResult.Pending
            "slow_down" -> SimklPollResult.SlowDown
            "expired_token" -> SimklPollResult.Expired
            "invalid_client" -> SimklPollResult.InvalidClient
            else -> when (result.code) {
                401 -> SimklPollResult.InvalidClient
                400 -> SimklPollResult.Pending
                else -> throw SimklError.Api("Simkl sign-in failed (${result.code}).")
            }
        }
    }

    suspend fun ensureAccessToken(): String {
        val access = settings.accessToken()?.takeIf { it.isNotBlank() } ?: throw SimklError.NeedsReauth()
        if (!needsRefresh()) return access
        if (settings.refreshToken().isNullOrBlank()) throw SimklError.NeedsReauth()
        refresh(force = false)
        return settings.accessToken()?.takeIf { it.isNotBlank() } ?: throw SimklError.NeedsReauth()
    }

    suspend fun refreshAfterUnauthorized(): String {
        refresh(force = true)
        return settings.accessToken()?.takeIf { it.isNotBlank() } ?: throw SimklError.NeedsReauth()
    }

    private suspend fun refresh(force: Boolean) {
        refreshLock.withLock {
            if (!force && !needsRefresh()) return
            val refreshToken = settings.refreshToken()?.takeIf { it.isNotBlank() } ?: throw SimklError.NeedsReauth()
            val result = client.refreshToken(refreshToken)
            if (result.code in 200..299) {
                val pair = SimklParser.parseToken(result) ?: throw SimklError.NeedsReauth()
                val nextRefresh = pair.refreshToken?.takeIf { it.isNotBlank() } ?: refreshToken
                val scope = pair.scope?.takeIf { it.isNotBlank() } ?: settings.tokenScope().orEmpty()
                settings.saveTokens(pair.accessToken, nextRefresh, clock() + pair.expiresInSeconds * 1000L, scope)
                return
            }
            val error = runCatching { JsonParser.parseString(result.body).asJsonObject.stringOrNull("error") }.getOrNull()
            if (result.code == 400 || result.code == 401) {
                // invalid_grant / invalid_token: the grant is gone; the user has to reconnect.
                throw SimklError.NeedsReauth()
            }
            throw SimklError.Api("Simkl token refresh failed (${result.code}${error?.let { ": $it" } ?: ""}).")
        }
    }

    suspend fun revokeAndClear() {
        val token = settings.refreshToken()?.takeIf { it.isNotBlank() } ?: settings.accessToken()
        if (!token.isNullOrBlank()) runCatching { client.revokeToken(token) }
        settings.clearTokens()
    }

    fun clearLocal() = settings.clearTokens()

    companion object {
        private const val REFRESH_WINDOW_MS = 24L * 60 * 60 * 1000
    }
}
