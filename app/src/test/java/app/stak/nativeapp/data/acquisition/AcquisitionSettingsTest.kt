package app.stak.nativeapp.data.acquisition

import app.stak.nativeapp.data.library.LibrarySettings
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AcquisitionSettingsTest {
    private class FakeAcquisition(private val key: String) : AcquisitionSettings {
        override fun torboxKey(): String = key
    }

    private class FakeLibrary(private val connected: Boolean, private val url: String) : LibrarySettings {
        override fun jellyfinConnected(): Boolean = connected
        override fun serverUrl(): String = url
    }

    @Test fun anEmptyKeyIsNoKey() {
        assertFalse(FakeAcquisition("").hasTorboxKey())
        assertFalse(FakeAcquisition("   ").hasTorboxKey())
        assertTrue(FakeAcquisition("secret").hasTorboxKey())
    }

    @Test fun onlyAnImportableCachedReleaseOfTheCurrentAccountCanBeAdded() {
        assertTrue(canAddSource(canImport = true, cached = true, accountMatches = true))
    }

    @Test fun aReleaseWithoutAnImportableTorrentIsRefused() {
        assertFalse(canAddSource(canImport = false, cached = true, accountMatches = true))
    }

    @Test fun anUnconfirmedReleaseIsRefused() {
        assertFalse(canAddSource(canImport = true, cached = false, accountMatches = true))
    }

    @Test fun aChangedTorBoxAccountRefusesOlderResults() {
        assertFalse(canAddSource(canImport = true, cached = true, accountMatches = false))
    }

    @Test fun theLibrarySeamReportsTheStoredConnection() {
        val connected = FakeLibrary(connected = true, url = "http://192.168.0.5:8096")
        assertTrue(connected.jellyfinConnected())
        assertTrue(connected.serverUrl().isNotBlank())

        val disconnected = FakeLibrary(connected = false, url = "")
        assertFalse(disconnected.jellyfinConnected())
        assertTrue(disconnected.serverUrl().isEmpty())
    }
}
