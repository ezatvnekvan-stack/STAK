package app.stak.nativeapp.data

import app.stak.nativeapp.data.catalog.DiscoverFilters
import app.stak.nativeapp.data.catalog.DiscoverTitleMeta
import app.stak.nativeapp.data.catalog.KnownTitles
import app.stak.nativeapp.data.catalog.buildDiscoverRequest
import app.stak.nativeapp.data.catalog.needsEnrichment
import app.stak.nativeapp.data.catalog.passesLocalFilters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DiscoverRequestsTest {
    private val today = LocalDate.of(2026, 12, 31)
    private val genreMap = mapOf("Drama" to "18", "Comedy" to "35")

    @Test fun seriesRequestCarriesProviderGenreAndReleaseBounds() {
        val filters = DiscoverFilters(
            type = "series", services = setOf("8", "337"), genres = setOf("Drama"),
            sort = "popular",
        )
        val plan = buildDiscoverRequest("series", filters, "HU", genreMap, 2, today)
        assertEquals("/discover/tv", plan.path)
        assertFalse(plan.empty)
        assertEquals("2", plan.params["page"])
        assertEquals("false", plan.params["include_adult"])
        assertEquals("HU", plan.params["watch_region"])
        assertEquals("337|8", plan.params["with_watch_providers"])
        assertEquals("ads|flatrate|free", plan.params["with_watch_monetization_types"])
        assertEquals("18", plan.params["with_genres"])
        assertEquals("popularity.desc", plan.params["sort_by"])
        assertEquals("2026-12-31", plan.params["first_air_date.lte"])
        assertNull(plan.params["primary_release_date.lte"])
    }

    @Test fun genresCanRequireEveryMatch() {
        val filters = DiscoverFilters(type = "movie", genres = setOf("Drama", "Comedy"), genreMatchAll = true)
        val plan = buildDiscoverRequest("movie", filters, "HU", genreMap, 1, today)
        assertEquals("18,35", plan.params["with_genres"])
    }

    @Test fun yearRangeIsCappedAtTodayOnlyWhenReleasedOnly() {
        val released = DiscoverFilters(type = "series", yearFrom = "2010", yearTo = "2020")
        val plan = buildDiscoverRequest("series", released, "HU", genreMap, 1, today)
        assertEquals("2010-01-01", plan.params["first_air_date.gte"])
        assertEquals("2020-12-31", plan.params["first_air_date.lte"])

        val future = DiscoverFilters(type = "series", yearFrom = "2027", releasedOnly = true)
        assertTrue(buildDiscoverRequest("series", future, "HU", genreMap, 1, today).empty)

        val upcoming = DiscoverFilters(type = "movie", yearFrom = "2027", releasedOnly = false)
        val open = buildDiscoverRequest("movie", upcoming, "HU", genreMap, 1, today)
        assertFalse(open.empty)
        assertNull(open.params["primary_release_date.lte"])
    }

    @Test fun movieRequestCarriesRuntimeAndRegionalCertification() {
        val filters = DiscoverFilters(
            type = "movie", runtimeMin = "90", runtimeMax = "120",
            certification = "16", sort = "newest",
        )
        val plan = buildDiscoverRequest("movie", filters, "HU", genreMap, 1, today)
        assertEquals("/discover/movie", plan.path)
        assertEquals("90", plan.params["with_runtime.gte"])
        assertEquals("120", plan.params["with_runtime.lte"])
        assertEquals("HU", plan.params["certification_country"])
        assertEquals("16", plan.params["certification"])
        assertEquals("primary_release_date.desc", plan.params["sort_by"])
        assertNull(plan.params["with_type"])
    }

    @Test fun seriesRequestCarriesTypeStatusLanguageAndCountry() {
        val filters = DiscoverFilters(
            type = "series", seriesType = "2", status = "3", language = "en", country = "US",
            tmdbMin = "7", votesMin = "250", runtimeMin = "30", runtimeMax = "60",
        )
        val plan = buildDiscoverRequest("series", filters, "HU", genreMap, 1, today)
        assertEquals("2", plan.params["with_type"])
        assertEquals("3", plan.params["with_status"])
        assertEquals("en", plan.params["with_original_language"])
        assertEquals("US", plan.params["with_origin_country"])
        assertEquals("7", plan.params["vote_average.gte"])
        assertEquals("250", plan.params["vote_count.gte"])
        assertEquals("30", plan.params["with_runtime.gte"])
        assertEquals("60", plan.params["with_runtime.lte"])
    }

    @Test fun topRatedAddsAVoteFloorUnlessTheUserChoseOne() {
        val top = buildDiscoverRequest("movie", DiscoverFilters(type = "movie", sort = "top"), "HU", genreMap, 1, today)
        assertEquals("vote_average.desc", top.params["sort_by"])
        assertEquals("100", top.params["vote_count.gte"])
        val chosen = buildDiscoverRequest("movie", DiscoverFilters(type = "movie", sort = "top", votesMin = "50"), "HU", genreMap, 1, today)
        assertEquals("50", chosen.params["vote_count.gte"])
    }

    @Test fun titleSortUsesTheRightFieldPerMediaType() {
        assertEquals("original_name.asc", buildDiscoverRequest("series", DiscoverFilters(type = "series", sort = "title"), "HU", genreMap, 1, today).params["sort_by"])
        assertEquals("original_title.asc", buildDiscoverRequest("movie", DiscoverFilters(type = "movie", sort = "title"), "HU", genreMap, 1, today).params["sort_by"])
        assertEquals("first_air_date.asc", buildDiscoverRequest("series", DiscoverFilters(type = "series", sort = "oldest"), "HU", genreMap, 1, today).params["sort_by"])
    }

    @Test fun noServicesMeansNoProviderOrMonetizationParam() {
        val plan = buildDiscoverRequest("series", DiscoverFilters(type = "series"), "HU", genreMap, 1, today)
        assertNull(plan.params["with_watch_providers"])
        assertNull(plan.params["with_watch_monetization_types"])
    }

    @Test fun enrichmentIsOnlyNeededForDetailLevelFilters() {
        assertFalse(needsEnrichment("series", DiscoverFilters()))
        assertFalse(needsEnrichment("movie", DiscoverFilters(seasonsMin = "1")))
        assertTrue(needsEnrichment("series", DiscoverFilters(seasonsMin = "1")))
        assertTrue(needsEnrichment("series", DiscoverFilters(episodesMin = "6")))
        assertTrue(needsEnrichment("series", DiscoverFilters(tvRating = "16")))
        assertTrue(needsEnrichment("movie", DiscoverFilters(imdbMin = "8")))
        assertTrue(needsEnrichment("series", DiscoverFilters(imdbMin = "8")))
    }

    @Test fun localFiltersCheckImdbSeasonsEpisodesAndRating() {
        val item = MediaItem(id = "tmdb:10", imdbId = "tt10", type = "series", name = "Show")
        val meta = DiscoverTitleMeta(imdbId = "tt10", imdbRating = 8.2, seasons = 3, episodes = 24, contentRating = "16")
        val known = KnownTitles()
        assertTrue(passesLocalFilters(item, meta, DiscoverFilters(imdbMin = "8"), known))
        assertFalse(passesLocalFilters(item, meta, DiscoverFilters(imdbMin = "8.5"), known))
        assertFalse(passesLocalFilters(item, null, DiscoverFilters(imdbMin = "8"), known))
        assertTrue(passesLocalFilters(item, meta, DiscoverFilters(seasonsMin = "2", seasonsMax = "3"), known))
        assertFalse(passesLocalFilters(item, meta, DiscoverFilters(seasonsMin = "4"), known))
        assertFalse(passesLocalFilters(item, meta, DiscoverFilters(seasonsMax = "2"), known))
        assertFalse(passesLocalFilters(item, null, DiscoverFilters(seasonsMax = "2"), known))
        assertTrue(passesLocalFilters(item, meta, DiscoverFilters(episodesMin = "20"), known))
        assertFalse(passesLocalFilters(item, meta, DiscoverFilters(episodesMin = "50"), known))
        assertTrue(passesLocalFilters(item, meta, DiscoverFilters(tvRating = "16"), known))
        assertFalse(passesLocalFilters(item, meta, DiscoverFilters(tvRating = "18"), known))
    }

    @Test fun localFiltersHideWatchedLibraryAndWatchlist() {
        val item = MediaItem(id = "tmdb:10", imdbId = "tt10", type = "movie", name = "Film")
        val meta = DiscoverTitleMeta()
        val known = KnownTitles(watched = setOf("tt10"), library = setOf("tmdb:10"), watchlist = setOf("tt10"))
        assertFalse(passesLocalFilters(item, meta, DiscoverFilters(hideWatched = true), known))
        assertFalse(passesLocalFilters(item, meta, DiscoverFilters(hideLibrary = true), known))
        assertFalse(passesLocalFilters(item, meta, DiscoverFilters(hideWatchlist = true), known))
        assertTrue(passesLocalFilters(item, meta, DiscoverFilters(), known))
    }
}
