package app.stak.nativeapp.ui.screens

import app.stak.nativeapp.data.MediaItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HeroFactsTest {
    private fun title(
        year: String? = null,
        genres: List<String> = emptyList(),
        runtime: String? = null,
        seasonCount: Int? = null
    ) = MediaItem(id = "1", name = "Dune", year = year, genres = genres, runtime = runtime, seasonCount = seasonCount)

    @Test fun runtimeReadsMinutesAndHourMinuteForms() {
        assertEquals("51M", heroTakeoverRuntime("51 min"))
        assertEquals("51M", heroTakeoverRuntime("51m"))
        assertEquals("2H 35M", heroTakeoverRuntime("155 min"))
        assertEquals("2H 35M", heroTakeoverRuntime("2h 35m"))
        assertEquals("2H", heroTakeoverRuntime("120m"))
        assertEquals("2H", heroTakeoverRuntime("2h"))
        assertNull(heroTakeoverRuntime(null))
        assertNull(heroTakeoverRuntime("   "))
    }

    @Test fun spineJoinsYearAndFirstRealGenre() {
        assertEquals(
            "2021 · SCIENCE FICTION",
            heroSpine(title(year = "2021", genres = listOf("", "Science Fiction", "Drama")))
        )
        assertEquals("2021", heroSpine(title(year = "2021")))
        assertEquals("DRAMA", heroSpine(title(genres = listOf("Drama"))))
        assertEquals("", heroSpine(title()))
    }

    @Test fun detailJoinsRuntimeAndSeasonCountWithoutDashes() {
        assertEquals("2H 35M · 2 SEASONS", heroDetail(title(runtime = "155 min", seasonCount = 2)))
        assertEquals("2H 35M · 1 SEASON", heroDetail(title(runtime = "155 min", seasonCount = 1)))
        assertEquals("51M", heroDetail(title(runtime = "51 min", seasonCount = 0)))
        assertEquals("3 SEASONS", heroDetail(title(seasonCount = 3)))
        assertEquals("", heroDetail(title()))
    }

    @Test fun counterPadsAndGroupsThousands() {
        assertEquals("25", heroTakeoverCount(25))
        assertEquals("1 234", heroTakeoverCount(1234))
    }
}
