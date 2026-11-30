package app.stak.nativeapp.ui.screens

import app.stak.nativeapp.data.net.DEFAULT_TORRENTIO_MANIFEST
import app.stak.nativeapp.data.acquisition.SourceSettings
import app.stak.nativeapp.data.net.StreamAddon
import app.stak.nativeapp.data.net.TorznabIndexer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class SourcesPresenterTest {
    private class FakeSources(
        private var torrentio: StreamAddon? = StreamAddon("torrentio", "Torrentio", DEFAULT_TORRENTIO_MANIFEST),
        private var failWrites: Boolean = false,
        private var failReads: Boolean = false
    ) : SourceSettings {
        var writes = 0
        override fun torrentio(): StreamAddon? {
            if (failReads) throw IOException("store unreadable")
            return torrentio
        }
        override fun setTorrentioEnabled(enabled: Boolean) {
            if (failWrites) throw IOException("store refused")
            writes++
            torrentio = torrentio?.copy(enabled = enabled)
        }
        override fun indexers(): List<TorznabIndexer> = emptyList()
        override fun saveIndexers(items: List<TorznabIndexer>) {}
        override fun zilean(): app.stak.nativeapp.data.acquisition.ZileanSource? = null
        override fun saveZilean(source: app.stak.nativeapp.data.acquisition.ZileanSource) {}
        override fun comet(): app.stak.nativeapp.data.acquisition.CometSource? = null
        override fun saveComet(source: app.stak.nativeapp.data.acquisition.CometSource) {}
    }

    @Test fun readsTheStoredSwitchState() {
        val state = SourcesPresenter(FakeSources(torrentio = StreamAddon("t", "Torrentio", "u", enabled = false))).current()
        assertFalse(state.torrentioEnabled)
        assertEquals("Built-in public source · off", state.torrentioStatus)
        assertEquals("u", state.manifestUrl)
        assertTrue(state.switchEnabled)
    }

    @Test fun anUnreadableStoreIsReportedNotThrown() {
        val state = SourcesPresenter(FakeSources(failReads = true)).current()
        assertTrue(state.readFailed)
        assertNull(state.torrentio)
        assertFalse(state.switchEnabled)
    }

    @Test fun switchingOffReturnsTheStoredState() {
        val fake = FakeSources()
        val state = SourcesPresenter(fake).applyTorrentio(false)
        assertEquals(1, fake.writes)
        assertFalse(state.torrentioEnabled)
        assertFalse(state.saveFailed)
    }

    @Test fun switchingBackOnRoundTrips() {
        val fake = FakeSources(torrentio = StreamAddon("t", "Torrentio", "u", enabled = false))
        val state = SourcesPresenter(fake).applyTorrentio(true)
        assertTrue(state.torrentioEnabled)
        assertEquals(1, fake.writes)
    }

    @Test fun aRefusedWriteKeepsTheOldStateAndFlagsTheFailure() {
        val fake = FakeSources(failWrites = true)
        val state = SourcesPresenter(fake).applyTorrentio(false)
        assertTrue(state.saveFailed)
        assertTrue(state.torrentioEnabled)
        assertEquals(0, fake.writes)
    }
}
