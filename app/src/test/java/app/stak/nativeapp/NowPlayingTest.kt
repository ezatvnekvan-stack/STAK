package app.stak.nativeapp

import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.library.NowPlaying
import app.stak.nativeapp.data.library.NowPlayingSignal
import app.stak.nativeapp.data.library.NowPlayingTracker
import app.stak.nativeapp.data.library.arrangeContinueWatching
import app.stak.nativeapp.data.library.nowPlayingMatches
import app.stak.nativeapp.data.library.parseNowPlayingSignal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NowPlayingTest {
    private val server = "http://jellyfin.local:8096"

    private fun playbackMessage(
        type: String = "PlaybackProgress",
        userId: String = "user-1",
        positionTicks: Long = 150_000_000L,
        runTimeTicks: Long = 600_000_000L,
        isPaused: Boolean = false,
        itemId: String = "ep-1",
        imdb: String = "tt1234567",
        season: Int = 1,
        episode: Int = 1,
    ): String = """
        {"MessageType":"$type","Data":{
          "UserId":"$userId","SessionId":"sess-1",
          "PlaybackInfo":{"PositionTicks":$positionTicks,"SessionId":"sess-1"},
          "PlayState":{"PositionTicks":$positionTicks,"IsPaused":$isPaused},
          "Item":{"Id":"$itemId","Type":"Episode","Name":"Pilot","SeriesName":"Test Show","SeriesId":"series-1",
            "ParentIndexNumber":$season,"IndexNumber":$episode,"RunTimeTicks":$runTimeTicks,
            "SeriesProviderIds":{"Imdb":"$imdb"},"ProviderIds":{"Imdb":"$imdb"}}
        }}
    """.trimIndent()

    @Test fun parsesEpisodePlaybackAndTicksConvertToMilliseconds() {
        val signal = parseNowPlayingSignal(playbackMessage(), "user-1", server, now = 1_000L)
        val np = (signal as NowPlayingSignal.Update).value
        assertEquals("Test Show", np.media.name)
        assertEquals(1, np.media.season)
        assertEquals(1, np.media.episode)
        assertEquals("tt1234567", np.media.imdbId)
        assertEquals(15_000L, np.positionMs)
        assertEquals(60_000L, np.durationMs)
        assertEquals("sess-1", np.sessionId)
        assertFalse(np.paused)
        assertEquals(.25f, NowPlayingTracker.progressAt(np, 1_000L), 0.001f)
        // Playing: the position advances between WebSocket/session updates.
        assertEquals(25_000L, NowPlayingTracker.positionAt(np, 11_000L))
        assertEquals(25f / 60f, NowPlayingTracker.progressAt(np, 11_000L), 0.001f)
    }

    @Test fun pausedPlaybackDoesNotAdvanceAndClampsAtDuration() {
        val signal = parseNowPlayingSignal(playbackMessage(isPaused = true), "user-1", server, now = 1_000L)
        val np = (signal as NowPlayingSignal.Update).value
        assertTrue(np.paused)
        assertEquals(15_000L, NowPlayingTracker.positionAt(np, 100_000L))
        val atEnd = np.copy(paused = false, updatedAt = 0L)
        assertEquals(60_000L, NowPlayingTracker.positionAt(atEnd, 500_000L))
        assertEquals(1f, NowPlayingTracker.progressAt(atEnd, 500_000L), 0.0001f)
    }

    @Test fun stoppedClearsAndOtherUsersOrMessagesAreIgnored() {
        assertEquals(NowPlayingSignal.Clear, parseNowPlayingSignal(playbackMessage(type = "PlaybackStopped"), "user-1", server, 1_000L))
        assertEquals(NowPlayingSignal.Ignore, parseNowPlayingSignal(playbackMessage(userId = "other"), "user-1", server, 1_000L))
        assertEquals(NowPlayingSignal.Ignore, parseNowPlayingSignal("""{"MessageType":"LibraryChanged","Data":{}}""", "user-1", server, 1_000L))
        assertEquals(NowPlayingSignal.Ignore, parseNowPlayingSignal("not json", "user-1", server, 1_000L))
    }

    @Test fun progressOnlyUpdateKeepsExistingMediaWhenItemIsMissing() {
        val first = (parseNowPlayingSignal(playbackMessage(), "user-1", server, 1_000L) as NowPlayingSignal.Update).value
        val update = """{"MessageType":"PlaybackProgress","Data":{"UserId":"user-1","SessionId":"sess-1","PlayState":{"PositionTicks":300000000,"IsPaused":false}}}"""
        val next = (parseNowPlayingSignal(update, "user-1", server, 5_000L, first) as NowPlayingSignal.Update).value
        assertEquals(first.media, next.media)
        assertEquals(30_000L, next.positionMs)
    }

    @Test fun playingTitleMovesToFrontAndKeepsSimklArtwork() {
        val simklNextUp = MediaItem(
            id = "tt1234567", imdbId = "tt1234567", type = "series", name = "Test Show", year = "2024",
            poster = "simkl-poster", background = "simkl-bg", season = 1, episode = 2, nextUp = true,
        )
        val other = MediaItem(id = "tt9999999", imdbId = "tt9999999", type = "movie", name = "Other Movie")
        val playing = MediaItem(
            id = "jellyfin:ep-1", imdbId = "tt1234567", type = "series", name = "Test Show",
            jellyfinId = "ep-1", jellyfinSeriesId = "series-1", season = 1, episode = 1,
        )
        val arranged = arrangeContinueWatching(listOf(other, simklNextUp), playing)
        assertEquals(2, arranged.size)
        val top = arranged[0]
        assertEquals("tt1234567", top.imdbId)
        assertEquals("simkl-poster", top.poster)
        assertEquals(1, top.season)
        assertEquals(1, top.episode)
        assertFalse(top.nextUp)
        assertEquals("tt9999999", arranged[1].imdbId)

        val live = NowPlaying(media = playing, positionMs = 0, durationMs = 100, paused = false, updatedAt = 0, sessionId = null)
        assertTrue(nowPlayingMatches(top, live))
        assertFalse(nowPlayingMatches(arranged[1], live))
    }

    @Test fun mergeStalePollKeepsLocalClockMoving() {
        val current = NowPlaying(
            media = MediaItem(id = "jellyfin:movie-1", type = "movie", name = "Live Movie"),
            positionMs = 10_000L, durationMs = 60_000L, paused = false, updatedAt = 1_000L, sessionId = "s1",
        )
        // A poll repeating the same old position must not reset updatedAt/position.
        val stale = current.copy(positionMs = 10_000L, updatedAt = 11_000L)
        val merged = app.stak.nativeapp.data.library.mergeNowPlaying(current, stale, now = 11_000L)
        assertEquals(1_000L, merged.updatedAt)
        assertEquals(20_000L, NowPlayingTracker.positionAt(merged, 11_000L))
        // A real forward report advances the anchor.
        val forward = current.copy(positionMs = 22_000L, updatedAt = 12_000L)
        val moved = app.stak.nativeapp.data.library.mergeNowPlaying(merged, forward, now = 12_000L)
        assertEquals(12_000L, moved.updatedAt)
        assertEquals(22_000L, moved.positionMs)
        // Pause/resume changes are accepted immediately.
        val paused = current.copy(positionMs = 15_000L, paused = true, updatedAt = 13_000L)
        val accepted = app.stak.nativeapp.data.library.mergeNowPlaying(merged, paused, now = 13_000L)
        assertTrue(accepted.paused)
        assertEquals(15_000L, accepted.positionMs)
    }

    @Test fun untrackedNowPlayingTitleIsPrependedTemporarily() {
        val playing = MediaItem(id = "jellyfin:movie-1", imdbId = "tt500", type = "movie", name = "Live Movie", jellyfinId = "movie-1")
        val existing = MediaItem(id = "tt600", imdbId = "tt600", type = "movie", name = "Saved Movie")
        val arranged = arrangeContinueWatching(listOf(existing), playing)
        assertEquals(listOf("Live Movie", "Saved Movie"), arranged.map { it.name })
        assertEquals(listOf(existing), arrangeContinueWatching(listOf(existing), null))
    }
}
