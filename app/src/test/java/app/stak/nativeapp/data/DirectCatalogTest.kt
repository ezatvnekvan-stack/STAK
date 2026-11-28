package app.stak.nativeapp.data

import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import app.stak.nativeapp.data.catalog.HomeSections
import app.stak.nativeapp.data.catalog.ImdbRating
import app.stak.nativeapp.data.net.DirectCatalog

class DirectCatalogTest {
    private fun json(raw: String) = JsonParser.parseString(raw).asJsonObject

    @Test fun dailyHeroPreservesMixedRankingAndExcludesPeople()=runBlocking {
        val catalog=DirectCatalog({"fixture"}){url,params,_->
            assertTrue(url.endsWith("/trending/all/day"));assertEquals("en-US",params["language"])
            json("""{"results":[{"id":8,"media_type":"tv","name":"First show"},{"id":99,"media_type":"person","name":"Actor"},{"id":8,"media_type":"movie","title":"Second film"},{"id":8,"media_type":"tv","name":"Duplicate"}]}""")
        }
        val titles=catalog.trendingToday()
        assertEquals(listOf("First show","Second film"),titles.map{it.name})
        assertEquals(listOf("series","movie"),titles.map{it.type})
    }
    @Test fun dailyHeroWithoutTmdbNeverPretendsCinemetaIsTodaysRanking()=runBlocking {
        assertTrue(DirectCatalog({""}){_,_,_->error("No request expected")}.trendingToday().isEmpty())
    }
    @Test fun dailyHeroMalformedResponseIsNotAnEmptySuccess()=runBlocking {
        try{DirectCatalog({"fixture"}){_,_,_->json("{}")} .trendingToday();fail("Expected provider error")}catch(_:IOException){}
    }

    @Test fun heroImdbIdentityUsesTypedExternalIdsInsteadOfTmdbScore()=runBlocking {
        val paths=mutableListOf<String>()
        val catalog=DirectCatalog({"synthetic-key"}){url,_,_->paths+=url;json("""{"imdb_id":"tt1234567"}""")}
        assertEquals("tt1234567",catalog.imdbIdentity(MediaItem("tmdb:42",name="Movie",tmdbRating=9.9)))
        assertEquals("tt1234567",catalog.imdbIdentity(MediaItem("tmdb:43",type="series",name="Series")))
        assertTrue(paths[0].contains("/movie/42/external_ids"));assertTrue(paths[1].contains("/tv/43/external_ids"))
    }
    @Test fun existingImdbIdentityDoesNotMakeAnotherProviderRequest()=runBlocking {
        val catalog=DirectCatalog({"synthetic-key"}){_,_,_->throw AssertionError("Unnecessary provider request")}
        assertEquals("tt1234567",catalog.imdbIdentity(MediaItem("tmdb:42","tt1234567",name="Movie")))
        assertNull(catalog.imdbIdentity(MediaItem("jellyfin:private",name="Private")))
    }
    @Test fun emptyCatalogIsNotReplacedBySamples() = runBlocking {
        val catalog = DirectCatalog({ "" }) { url, _, token ->
            assertTrue(url.startsWith("https://v3-cinemeta.strem.io/catalog/movie/top"))
            assertNull(token)
            json("""{"metas":[]}""")
        }
        assertTrue(catalog.discover("movie", "popular", 1).items.isEmpty())
    }

    @Test fun failedCatalogReportsFailure() = runBlocking {
        val catalog = DirectCatalog({ "" }) { _, _, _ -> throw IOException("unavailable") }
        try { catalog.discover("movie", "popular", 1); fail("Expected failure") } catch (_: IOException) { }
    }

    @Test fun searchBothKindsCanReturnLegitimateEmptyResults() = runBlocking {
        val urls = mutableListOf<String>()
        val catalog = DirectCatalog({ "" }) { url, _, _ -> urls.add(url); json("""{"metas":[]}""") }
        assertTrue(catalog.search("not a title").items.isEmpty())
        assertEquals(2, urls.size)
        assertTrue(urls.any { it.contains("/series/") })
        assertTrue(urls.all { it.contains("not%20a%20title") })
    }

    @Test fun searchFailureIsNotAnEmptySuccess() = runBlocking {
        val catalog = DirectCatalog({ "" }) { _, _, _ -> throw IOException("down") }
        try { catalog.search("Dune"); fail("Expected failure") } catch (_: IOException) { }
    }

    @Test fun cinemetaDetailsDoNotInventRatingsProgressOrSources() = runBlocking {
        val catalog = DirectCatalog({ "" }) { _, _, _ -> json("""{"meta":{"id":"tt1234567","name":"A title","imdbRating":"9.0","genres":["Drama"],"videos":[]}}""") }
        val detail = catalog.details("movie", "tt1234567")
        assertEquals("A title", detail.item.name)
        assertNull(detail.imdbRating)
        assertNull(detail.item.rating)
        assertEquals(0f, detail.item.progress)
        assertTrue(detail.sources.isEmpty())
        assertTrue(detail.gallery.isEmpty())
        assertTrue(detail.seasons.isEmpty())
    }

    @Test fun malformedDetailsDoNotOpenAnUnrelatedMovie() = runBlocking {
        val catalog = DirectCatalog({ "" }) { _, _, _ -> json("{}") }
        try { catalog.details("movie", "tt1234567"); fail("Expected failure") } catch (_: IOException) { }
    }

    @Test fun tmdbBearerIsOnlySentToTmdb() = runBlocking {
        val catalog = DirectCatalog({ "test.bearer.token" }) { url, params, token ->
            assertTrue(url.startsWith("https://api.themoviedb.org/3/"))
            assertEquals("test.bearer.token", token)
            assertFalse(params.containsKey("api_key"))
            json("""{"results":[],"total_pages":1}""")
        }
        assertTrue(catalog.discover("series", "trending", 1).items.isEmpty())
    }

    @Test fun tmdbIdentityPreservesKindAndDoesNotBecomeFakeImdbId() {
        val item = DirectCatalog.tmdbItem(json("""{"id":42,"name":"Example","first_air_date":"2026-01-01","vote_average":7.5}"""), "series")
        assertEquals("tmdb:42", item.mediaKey)
        assertNull(item.imdbId)
        assertTrue(item.isSeries)
        assertEquals("2026", item.year)
        assertNull(item.rating)
        assertEquals(7.5, item.tmdbRating!!, .001)
    }

    @Test fun homePreferencesKeepStoredTogglesInTheNewDefaultOrder() {
        val rows = HomeSections.read("""[{"id":"most_anticipated","on":true},{"id":"top_series","on":true},{"id":"trending_movie","on":false}]""")
        assertEquals(HomeSections.defaults().first().id, rows.first().id)
        assertFalse(rows.first { it.id == "trending_movie" }.enabled)
        assertTrue(rows.first { it.id == "top_series" }.enabled)
        assertEquals(rows.size, rows.map { it.id }.distinct().size)
    }

    @Test fun corruptHomePreferencesRecoverWithoutRemovingNavigation() {
        assertEquals(HomeSections.defaults(), HomeSections.read("invalid"))
    }
}
