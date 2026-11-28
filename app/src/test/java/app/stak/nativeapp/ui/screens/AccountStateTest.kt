package app.stak.nativeapp.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountStateTest {
    @Test fun theTorboxCardSaysWhetherAKeyIsSaved() {
        assertEquals("No key", torboxCardSummary(""))
        assertEquals("No key", torboxCardSummary("   "))
        assertEquals("Key saved", torboxCardSummary("secret-key"))
    }

    @Test fun aSavedTorboxKeyIsNotAClaimOfVerification() {
        val saved = torboxConnectionRow("secret-key")
        assertEquals("Key saved", saved.detail)
        assertTrue(saved.ok)
        val missing = torboxConnectionRow("")
        assertEquals("Not verified", missing.detail)
        assertFalse(missing.ok)
    }

    @Test fun jellyfinReportsConfiguredOnlyWithAServer() {
        val configured = jellyfinConnectionRow("http://192.168.0.5:8096")
        assertEquals("Configured", configured.detail)
        assertTrue(configured.ok)
        val missing = jellyfinConnectionRow("")
        assertEquals("Not configured", missing.detail)
        assertFalse(missing.ok)
    }

    @Test fun theTopBarTitleComesFromTheDestinationId() {
        assertEquals("Settings", accountNavLabel("account"))
        assertEquals("TorBox", accountNavLabel("torbox"))
        assertEquals("Jellyfin", accountNavLabel("jellyfin"))
        assertEquals("Metadata & ratings", accountNavLabel("metadata & ratings"))
    }
}
