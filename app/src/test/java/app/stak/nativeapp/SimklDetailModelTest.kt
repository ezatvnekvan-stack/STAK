package app.stak.nativeapp

import app.stak.nativeapp.data.Episode
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.simkl.SeasonWatchState
import app.stak.nativeapp.data.simkl.SimklIds
import app.stak.nativeapp.data.simkl.SimklKind
import app.stak.nativeapp.data.simkl.SimklPlayback
import app.stak.nativeapp.data.simkl.SimklItem
import app.stak.nativeapp.data.simkl.activePlaybackRows
import app.stak.nativeapp.data.simkl.watchDateMillis
import app.stak.nativeapp.data.simkl.watchDateOf
import app.stak.nativeapp.data.simkl.watchDateAllowed
import app.stak.nativeapp.data.simkl.watchActivity
import app.stak.nativeapp.data.simkl.mergeContinueWatching
import app.stak.nativeapp.data.simkl.nextEpisodeFor
import app.stak.nativeapp.data.simkl.parseNextEpisode
import app.stak.nativeapp.data.simkl.sameContinueTitle
import app.stak.nativeapp.data.simkl.seasonWatchProgress
import app.stak.nativeapp.data.simkl.simklStatusLabel
import app.stak.nativeapp.data.simkl.statusOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SimklDetailModelTest {
    @Test fun watchDatesRoundTripThroughUtcMidnightAndRejectFutureDays() {
        val day = LocalDate.of(2026, 12, 29)
        val millis = watchDateMillis(day)
        assertEquals("2026-12-29T00:00:00Z", java.time.Instant.ofEpochMilli(millis).toString())
        assertEquals(day, watchDateOf(millis))
        assertTrue(watchDateAllowed(day, day))
        assertTrue(watchDateAllowed(day.minusDays(1), day))
        assertFalse(watchDateAllowed(day.plusDays(1), day))
    }

    @Test fun activityStripCountsEpisodesAndMoviesAndSkipsUnknownDate() {
        val today = LocalDate.of(2026, 12, 29)
        val episodes = listOf(
            app.stak.nativeapp.data.db.SimklEpisodeEntity(1, 1, 1, watchDateMillis(today), null),
            app.stak.nativeapp.data.db.SimklEpisodeEntity(1, 1, 2, watchDateMillis(today.minusDays(1)), null),
            app.stak.nativeapp.data.db.SimklEpisodeEntity(1, 1, 3, app.stak.nativeapp.data.simkl.SIMKL_UNKNOWN_DATE_MS, null),
        )
        val movies = listOf(
            SimklItem(9, SimklKind.MOVIE, title = "Film", status = "completed", lastWatchedAt = watchDateMillis(today.minusDays(2))),
            SimklItem(10, SimklKind.MOVIE, title = "Plan", status = "plantowatch", lastWatchedAt = watchDateMillis(today)),
        )
        val days = watchActivity(episodes, movies, days = 5, today = today, zone = java.time.ZoneOffset.UTC)
        assertEquals(5, days.size)
        assertEquals(1, days.first { it.date == today }.count)
        assertEquals(1, days.first { it.date == today.minusDays(1) }.count)
        assertEquals(1, days.first { it.date == today.minusDays(2) }.count)
        assertEquals(3, days.sumOf { it.count })
    }

    @Test fun parsesNextEpisodeCode() {
        val ref = parseNextEpisode("S01E02")!!
        assertEquals(1, ref.season)
        assertEquals(2, ref.episode)
        assertEquals("S01E02", ref.code)
        assertEquals(12, parseNextEpisode("s12e7")!!.season)
        assertNull(parseNextEpisode(null))
        assertNull(parseNextEpisode("E02"))
    }

    @Test fun seasonProgressStates() {
        assertEquals(SeasonWatchState.NONE, seasonWatchProgress(0, 10).state)
        assertEquals(SeasonWatchState.NONE, seasonWatchProgress(0, 0).state)
        val partial = seasonWatchProgress(3, 10)
        assertEquals(SeasonWatchState.PARTIAL, partial.state)
        assertEquals(0.3f, partial.fraction, 0.0001f)
        assertEquals(SeasonWatchState.FULL, seasonWatchProgress(10, 10).state)
        assertEquals(1f, seasonWatchProgress(12, 10).fraction, 0.0001f)
    }

    @Test fun statusLabelsAndMovieOptions() {
        assertEquals("WATCHING", simklStatusLabel("watching"))
        assertEquals("PLAN TO WATCH", simklStatusLabel("plantowatch"))
        assertEquals("TRACK", simklStatusLabel(null))
        assertEquals(listOf("plantowatch", "completed", "dropped"), statusOptions(false))
        assertEquals(5, statusOptions(true).size)
    }

    @Test fun nextEpisodeFollowsLocalWatchedFlagsAndSkipsFutureEpisodes() {
        val today = LocalDate.of(2026, 12, 25)
        val episodes = listOf(
            Episode(1, 1, "One", released = "2026-12-26", watched = false),
            Episode(1, 2, "Two", released = "2026-12-26", watched = false),
            Episode(1, 3, "Three", released = "2027-01-04", watched = false),
        )
        assertEquals("S01E01", nextEpisodeFor(episodes, "S01E01", today)?.code)
        assertEquals("S01E02", nextEpisodeFor(episodes.map { it.copy(watched = it.episode == 1) }, "S01E01", today)?.code)
        // E1 and E2 watched, E3 is still in the future and no server fallback: caught up.
        assertNull(nextEpisodeFor(episodes.map { it.copy(watched = it.episode <= 2) }, null, today))
        // Unwatching E2 brings it back as the next episode.
        assertEquals("S01E02", nextEpisodeFor(episodes.map { it.copy(watched = it.episode == 1) }, "S01E03", today)?.code)
        // No metadata episodes: fall back to the server's code.
        assertEquals("S02E01", nextEpisodeFor(emptyList(), "S02E01", today)?.code)
    }

    @Test fun activePlaybackRowsDropWatchedEpisodesAndCompletedTitles() {
        val show = SimklItem(simklId = 10, kind = SimklKind.TV, title = "Show", ids = SimklIds(simkl = 10), status = "watching")
        val movie = SimklItem(simklId = 20, kind = SimklKind.MOVIE, title = "Movie", ids = SimklIds(simkl = 20), status = "completed")
        val pausedWatched = SimklPlayback(playbackId = 1, kind = SimklKind.TV, simklId = 10, title = "Show", season = 1, episode = 1, progress = 0.0, ids = SimklIds(simkl = 10))
        val pausedNext = SimklPlayback(playbackId = 2, kind = SimklKind.TV, simklId = 10, title = "Show", season = 1, episode = 2, progress = 40.0, ids = SimklIds(simkl = 10))
        val pausedMovie = SimklPlayback(playbackId = 3, kind = SimklKind.MOVIE, simklId = 20, title = "Movie", progress = 30.0, ids = SimklIds(simkl = 20))
        val active = activePlaybackRows(
            listOf(pausedWatched, pausedNext, pausedMovie),
            listOf(show, movie),
            mapOf(10L to setOf(1 to 1)),
        )
        assertEquals(listOf(2L), active.map { it.playbackId })
    }

    @Test fun continueMergePrefersSimklNextUpAndKeepsLiveProgressForSameEpisode() {
        val liveStale = MediaItem(id = "tt111", imdbId = "tt111", type = "series", name = "Severance", year = "2022", progress = .62f, season = 1, episode = 3, positionMs = 120_000)
        val simklNext = MediaItem(id = "tt111", imdbId = "tt111", type = "series", name = "Severance", year = "2022", progress = .0f, season = 1, episode = 2, nextUp = true)
        val otherServer = MediaItem(id = "tt222", imdbId = "tt222", type = "movie", name = "Dune", year = "2021", progress = .4f)
        val merged = mergeContinueWatching(listOf(liveStale), listOf(simklNext, otherServer))
        assertEquals(2, merged.size)
        // Jellyfin's stale next-up row on another episode no longer hides Simkl's next episode.
        assertEquals(2, merged[0].episode)
        assertEquals("tt222", merged[1].imdbId)
        assertTrue(sameContinueTitle(liveStale, simklNext))
        assertFalse(sameContinueTitle(liveStale, otherServer))

        // Same episode: the live Jellyfin resume overlays its fresh progress on the Simkl row.
        val liveSame = liveStale.copy(episode = 2, nextUp = false)
        val sameMerged = mergeContinueWatching(listOf(liveSame), listOf(simklNext))
        assertEquals(1, sameMerged.size)
        assertEquals(.62f, sameMerged[0].progress, 0.001f)

        // Unknown-to-Simkl Jellyfin rows are appended; legacy mode keeps live rows first.
        assertEquals(listOf(liveStale), mergeContinueWatching(listOf(liveStale), emptyList()))
        assertEquals(listOf(otherServer), mergeContinueWatching(emptyList(), listOf(otherServer)))
        val legacy = mergeContinueWatching(listOf(liveStale), listOf(simklNext), simklWins = false)
        assertEquals(3, legacy[0].episode)
    }
}
