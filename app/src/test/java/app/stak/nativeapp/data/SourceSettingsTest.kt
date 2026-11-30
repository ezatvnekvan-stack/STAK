package app.stak.nativeapp.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import app.stak.nativeapp.data.acquisition.enabledIndexers
import app.stak.nativeapp.data.acquisition.NO_SOURCE_ENABLED
import app.stak.nativeapp.data.acquisition.SourceSearch
import app.stak.nativeapp.data.acquisition.SourceSettings
import app.stak.nativeapp.data.acquisition.sourcesReady
import app.stak.nativeapp.data.acquisition.sourcesSummary
import app.stak.nativeapp.data.net.DEFAULT_TORRENTIO_MANIFEST
import app.stak.nativeapp.data.net.NabQuery
import app.stak.nativeapp.data.net.StreamAddon
import app.stak.nativeapp.data.net.TorznabIndexer

class SourceSettingsTest {
    private class FakeSourceSettings(
        private var torrentio: StreamAddon? = StreamAddon("torrentio", "Torrentio", DEFAULT_TORRENTIO_MANIFEST),
        private var items: List<TorznabIndexer> = emptyList()
    ) : SourceSettings {
        val savedTorrentio = mutableListOf<Boolean>()
        override fun torrentio(): StreamAddon? = torrentio
        override fun setTorrentioEnabled(enabled: Boolean) {
            torrentio = torrentio?.copy(enabled = enabled)
            savedTorrentio += enabled
        }
        override fun indexers(): List<TorznabIndexer> = items
        override fun saveIndexers(items: List<TorznabIndexer>) { this.items = items }
        private var zileanSource: app.stak.nativeapp.data.acquisition.ZileanSource? = null
        override fun zilean(): app.stak.nativeapp.data.acquisition.ZileanSource? = zileanSource
        override fun saveZilean(source: app.stak.nativeapp.data.acquisition.ZileanSource) { zileanSource = source }
        private var cometSource: app.stak.nativeapp.data.acquisition.CometSource? = null
        override fun comet(): app.stak.nativeapp.data.acquisition.CometSource? = cometSource
        override fun saveComet(source: app.stak.nativeapp.data.acquisition.CometSource) { cometSource = source }
    }

    private fun indexer(name: String, enabled: Boolean = true) =
        TorznabIndexer(id = name.lowercase(), name = name, url = "https://$name.test/torznab/api", enabled = enabled)

    @Test fun summaryNamesBothFamilies() {
        assertEquals("Torrentio + 2 indexers", sourcesSummary(StreamAddon("t", "Torrentio", "u"), listOf(indexer("A"), indexer("B"))))
    }

    @Test fun summaryUsesSingularForOneIndexer() {
        assertEquals("Torrentio + 1 indexer", sourcesSummary(StreamAddon("t", "Torrentio", "u"), listOf(indexer("A"))))
    }

    @Test fun summarySaysWhenNothingIsConfigured() {
        assertEquals("Torrentio + no indexers", sourcesSummary(StreamAddon("t", "Torrentio", "u"), emptyList()))
    }

    @Test fun summaryCountsOnlyEnabledIndexers() {
        assertEquals("Torrentio + 1 indexer", sourcesSummary(StreamAddon("t", "Torrentio", "u"), listOf(indexer("A"), indexer("B", enabled = false))))
    }

    @Test fun summaryReportsTorrentioOff() {
        assertEquals("Torrentio off + 1 indexer", sourcesSummary(StreamAddon("t", "Torrentio", "u", enabled = false), listOf(indexer("A"))))
    }

    @Test fun aMissingTorrentioEntryCountsAsOff() {
        assertEquals("Torrentio off + no indexers", sourcesSummary(null, emptyList()))
    }

    @Test fun readyRequiresAtLeastOneEnabledSource() {
        assertTrue(sourcesReady(StreamAddon("t", "Torrentio", "u"), emptyList()))
        assertTrue(sourcesReady(StreamAddon("t", "Torrentio", "u", enabled = false), listOf(indexer("A"))))
        assertFalse(sourcesReady(StreamAddon("t", "Torrentio", "u", enabled = false), emptyList()))
        assertFalse(sourcesReady(null, listOf(indexer("A", enabled = false))))
    }

    @Test fun enabledIndexersDropsSwitchOffEntries() {
        assertEquals(listOf("a"), enabledIndexers(listOf(indexer("A"), indexer("B", enabled = false))).map { it.id })
    }

    @Test fun findingSourcesRefusesToSearchWithEverythingOff() {
        val fake = FakeSourceSettings(torrentio = StreamAddon("t", "Torrentio", "u", enabled = false), items = listOf(indexer("A", enabled = false)))
        try {
            runBlocking { SourceSearch.search(NabQuery("movie", "tt1234567", title = "Film"), sources = fake) }
            fail("Expected the search to refuse with no enabled source")
        } catch (error: IllegalArgumentException) {
            assertEquals(NO_SOURCE_ENABLED, error.message)
        }
    }

    @Test fun togglingThroughTheInterfaceIsReportedToTheStore() {
        val fake = FakeSourceSettings()
        fake.setTorrentioEnabled(false)
        assertEquals(listOf(false), fake.savedTorrentio)
        assertFalse(fake.torrentio()!!.enabled)
        fake.setTorrentioEnabled(true)
        assertTrue(fake.torrentio()!!.enabled)
        assertEquals(listOf(false, true), fake.savedTorrentio)
    }
}
