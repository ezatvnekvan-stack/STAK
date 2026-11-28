package app.stak.nativeapp.data

import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import app.stak.nativeapp.data.net.DirectConnectionGateway
import app.stak.nativeapp.data.net.normalizedCredential

class ConnectionGatewayTest {
    @Test fun tmdbReadTokenUsesBearerWithoutApiQuery() = runBlocking {
        val gateway = DirectConnectionGateway { url, params, token ->
            assertEquals("https://api.themoviedb.org/3/configuration", url)
            assertTrue(params.isEmpty()); assertEquals("a.b.c", token)
            JsonParser.parseString("""{"images":{"secure_base_url":"https://image.tmdb.org/"}}""").asJsonObject
        }
        gateway.metadata("tmdb", "bEaReR a.b.c")
    }
    @Test fun tmdbLegacyKeyUsesApiQuery() = runBlocking {
        DirectConnectionGateway { _, params, token ->
            assertEquals("legacy", params["api_key"]); assertNull(token)
            JsonParser.parseString("""{"images":{"secure_base_url":"https://image.tmdb.org/"}}""").asJsonObject
        }.metadata("tmdb", "legacy")
    }
    @Test fun malformedTmdbCannotPassVerification() = runBlocking {
        try { DirectConnectionGateway { _,_,_ -> JsonParser.parseString("{}").asJsonObject }.metadata("tmdb", "key"); fail("Must reject malformed configuration") }
        catch (_: IOException) { }
    }
    @Test fun mdblistVerificationRejectsAnEmptyPayload() = runBlocking {
        try { DirectConnectionGateway { _,_,_ -> JsonParser.parseString("{}").asJsonObject }.metadata("mdblist", "key"); fail("Must reject key") }
        catch (error: IOException) { assertEquals("MDBList returned invalid rating data.", error.message) }
    }
    @Test fun mdblistVerificationChecksAKnownTitleWithTheKey() = runBlocking {
        DirectConnectionGateway { url,params,token ->
            assertTrue(url.endsWith("/imdb/movie/tt0111161")); assertEquals("test", params["apikey"]); assertNull(token)
            JsonParser.parseString("""{"title":"Fixture","ratings":[{"source":"imdb","value":9.3}]}""").asJsonObject
        }.metadata("mdblist", "test")
    }
    @Test fun torboxReadsActualAccountAndDoesNotTrustFailure() = runBlocking {
        val account = DirectConnectionGateway { _,params,token ->
            assertEquals("false", params["settings"]); assertEquals("test", token)
            JsonParser.parseString("""{"success":true,"data":{"email":"test@example.invalid","plan":2,"total_downloaded":123,"premium_expires_at":"2026-01-01"}}""").asJsonObject
        }.torbox("test")
        assertEquals("Pro", account.plan); assertEquals(123L, account.downloaded)
        try { DirectConnectionGateway { _,_,_ -> JsonParser.parseString("""{"success":false,"data":{}}""").asJsonObject }.torbox("bad"); fail("Must reject failure") }
        catch (_: IOException) { }
    }
    @Test fun credentialsRejectLineBreaksAndNormalizeBearer() {
        assertEquals("a.b.c", normalizedCredential("  BEARER a.b.c  ", true))
        try { normalizedCredential("key\r\nsecret", true); fail("Must reject header injection") } catch (_: IllegalArgumentException) { }
    }
}
