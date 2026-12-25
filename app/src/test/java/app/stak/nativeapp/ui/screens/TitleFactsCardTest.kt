package app.stak.nativeapp.ui.screens

import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.TitleDetails
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TitleFactsCardTest {
    private fun media(
        type: String = "series",
        year: String? = "2019",
        runtime: String? = null,
        genres: List<String> = listOf("Drama", "Crime", "Sci-Fi & Fantasy", "Mystery"),
        certification: String? = null
    ) = MediaItem(
        id = "tmdb:1", name = "Watchmen", type = type, year = year, runtime = runtime,
        genres = genres, certification = certification
    )

    @Test fun tickStripIsEmptyWithoutEpisodes() {
        assertEquals(EpisodeTicks(0, 0), episodeTicks(0, 0))
        assertEquals(EpisodeTicks(0, 0), episodeTicks(2, -1))
    }

    @Test fun tickStripFillsExactlyOneTickPerWatchedEpisode() {
        assertEquals(EpisodeTicks(9, 0), episodeTicks(0, 9))
        assertEquals(EpisodeTicks(9, 1), episodeTicks(1, 9))
        assertEquals(EpisodeTicks(9, 5), episodeTicks(5, 9))
        assertEquals(EpisodeTicks(9, 9), episodeTicks(9, 9))
        assertEquals(EpisodeTicks(9, 9), episodeTicks(12, 9))
    }

    @Test fun longSeriesCapsTicksAndNeverLooksCompleteWhileOpen() {
        assertEquals(EpisodeTicks(24, 1), episodeTicks(1, 100))
        val open = episodeTicks(99, 100)
        assertEquals(24, open.count)
        assertEquals(23, open.filled)
        assertEquals(EpisodeTicks(24, 24), episodeTicks(100, 100))
    }

    @Test fun seriesWithoutRuntimeUsesRegularSeasonCount() {
        val series = media()
        val details = TitleDetails(item = series, seasons = listOf(0, 1, 2, 3))
        assertEquals("3 seasons", titleCardRuntimeOrSeasons(series, details))
        assertEquals("1 season", titleCardRuntimeOrSeasons(series, TitleDetails(item = series, seasons = listOf(0, 1))))
        assertNull(titleCardRuntimeOrSeasons(series, null))
    }

    @Test fun runtimeWinsAndMoviesHaveNoSeasonFallback() {
        val series = media(runtime = "2h 35m")
        assertEquals("155 min", titleCardRuntimeOrSeasons(series, TitleDetails(item = series, seasons = listOf(1, 2))))
        val movie = media(type = "movie", runtime = null)
        assertNull(titleCardRuntimeOrSeasons(movie, TitleDetails(item = movie, seasons = listOf(1, 2))))
    }

    @Test fun factsLineDropsMissingPartsAndKeepsStatus() {
        val series = media()
        val details = TitleDetails(
            item = series, seasons = listOf(1), status = "Ended", seriesType = "Miniseries"
        )
        assertEquals("2019 · 1 season · Limited", titleCardFacts(series, details))
        assertEquals("2019 · 1 season", titleCardFacts(series, TitleDetails(item = series, seasons = listOf(1))))
        val movie = media(type = "movie", year = "2024", runtime = "2h 10m")
        assertEquals("2024 · 130 min", titleCardFacts(movie, TitleDetails(item = movie, status = "Released")))
    }

    @Test fun genresStopAtThreeAndCertificationPrefersDetails() {
        val series = media(certification = "PG")
        assertEquals("Drama · Crime · Sci-Fi & Fantasy", titleCardGenres(series))
        assertEquals("TV-MA", titleCardCertification(series, TitleDetails(item = series, certification = "TV-MA")))
        assertEquals("PG", titleCardCertification(series, TitleDetails(item = series, certification = "  ")))
        assertNull(titleCardCertification(series.copy(certification = " "), null))
    }
}
