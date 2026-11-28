package app.stak.nativeapp

import app.stak.nativeapp.data.*
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.junit.Assert.*
import org.junit.Test
import app.stak.nativeapp.data.library.unifiedServer
import app.stak.nativeapp.data.rules.serverEndpointInput
import app.stak.nativeapp.data.rules.watchEndpoint
import app.stak.nativeapp.data.rules.watchEventLabel
import app.stak.nativeapp.data.rules.WatchRuleModel
import app.stak.nativeapp.data.rules.watchStatusFromOverview
import app.stak.nativeapp.data.rules.watchToken

class ServerPairingTest {
    @Test fun bareHostsResolveToTheServerDefaultPort(){
        assertEquals("http://192.168.0.5:8055/",serverEndpointInput("192.168.0.5"))
        assertEquals("http://192.168.0.5:8055/",serverEndpointInput("  192.168.0.5  "))
        assertEquals("http://stak.local:8055/",serverEndpointInput("stak.local:8055"))
        assertEquals("http://192.168.0.5:8055/",serverEndpointInput("http://192.168.0.5"))
    }
    @Test fun explicitPortsAndHttpsAreKept(){
        assertEquals("http://192.168.0.5:9000/",serverEndpointInput("192.168.0.5:9000"))
        assertEquals("https://stak.example.com/",serverEndpointInput("https://stak.example.com"))
        assertEquals("https://stak.example.com:8443/",serverEndpointInput("https://stak.example.com:8443/library/"))
    }
    @Test fun libraryAndApiPathsAreRemoved(){
        assertEquals("http://192.168.0.5:8055/",serverEndpointInput("http://192.168.0.5:8055/library"))
        assertEquals("http://192.168.0.5:8055/",serverEndpointInput("http://192.168.0.5:8055/library/v1/status"))
        assertEquals("http://192.168.0.5:8055/",serverEndpointInput("http://192.168.0.5:8055/v1/status"))
        assertEquals("http://192.168.0.5:8055/stak/",serverEndpointInput("http://192.168.0.5:8055/stak/library"))
    }
    @Test fun blankInputStaysBlank(){
        assertEquals("",serverEndpointInput(""))
        assertEquals("",serverEndpointInput("   "))
    }
    @Test fun pastedEnvironmentLinesAreAccepted(){
        val token="a".repeat(32)
        assertEquals(token,watchToken("STAK_WATCHER_TOKEN=$token"))
        assertEquals(token,watchToken("STAK_WATCHER_TOKEN=\"$token\""))
        assertEquals(token,watchToken(" $token "))
        assertTrue(runCatching{watchToken("short")}.isFailure)
        assertTrue(runCatching{watchToken("bad token with spaces")}.isFailure)
    }
    @Test fun theLibraryEndpointIsDerivedFromOneServerAddress(){
        val endpoint=watchEndpoint(serverEndpointInput("192.168.0.5"))
        assertEquals("http://192.168.0.5:8055/library/",endpoint.resolve("library/").toString())
    }
    @Test fun unifiedProtocolIsDetectedFromTheLibraryStatus(){
        val unified=JsonParser.parseString("""{"protocol":"stak-library-filter/1","server_protocol":"stak-server/1"}""").asJsonObject
        val legacy=JsonParser.parseString("""{"protocol":"stak-library-filter/1"}""").asJsonObject
        assertTrue(unifiedServer(unified))
        assertFalse(unifiedServer(legacy))
        assertFalse(unifiedServer(null))
        assertFalse(unifiedServer(JsonObject()))
    }

    @Test fun overviewRowsFeedTheRuleStatusWithoutEpisodeRequests(){
        val rule=WatchRuleModel(ruleId="r1",seriesImdb="tt1234567",seriesName="Sample")
        val row=JsonParser.parseString("""{"ruleId":"r1","paused":true,"confirmed":true,"episodes":5,"statuses":{"wanted":3,"added":2},"nextCheck":1700000100,"lastAdded":1700000000}""").asJsonObject
        val status=watchStatusFromOverview(rule,row,123L)
        assertEquals(5,status.episodes)
        assertEquals(3,status.statuses["wanted"]);assertEquals(2,status.statuses["added"])
        assertTrue(status.paused);assertTrue(status.confirmed)
        assertEquals(123L,status.fetchedAt)
        assertEquals(1_700_000_100_000L,status.nextCheck)
        assertEquals(1_700_000_000_000L,status.lastAdded)
    }

    @Test fun aRuleMissingFromTheOverviewReadsAsEmpty(){
        val rule=WatchRuleModel(ruleId="r1",seriesImdb="tt1234567",seriesName="Sample")
        val status=watchStatusFromOverview(rule,null,9L)
        assertEquals(0,status.episodes);assertTrue(status.statuses.isEmpty())
        assertFalse(status.paused);assertFalse(status.confirmed)
    }

    @Test fun serverEventKindsStayReadable(){
        assertEquals("Added to TorBox",watchEventLabel("added"))
        assertEquals("Rule paused",watchEventLabel("rule_paused"))
        assertEquals("Account check failed",watchEventLabel("reconcile_failed"))
        assertEquals("Something new",watchEventLabel("something_new"))
        assertEquals("Event",watchEventLabel(""))
    }
}
