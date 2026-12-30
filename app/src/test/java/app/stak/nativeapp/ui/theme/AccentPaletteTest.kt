package app.stak.nativeapp.ui.theme

import app.stak.nativeapp.data.settings.SettingsStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AccentPaletteTest {
    @Test fun defaultIsTheBrandRedAndPresentInThePicker() {
        assertEquals(0xFFD71921L, SettingsStore.DEFAULT_ACCENT)
        val red = StakAccentChoices.firstOrNull { it.label == "Red" }
        assertTrue(red != null && red.argb == SettingsStore.DEFAULT_ACCENT)
    }

    @Test fun choicesAreUniqueReadableAndPlentiful() {
        assertTrue(StakAccentChoices.size >= 8)
        assertEquals(StakAccentChoices.size, StakAccentChoices.map { it.argb }.distinct().size)
        assertEquals(StakAccentChoices.size, StakAccentChoices.map { it.label }.distinct().size)
        StakAccentChoices.forEach { choice ->
            assertTrue("${choice.label} must be opaque", (choice.argb ushr 24) == 0xFFL)
        }
    }
}
