package app.stak.nativeapp.ui.screens

import app.stak.nativeapp.data.acquisition.SourceFilters
import app.stak.nativeapp.data.SourceRelease
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import app.stak.nativeapp.data.Episode

class FindSourcesStateTest {
    private fun release(
        name: String,
        resolution: String = "1080p",
        hash: String? = null,
        addon: String? = null,
        sizeGb: Long = 10
    ) = SourceRelease(
        name = name,
        resolution = resolution,
        infoHash = hash,
        sizeBytes = sizeGb * 1073741824L,
        torrentSizeBytes = sizeGb * 1073741824L,
        addonName = addon
    )

    @Test fun countLineShowsCachedAndFoundOnlyWhenTheyDiffer() {
        assertEquals("3 cached", sourcesCountLabel(3, 3))
        assertEquals("3 cached · 12 found", sourcesCountLabel(3, 12))
        assertEquals("0 cached", sourcesCountLabel(0, 0))
    }

    @Test fun anEmptySeasonPackFilterSaysSoFirst() {
        val title = sourcesEmptyTitle(SourceFilters(), packs = true, isSeries = true, showAll = false, remaining = 0)
        assertEquals("No matching season pack", title)
    }

    @Test fun pendingMetadataChecksOutrankTheFilterExplanation() {
        val title = sourcesEmptyTitle(SourceFilters(), packs = false, isSeries = true, showAll = false, remaining = 4)
        assertEquals("No cached matches yet", title)
    }

    @Test fun cachedOnlyAndFreeTextFiltersReadDifferently() {
        assertEquals("No cached releases", sourcesEmptyTitle(SourceFilters(cachedOnly = true), false, false, false, 0))
        assertEquals("No releases match your filters", sourcesEmptyTitle(SourceFilters(cachedOnly = false), false, false, false, 0))
    }

    @Test fun bodyExplainsWhetherAnythingWasFound() {
        assertEquals(
            "Refresh cache checks, search individual episodes, or adjust the source filters.",
            sourcesEmptyBody(0)
        )
        assertEquals(
            "12 releases were found, but none are confirmed in the TorBox cache. Turn on Show uncached in Source filters, or try a more popular release.",
            sourcesEmptyBody(12)
        )
    }

    @Test fun providerProgressGroupsBySourceAndCapsTheLine() {
        val rows = listOf(
            release("A", addon = "Torrentio"),
            release("B", addon = "Torrentio"),
            release("C", addon = "Comet"),
            release("D", addon = "Comet"),
            release("E", addon = "Comet")
        )
        assertEquals("Torrentio 2 · Comet 3", sourcesProviderProgress(rows))
        assertNull(sourcesProviderProgress(emptyList()))
    }

    @Test fun providerProgressFallsBackToTheIndexerName() {
        val rows = listOf(SourceRelease(name = "A", indexer = "Comet"), SourceRelease(name = "B"))
        assertEquals("Comet 1 · Sources 1", sourcesProviderProgress(rows))
    }

    @Test fun filterCountsFollowTheCacheFilter() {
        val rows = listOf(
            release("4K cached", resolution = "2160p", hash = "a".repeat(40)),
            release("4K unknown", resolution = "2160p", hash = "b".repeat(40)),
            release("1080", resolution = "1080p", hash = "c".repeat(40))
        )
        val cached = setOf("a".repeat(40), "c".repeat(40))
        assertEquals(1, sourcesFilterCount(rows, cached, cachedOnly = true, resolution = "2160p"))
        assertEquals(2, sourcesFilterCount(rows, cached, cachedOnly = false, resolution = "2160p"))
    }

    @Test fun hiddenEpisodesCountsEveryIndividualReleaseInTheList() {
        val rows = listOf(
            release("Show.S02.1080p.WEB-DL", hash = "a".repeat(40)),
            release("Show.S02E01.1080p.WEB-DL", hash = "b".repeat(40)),
            release("Show.S02E02.1080p.WEB-DL", hash = "c".repeat(40)),
            release("Other.Show.S02E03.1080p.WEB-DL", hash = "d".repeat(40))
        )
        assertEquals(3, sourcesHiddenEpisodes(rows, rows.mapNotNull { it.infoHash }.toSet(), SourceFilters(), 2))
    }

    @Test fun remainingCopyIsSingularForOneRelease() {
        assertEquals("Check remaining 1 release", sourcesRemainingLabel(1))
        assertEquals("Check remaining 5 releases", sourcesRemainingLabel(5))
        assertEquals("1 release still needs metadata checks", sourcesRemainingNote(1))
        assertEquals("5 releases still need metadata checks", sourcesRemainingNote(5))
    }

    @Test fun packModeLabelMatchesTheTabs() {
        assertEquals("packs", sourcesPackModeLabel(true))
        assertEquals("episode", sourcesPackModeLabel(false))
    }
}
