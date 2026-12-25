package app.stak.nativeapp.ui.screens

import app.stak.nativeapp.data.Episode
import app.stak.nativeapp.data.SourceRelease
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TitleStateTest {
    private fun episode(season: Int, number: Int) = Episode(season, number, "Episode $number")
    private fun release(name: String) = SourceRelease(name = name, resolution = "1080p")

    @Test fun jellyfinLibraryStateDistinguishesPresentAbsentAndDisconnected() {
        assertEquals(JellyfinLibraryState.InLibrary, jellyfinLibraryState(available = true, connected = true))
        assertEquals(JellyfinLibraryState.NotInLibrary, jellyfinLibraryState(available = false, connected = true))
        assertEquals(JellyfinLibraryState.Disconnected, jellyfinLibraryState(available = false, connected = false))
        assertEquals("In library on Jellyfin", jellyfinLibraryDescription(JellyfinLibraryState.InLibrary))
        assertEquals("Not in library on Jellyfin", jellyfinLibraryDescription(JellyfinLibraryState.NotInLibrary))
        assertTrue(jellyfinLibraryDescription(JellyfinLibraryState.Disconnected).contains("not connected"))
    }

    @Test fun seasonFallsBackToTheFirstOneTheTitleHas() {
        assertEquals(2, titleInitialSeason(2, listOf(1, 2, 3)))
        assertEquals(1, titleInitialSeason(null, listOf(1, 2, 3)))
        assertEquals(1, titleInitialSeason(9, listOf(1, 2, 3)))
        assertEquals(1, titleInitialSeason(null, emptyList()))
    }

    @Test fun episodePrefersTheCallerEpisodeThenTheSeasonStart() {
        val episodes = listOf(episode(1, 1), episode(2, 1), episode(2, 2))
        assertEquals(2, titleInitialEpisode(episodes, 2, 2 to 2)!!.episode)
        assertEquals(2, titleInitialEpisode(episodes, 2, 2 to 2)!!.season)
        assertEquals(1, titleInitialEpisode(episodes, 2, null)!!.episode)
        assertEquals(1, titleInitialEpisode(episodes, 2, 1 to 1)!!.season)
        assertNull(titleInitialEpisode(emptyList(), 2, null))
    }

    @Test fun missingSeasonsSkipSpecialsAndLoadedOnes() {
        assertEquals(listOf(2, 3), titleMissingSeasons(listOf(0, 1, 2, 3), setOf(1)))
        assertEquals(emptyList<Int>(), titleMissingSeasons(listOf(1), setOf(1)))
    }

    @Test fun fingerprintChangesWithEveryInputThatAffectsACachedSearch() {
        val base = titleSourceFingerprint("account", "config", "series", "tt1", 1, 2, false)
        assertEquals(base, titleSourceFingerprint("account", "config", "series", "tt1", 1, 2, false))
        assertTrue(base != titleSourceFingerprint("account", "config", "series", "tt1", 2, 2, false))
        assertTrue(base != titleSourceFingerprint("account", "config", "series", "tt1", 1, 3, false))
        assertTrue(base != titleSourceFingerprint("account", "config", "series", "tt1", 1, 2, true))
        assertTrue(base != titleSourceFingerprint("other", "config", "series", "tt1", 1, 2, false))
    }

    @Test fun anOldRunningSearchIsInterruptedOnlyWhenTheRequestChanged() {
        assertTrue(sourceSearchInterrupted(true, "a", "b"))
        assertFalse(sourceSearchInterrupted(true, "a", "a"))
        assertFalse(sourceSearchInterrupted(false, "a", "b"))
    }

    @Test fun aFreshResultIsReusedUnlessTheUserForcesOrItFailed() {
        val now = 1_000_000L
        assertFalse(sourceRefreshDue("a", "a", now - 1_000, now, force = false, hasError = false))
        assertTrue(sourceRefreshDue("a", "a", now - 1_000, now, force = true, hasError = false))
        assertTrue(sourceRefreshDue("a", "a", now - 1_000, now, force = false, hasError = true))
        assertTrue(sourceRefreshDue("a", "b", now - 1_000, now, force = false, hasError = false))
        assertTrue(sourceRefreshDue("a", "a", now - 60_000, now, force = false, hasError = false))
    }

    @Test fun aNeverFinishedSearchIsAlwaysDue() {
        val now = 1_700_000_000_000L
        assertTrue(sourceRefreshDue("a", "a", 0L, now, force = false, hasError = false))
    }

    @Test fun moviesMatchEveryRelease() {
        val matches = sourceMatchesRequest("movie", packs = false, season = 1, episode = null)
        assertTrue(matches(release("Film.2024.1080p")))
        assertTrue(matches(release("Anything")))
    }

    @Test fun aPackRequestKeepsSeasonPacksOnly() {
        val matches = sourceMatchesRequest("series", packs = true, season = 2, episode = episode(2, 1))
        assertTrue(matches(release("Show.S02.1080p.WEB-DL")))
        assertFalse(matches(release("Show.S02E01.1080p.WEB-DL")))
    }

    @Test fun anEpisodeRequestKeepsThatEpisodeOnly() {
        val matches = sourceMatchesRequest("series", packs = false, season = 2, episode = episode(2, 5))
        assertTrue(matches(release("Show.S02E05.1080p.WEB-DL")))
        assertFalse(matches(release("Show.S02E04.1080p.WEB-DL")))
        assertFalse(matches(release("Show.S02.1080p.WEB-DL")))
    }

    @Test fun anEpisodeRequestWithoutASelectedEpisodeLetsEverythingThrough() {
        val matches = sourceMatchesRequest("series", packs = false, season = 2, episode = null)
        assertTrue(matches(release("Show.S02E05.1080p.WEB-DL")))
    }
}
