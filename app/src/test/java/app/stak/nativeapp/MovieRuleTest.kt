package app.stak.nativeapp

import app.stak.nativeapp.data.*
import org.junit.Assert.*
import org.junit.Test
import app.stak.nativeapp.data.rules.WatcherCodec
import app.stak.nativeapp.data.rules.WatcherConnection
import app.stak.nativeapp.data.rules.WatcherDocument
import app.stak.nativeapp.data.rules.watchRuleIdFor
import app.stak.nativeapp.data.rules.watchRuleMatches
import app.stak.nativeapp.data.rules.WatchRuleModel

class MovieRuleTest {
    private fun movie()=WatchRuleModel(ruleId=watchRuleIdFor("imdb:tt1234567"),kind="movie",seriesImdb="tt1234567",
        seriesName="A Movie",enabled=true,releaseTypes=listOf("WEB-DL"))

    private fun series()=WatchRuleModel(ruleId=watchRuleIdFor("imdb:tt0111161"),seriesImdb="tt0111161",
        seriesName="Sample",enabled=true,releaseTypes=listOf("WEB-DL"))

    @Test fun thePayloadTellsTheServerItIsAMovie(){
        assertEquals("movie",WatcherCodec.payloadFor(movie(),true).get("kind").asString)
        assertEquals("series",WatcherCodec.payloadFor(series(),true).get("kind").asString)
    }

    @Test fun movieRulesSurviveTheEncryptedDocumentRoundTrip(){
        val document=WatcherDocument(connection=WatcherConnection("https://watch.example/","token-token-token-1234",true),rules=listOf(movie()))
        val decoded=WatcherCodec.decode(WatcherCodec.encode(document))
        assertEquals("movie",decoded.rules.single().kind)
        assertEquals("tt1234567",decoded.rules.single().seriesImdb)
    }

    @Test fun savedRulesWithoutAKindAreSeries(){
        val raw="""{"version":1,"connection":{"url":"","token":"","enabled":false},"rules":[{"ruleId":"watch_imdb_tt0111161","seriesImdb":"tt0111161","seriesName":"Sample","state":"saved_local","releaseTypes":["WEB-DL"],"watchedSeasons":[],"resolutionMode":"2160_preferred","resolutionWaitHours":24,"hdrMode":"any","dvMode":"any","atmosMode":"any","languageMode":"any","checkMinutes":45}],"statuses":[]}"""
        val decoded=runCatching{WatcherCodec.decode(raw)}.getOrElse{ throw AssertionError("decode failed: "+it.cause?.message,it) }
        assertEquals("series",decoded.rules.single().kind?:"series")
    }

    @Test fun aSeriesRuleMatchesAServerThatDoesNotReportKindYet(){
        val rule=series()
        val remote=WatcherCodec.payloadFor(rule,true).apply{remove("kind")}
        assertTrue(watchRuleMatches(rule,remote))
    }

    @Test fun aMovieRuleDoesNotMatchASeriesResponse(){
        val rule=movie()
        val remote=WatcherCodec.payloadFor(rule,true).apply{addProperty("kind","series")}
        assertFalse(watchRuleMatches(rule,remote))
    }
}
