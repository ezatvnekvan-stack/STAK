package app.stak.nativeapp

import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.catalog.ContinueInfo
import app.stak.nativeapp.data.catalog.cleanEpisodeTitle
import app.stak.nativeapp.data.catalog.parseRuntimeMinutes
import app.stak.nativeapp.data.library.NowPlaying
import app.stak.nativeapp.data.library.NowPlayingProgress
import app.stak.nativeapp.ui.screens.continueMeta
import app.stak.nativeapp.ui.screens.continueTitleLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ContinueFormatTest {
    @Test fun parsesRuntimeLabelsFromMetadataAndJellyfin() {
        assertEquals(145, parseRuntimeMinutes("145 min"))
        assertEquals(53, parseRuntimeMinutes("53m"))
        assertEquals(85, parseRuntimeMinutes("1h 25m"))
        assertEquals(85, parseRuntimeMinutes("1h 25 min"))
        assertEquals(120, parseRuntimeMinutes("2h"))
        assertNull(parseRuntimeMinutes(""))
        assertNull(parseRuntimeMinutes("unknown"))
        assertNull(parseRuntimeMinutes("0 min"))
    }

    @Test fun cleansPlaceholderEpisodeNames() {
        assertEquals("Dirt", cleanEpisodeTitle("Dirt", "Sharp Objects"))
        assertNull(cleanEpisodeTitle("Episode 2", "Sharp Objects"))
        assertNull(cleanEpisodeTitle("Sharp Objects", "Sharp Objects"))
        assertNull(cleanEpisodeTitle("  ", "Sharp Objects"))
    }

    @Test fun liveMovieMetaShowsRuntimeAndRemainingNotOnlyTotal() {
        val movie = MediaItem(id = "tt22084616", imdbId = "tt22084616", type = "movie", name = "Spider-Man: Brand New Day")
        val live = NowPlayingProgress(
            media = movie,
            positionMs = 4_500_000L,
            durationMs = 8_700_000L,
            progress = 4_500_000f / 8_700_000f,
            paused = false,
        )
        val meta = continueMeta(movie, live, ContinueInfo(runtimeMinutes = 145))
        assertEquals("2h 25m · 1h 10m left", meta)
        assertEquals("Spider-Man: Brand New Day", continueTitleLine(movie, null))
    }

    @Test fun nextUpEpisodeShowsCodeAndRuntimeWhilePausedEpisodeShowsBoth() {
        val episode = MediaItem(
            id = "tt2649356", imdbId = "tt2649356", type = "series", name = "Sharp Objects",
            season = 1, episode = 2, nextUp = true,
        )
        val info = ContinueInfo(episodeTitle = "Dirt", runtimeMinutes = 53)
        assertEquals("S01 E02 · 53 min", continueMeta(episode, null, info))
        assertEquals("Sharp Objects · Dirt", continueTitleLine(episode, info))

        val paused = episode.copy(nextUp = false, progress = 0.5f)
        assertEquals("S01 E02 · 53 min · 27 min left", continueMeta(paused, null, info))
    }

    @Test fun unknownMetadataDoesNotInventRuntime() {
        val episode = MediaItem(id = "tt1", imdbId = "tt1", type = "series", name = "Show", season = 1, episode = 1, nextUp = true)
        assertEquals("S01 E01", continueMeta(episode, null, null))
        val movie = MediaItem(id = "tt2", imdbId = "tt2", type = "movie", name = "Movie")
        assertEquals("", continueMeta(movie, null, null))
    }
}
