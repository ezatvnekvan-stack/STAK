package app.stak.nativeapp.ui.screens

import app.stak.nativeapp.data.catalog.HomeSection
import app.stak.nativeapp.data.catalog.ReleaseEvent
import app.stak.nativeapp.data.MediaItem
import org.junit.Assert.*
import org.junit.Test
import app.stak.nativeapp.data.Episode
import java.time.LocalDate

class HomePresentationTest {
    @Test fun nextUpShowsTheCodeAndRuntimeWithoutTimeLeft() {
        assertEquals(
            "S01 E01",
            continueMeta(MediaItem("episode", name = "Show", type = "series", nextUp = true, season = 1, episode = 1))
        )
        assertEquals(
            "S01 E01 · 44 min",
            continueMeta(MediaItem("episode", name = "Show", type = "series", nextUp = true, season = 1, episode = 1, durationMs = 44 * 60_000L))
        )
    }

    @Test fun resumeIncludesEpisodeAndRemainingTimeWithoutInventingADuration() {
        assertEquals(
            "S02 E03 · 20 min left",
            continueMeta(MediaItem("episode", name = "Show", type = "series", season = 2, episode = 3, durationMs = 30 * 60_000L, positionMs = 10 * 60_000L))
        )
        assertEquals("", continueMeta(MediaItem("movie", name = "Film")))
        assertEquals("IN PROGRESS", continueStatus(MediaItem("movie", name = "Film")))
    }

    @Test fun longRemainingTimeReadsInHours() {
        assertEquals("1h 12m left", continueTime(72, left = true))
        assertEquals("2h left", continueTime(120, left = true))
        assertEquals("44 min", continueTime(44, left = false))
    }

    @Test fun theNextLineOnlyNamesARealNextEpisode() {
        val next = MediaItem("next", name = "Show", type = "series", nextUp = true, season = 1, episode = 2)
        assertEquals("NEXT · S01 E02", continueNextLine(next))
        assertNull(continueNextLine(null))
    }

    @Test fun theEpisodeTitleFillsTheCaptionOnlyWhenItIsReal() {
        assertEquals(
            "Pilot",
            continueEpisodeTitle(MediaItem("episode", name = "Show", type = "series", releaseInfo = "S01 E01 · Pilot"))
        )
        assertNull(continueEpisodeTitle(MediaItem("episode", name = "Show", type = "series", releaseInfo = "S01 E01 · Episode 1")))
        assertNull(continueEpisodeTitle(MediaItem("episode", name = "Show", type = "series", releaseInfo = "S01 E01 · Episode")))
        assertNull(continueEpisodeTitle(MediaItem("episode", name = "Show", type = "series", releaseInfo = "S01 E01 · Show")))
        assertNull(continueEpisodeTitle(MediaItem("movie", name = "Film", releaseInfo = "2022")))
    }

    @Test fun comingItemsKeepEveryAutoAddTitleAndUseTheNextEvent() {
        val today = LocalDate.of(2026, 12, 1)
        val movie = MediaItem("m", name = "Avengers", type = "movie", year = "2026", runtime = "2h 15m")
        val show = MediaItem("s", name = "Harry Potter", type = "series")
        val other = MediaItem("o", name = "Other", type = "movie")
        val events = listOf(
            ReleaseEvent(movie, today.plusDays(9), "Avengers", releaseLabel = "In cinemas"),
            ReleaseEvent(show, today.plusDays(2), "Episode 1", season = 1, episode = 1),
            ReleaseEvent(movie, today.plusDays(5), "Avengers", releaseLabel = "In cinemas")
        )
        val items = comingItems(listOf(movie, show, other), events)
        assertEquals(listOf("s", "m", "o"), items.map { it.media.mediaKey })
        assertEquals(today.plusDays(2), items[0].date)
        assertEquals(today.plusDays(5), items[1].date)
        assertNull(items[2].date)
    }

    @Test fun comingLabelAndSpecSplitTheEpisodeFromTheCode() {
        val day = LocalDate.of(2026, 12, 18)
        val show = MediaItem("s", name = "Show", type = "series")
        val pilot = ReleaseEvent(show, day, "Pilot", season = 2, episode = 4)
        val pilotItem = ComingItem(pilot.media, pilot, pilot.date)
        assertEquals("Pilot", comingLabel(pilotItem))
        assertEquals("S02 E04", comingSpec(pilotItem))

        val placeholder = pilot.copy(title = "Episode 1")
        assertEquals("NEXT EPISODE", comingLabel(ComingItem(show, placeholder, placeholder.date)))

        val movie = MediaItem("m", name = "Film", year = "2026", runtime = "2h 10m")
        val release = ReleaseEvent(movie, day, "Film", releaseLabel = "US · In cinemas")
        val movieItem = ComingItem(movie, release, release.date)
        assertEquals("In cinemas", comingLabel(movieItem))
        assertEquals("2026 · 2h 10m", comingSpec(movieItem))

        val undated = ComingItem(show, null, null)
        assertEquals("NEXT EPISODE", comingLabel(undated))
        assertEquals("TBA", comingSpec(undated))
    }

    @Test fun theRailShowsOneCardPerSeriesAndKeepsTheStartedEpisode() {
        val started = MediaItem("episode", name = "Show", type = "series", jellyfinSeriesId = "series-1", season = 2, episode = 4, lastPlayedAt = 10)
        val next = MediaItem("next", name = "Show", type = "series", jellyfinSeriesId = "series-1", season = 2, episode = 5, nextUp = true)
        val other = MediaItem("other", name = "Film")
        assertEquals(
            listOf("episode", "other"),
            continueCards(listOf(next, started, other)).map { it.id }
        )
    }

    @Test fun nextEpisodeFindsTheSiblingButNotItself() {
        val started = MediaItem("episode", name = "Show", type = "series", jellyfinSeriesId = "series-1", season = 2, episode = 4)
        val next = MediaItem("next", name = "Show", type = "series", jellyfinSeriesId = "series-1", season = 2, episode = 5, nextUp = true)
        assertEquals("next", nextEpisodeFor(started, listOf(started, next))?.id)
        assertNull(nextEpisodeFor(next, listOf(started, next)))
    }
    private val movies=HomeSection("anticipated_movie","Movies")
    private val series=HomeSection("anticipated_series","Series","series")
    @Test fun adjacentAnticipatedRowsShareOneBlock(){assertEquals(movies.id,anticipatedPairStart(listOf(movies,series)))}
    @Test fun reverseCustomOrderKeepsTheBlockAtItsFirstSection(){assertEquals(series.id,anticipatedPairStart(listOf(series,movies)))}
    @Test fun separatedCustomSectionsAreNeverMovedTogether(){assertNull(anticipatedPairStart(listOf(movies,HomeSection("watchlist","Watchlist"),series)))}
    @Test fun aDisabledSectionIsNeverReintroducedByGrouping(){assertNull(anticipatedPairStart(listOf(movies,series.copy(enabled=false))))}
}
