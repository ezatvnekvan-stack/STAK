package app.stak.nativeapp.data

import app.stak.nativeapp.data.catalog.DiscoverFilters
import app.stak.nativeapp.data.catalog.DiscoverFiltersCodec
import app.stak.nativeapp.data.catalog.DiscoveryOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscoverFiltersTest {
    @Test fun defaultFiltersAreValidAndEmpty() {
        val defaults = DiscoverFilters()
        assertNull(defaults.validationError())
        assertTrue(defaults.isDefault())
        assertEquals(0, defaults.activeCount())
    }

    @Test fun validationRejectsEveryBrokenRange() {
        val broken = listOf(
            DiscoverFilters(yearFrom = "2020", yearTo = "2010"),
            DiscoverFilters(yearFrom = "20"),
            DiscoverFilters(tmdbMin = "5"),
            DiscoverFilters(imdbMin = "7.3"),
            DiscoverFilters(votesMin = "75"),
            DiscoverFilters(seriesType = "9"),
            DiscoverFilters(status = "9"),
            DiscoverFilters(seasonsMin = "5", seasonsMax = "2"),
            DiscoverFilters(seasonsMin = "99"),
            DiscoverFilters(episodesMin = "7"),
            DiscoverFilters(runtimeMin = "120", runtimeMax = "90"),
            DiscoverFilters(runtimeMax = "0"),
            DiscoverFilters(language = "eng"),
            DiscoverFilters(country = "usa"),
            DiscoverFilters(type = "episode"),
            DiscoverFilters(sort = "random"),
            DiscoverFilters(monetization = emptySet()),
            DiscoverFilters(monetization = setOf("flatrate", "borrow")),
            DiscoverFilters(services = setOf("abc")),
        )
        broken.forEach { assertNotNull("expected invalid: $it", it.validationError()) }
    }

    @Test fun everyActiveGroupGetsARemovableChip() {
        val filters = DiscoverFilters(
            services = setOf("8"),
            monetization = setOf("flatrate", "rent"),
            genres = setOf("Drama"),
            yearFrom = "2015", yearTo = "2020",
            releasedOnly = false,
            tmdbMin = "7", imdbMin = "8", votesMin = "250",
            seriesType = "2", status = "3",
            seasonsMin = "1", seasonsMax = "3",
            episodesMin = "6",
            runtimeMin = "30", runtimeMax = "60",
            language = "en", country = "US",
            certification = "PG-13", tvRating = "TV-MA",
            hideWatched = true, hideLibrary = true, hideWatchlist = true,
        )
        val chips = filters.activeChips(listOf(DiscoveryOption("8", "Netflix")))
        val keys = chips.map { it.key }.toSet()
        assertEquals(
            setOf(
                "services", "monetization", "genres", "year", "releasedOnly",
                "tmdb", "imdb", "votes", "stype", "status", "seasons", "episodes",
                "runtime", "language", "country", "cert", "tvRating",
                "hideWatched", "hideLibrary", "hideWatchlist",
            ),
            keys,
        )
        assertEquals(chips.size, filters.activeCount())
        assertEquals("Netflix", chips.first { it.key == "services" }.label)
        assertEquals("IMDB 8+", chips.first { it.key == "imdb" }.label)
        assertEquals("1–3 SEASONS", chips.first { it.key == "seasons" }.label)
        assertEquals("2015–2020", chips.first { it.key == "year" }.label)
        assertEquals("Subscription · Rent", chips.first { it.key == "monetization" }.label)
    }

    @Test fun singleSeasonChipReadsNaturally() {
        val chips = DiscoverFilters(seasonsMin = "1", seasonsMax = "1").activeChips(emptyList())
        assertEquals("1 SEASON", chips.single().label)
    }

    @Test fun clearingAFieldRemovesItsChips() {
        val filters = DiscoverFilters(genres = setOf("Drama", "Comedy"), genreMatchAll = true, imdbMin = "8", yearFrom = "2010", yearTo = "2019")
        val noGenres = filters.without("genres")
        assertTrue(noGenres.genres.isEmpty())
        assertFalse(noGenres.genreMatchAll)
        assertEquals("", filters.without("imdb").imdbMin)
        assertEquals("", filters.without("year").yearFrom)
        assertEquals("", filters.without("year").yearTo)
        assertEquals(filters, filters.without("unknown"))
    }

    @Test fun codecRoundTripsAndFallsBackOnInvalidData() {
        val filters = DiscoverFilters(
            type = "movie", services = setOf("8", "337"), monetization = setOf("ads", "buy"),
            genres = setOf("Action"), genreMatchAll = true, yearFrom = "2000", yearTo = "2024",
            releasedOnly = false, tmdbMin = "7", imdbMin = "7.5", votesMin = "500",
            seriesType = "2", status = "3", seasonsMin = "1", seasonsMax = "4",
            episodesMin = "20", runtimeMin = "90", runtimeMax = "150",
            language = "ja", country = "JP", certification = "R", tvRating = "TV-MA",
            hideWatched = true, hideLibrary = true, hideWatchlist = true, sort = "top",
        )
        val raw = DiscoverFiltersCodec.encode(filters)
        assertEquals(filters, DiscoverFiltersCodec.decode(raw))
        assertEquals(DiscoverFilters(), DiscoverFiltersCodec.decode(null))
        assertEquals(DiscoverFilters(), DiscoverFiltersCodec.decode("not json"))
        assertEquals(DiscoverFilters(), DiscoverFiltersCodec.decode("""{"type":"movie","yearFrom":"2020","yearTo":"2010"}"""))
    }
}
