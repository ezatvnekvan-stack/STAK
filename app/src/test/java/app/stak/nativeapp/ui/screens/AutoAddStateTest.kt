package app.stak.nativeapp.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoAddStateTest {
    @Test fun aNewSeriesIsNotFollowing() {
        val status = autoAddStatus(following = false, paused = false, trackedEpisodes = null)
        assertEquals("NOT FOLLOWING", status.label)
        assertEquals("cached releases only", status.detail)
        assertFalse(status.active)
        assertFalse(autoAddIndicatorLit(status))
    }

    @Test fun aPausedRuleSaysSoBeforeCountingEpisodes() {
        val status = autoAddStatus(following = true, paused = true, trackedEpisodes = 12)
        assertEquals("PAUSED", status.label)
        assertEquals("automatic additions paused", status.detail)
        assertFalse(status.active)
        assertTrue(autoAddIndicatorLit(status))
    }

    @Test fun anActiveRuleCountsTrackedEpisodes() {
        val status = autoAddStatus(following = true, paused = false, trackedEpisodes = 12)
        assertEquals("ACTIVE", status.label)
        assertEquals("12 episodes tracked", status.detail)
        assertTrue(status.active)
    }

    @Test fun anActiveRuleWithoutEpisodesWaitsForTheFirstCheck() {
        assertEquals("waiting for the first check", autoAddStatus(true, false, 0).detail)
        assertEquals("waiting for the first check", autoAddStatus(true, false, null).detail)
    }

    @Test fun startSeasonFollowsTheLastWatchedSeason() {
        assertEquals(1, autoAddStartSeason(null))
        assertEquals(1, autoAddStartSeason(emptyList()))
        assertEquals(3, autoAddStartSeason(listOf(1, 2)))
        assertEquals(4, autoAddStartSeason(listOf(1, 3, 2)))
        assertEquals(1, autoAddStartSeason(listOf(0)))
    }

    @Test fun skippedSeasonsCoverEverythingBeforeTheStart() {
        assertEquals(emptyList<Int>(), autoAddSkippedSeasons(1))
        assertEquals(listOf(1, 2), autoAddSkippedSeasons(3))
    }

    @Test fun startNoteExplainsWhatIsSkipped() {
        assertEquals("every season", autoAddStartSeasonNote(1))
        assertEquals("earlier seasons skipped", autoAddStartSeasonNote(2))
    }

    @Test fun aPresetProfileReadsAsDefault() {
        assertEquals("Default", autoAddProfileLabel("4K HDR", setOf("4K HDR", "1080p")))
        assertEquals("My profile", autoAddProfileLabel("My profile", setOf("4K HDR")))
    }

    @Test fun thePrimaryActionChangesWithTheRuleState() {
        assertEquals("Follow series", autoAddActionLabel(following = false))
        assertEquals("Save changes", autoAddActionLabel(following = true))
    }
}
