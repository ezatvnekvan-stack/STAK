package app.stak.nativeapp

import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.simkl.MirrorAction
import app.stak.nativeapp.data.simkl.SimklIds
import app.stak.nativeapp.data.simkl.SimklItem
import app.stak.nativeapp.data.simkl.SimklKind
import app.stak.nativeapp.data.simkl.mirrorActions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SimklMirrorTest {
    private val episode = MediaItem(
        id = "jellyfin:ep-1", imdbId = "tt1234567", type = "series", name = "Sharp Objects",
        year = "2018", season = 1, episode = 1, watched = true, jellyfinUserDataKnown = true,
    )
    private val movie = MediaItem(
        id = "jellyfin:movie-1", imdbId = "tt7654321", type = "movie", name = "Test Movie",
        year = "2021", watched = true, jellyfinUserDataKnown = true,
    )
    private val show = SimklItem(simklId = 123, kind = SimklKind.TV, title = "Sharp Objects", year = 2018, ids = SimklIds(simkl = 123, imdb = "tt1234567"), status = "watching")

    @Test fun jellyfinWatchedEpisodeNotInSimklBecomesAnEpisodeMirrorAction() {
        val actions = mirrorActions(listOf(episode), itemFor = { show }, episodeWatched = { _, _, _ -> false })
        assertEquals(1, actions.size)
        val action = actions.single() as MirrorAction.Episode
        assertEquals(1, action.season)
        assertEquals(1, action.episode)
        assertEquals(true, action.watched)
    }

    @Test fun alreadySyncedJellyfinStateProducesNoEchoWrite() {
        val actions = mirrorActions(listOf(episode), itemFor = { show }, episodeWatched = { _, _, _ -> true })
        assertTrue(actions.isEmpty())
    }

    @Test fun jellyfinUnwatchedEpisodeRemovesSimklWatchedState() {
        val unwatched = episode.copy(watched = false)
        val actions = mirrorActions(listOf(unwatched), itemFor = { show }, episodeWatched = { _, _, _ -> true })
        assertEquals(1, actions.size)
        assertEquals(false, (actions.single() as MirrorAction.Episode).watched)
    }

    @Test fun unwatchTombstoneSuppressesOlderJellyfinPlaysButNotNewerOnes() {
        val media = MediaItem(id = "tt1234567", imdbId = "tt1234567", type = "series", name = "Show", season = 1, episode = 2)
        val stones = mapOf("tt1234567:s1" to 5_000L, "tt1234567:1:2" to 5_000L)
        assertTrue(app.stak.nativeapp.data.simkl.isUnwatchSuppressed(stones, media, 1, 2, 4_999L))
        assertTrue(!app.stak.nativeapp.data.simkl.isUnwatchSuppressed(stones, media, 1, 2, 5_001L))
        val roundTrip = app.stak.nativeapp.data.simkl.parseUnwatchTombstones(app.stak.nativeapp.data.simkl.encodeUnwatchTombstones(stones))
        assertEquals(stones, roundTrip)
    }

    @Test fun movieUsesCompletedStatusAndSkipsUnknownUserData() {
        val tracked = SimklItem(simklId = 55, kind = SimklKind.MOVIE, title = "Test Movie", ids = SimklIds(simkl = 55, imdb = "tt7654321"), status = "plantowatch")
        val actions = mirrorActions(listOf(movie), itemFor = { tracked }, episodeWatched = { _, _, _ -> false })
        assertEquals(1, actions.size)
        assertEquals(true, (actions.single() as MirrorAction.Movie).watched)
        val synced = tracked.copy(status = "completed")
        assertTrue(mirrorActions(listOf(movie), itemFor = { synced }, episodeWatched = { _, _, _ -> false }).isEmpty())
        assertTrue(mirrorActions(listOf(movie.copy(jellyfinUserDataKnown = false)), itemFor = { tracked }, episodeWatched = { _, _, _ -> false }).isEmpty())
    }
}
