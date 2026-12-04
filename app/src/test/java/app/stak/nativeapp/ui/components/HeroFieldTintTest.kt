package app.stak.nativeapp.ui.components

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The hero field is a glow over a near-black page, so a pale poster must not be allowed to lift it.
 * [heroFieldTint] holds every tint under a luminance ceiling while keeping its hue.
 */
class HeroFieldTintTest {
    private fun luminance(color: Color) = .2126f * color.red + .7152f * color.green + .0722f * color.blue

    @Test fun aBrightTintComesDownToTheCeiling() {
        val pale = Color(0xFFE0D0C0)
        val field = heroFieldTint(pale)

        assertTrue("pale poster stays under the ceiling", luminance(field) <= HeroFieldMaxLuminance + .001f)
        assertTrue("the field is not blacked out", luminance(field) > HeroFieldMaxLuminance * .98f)
    }

    @Test fun aDarkTintPassesThroughUntouched() {
        val dark = Color(0xFF2A1B12)

        assertEquals(dark, heroFieldTint(dark))
    }

    @Test fun theHueSurvivesTheDescent() {
        val warm = Color(0xFFE0C8A0)
        val field = heroFieldTint(warm)

        // One factor on every channel: red stays the strongest, blue the weakest, and the ratio
        // between them is the poster's own.
        assertTrue(field.red > field.green)
        assertTrue(field.green > field.blue)
        assertEquals(warm.red / warm.blue, field.red / field.blue, .001f)
    }

    @Test fun alphaIsKept() {
        val tint = Color(0.9f, 0.8f, 0.7f, 0.5f)

        assertEquals(tint.alpha, heroFieldTint(tint).alpha, .0001f)
    }
}
