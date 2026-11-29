package app.stak.nativeapp.data.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HalftoneFieldTest {
    @Test fun lumaWeightsGreenHighest() {
        assertEquals(1f, halftoneLuma(0xFFFFFF), 0.001f)
        assertEquals(0f, halftoneLuma(0x000000), 0.001f)
        assertTrue(halftoneLuma(0x00FF00) > halftoneLuma(0xFF0000))
        assertTrue(halftoneLuma(0xFF0000) > halftoneLuma(0x0000FF))
    }

    @Test fun coverageClipsBlackAndWhitePoints() {
        assertEquals(0f, halftoneCoverage(0f), 0.0001f)
        assertEquals(0f, halftoneCoverage(Halftone.BLACK_POINT), 0.0001f)
        assertEquals(1f, halftoneCoverage(Halftone.WHITE_POINT), 0.0001f)
        assertEquals(1f, halftoneCoverage(1f), 0.0001f)
    }

    @Test fun coverageLiftsMidtonesAndStaysMonotonic() {
        val low = halftoneCoverage(0.30f)
        val mid = halftoneCoverage(0.55f)
        val high = halftoneCoverage(0.80f)
        assertTrue(low < mid && mid < high)
        // Gamma 1.15 lifts the middle above the linear position between the points.
        val linear = (0.55f - Halftone.BLACK_POINT) / (Halftone.WHITE_POINT - Halftone.BLACK_POINT)
        assertTrue(mid > linear)
    }

    @Test fun dotDiameterStaysInThePrintRange() {
        assertEquals(Halftone.MIN_DIAMETER_DP, halftoneDiameterDp(0f), 0.001f)
        assertEquals(Halftone.MAX_DIAMETER_DP, halftoneDiameterDp(1f), 0.001f)
        assertTrue(halftoneDiameterDp(0.5f) > Halftone.MIN_DIAMETER_DP)
        assertTrue(halftoneDiameterDp(1.4f) <= Halftone.MAX_DIAMETER_DP)
    }

    @Test fun dotColourIsNearlyMonochrome() {
        val red = halftoneColor(0xFF0000, 0.8f)
        val blue = halftoneColor(0x0000FF, 0.8f)
        for (rgb in listOf(red, blue)) {
            val r = (rgb shr 16) and 0xFF
            val g = (rgb shr 8) and 0xFF
            val b = rgb and 0xFF
            val spread = maxOf(r, g, b) - minOf(r, g, b)
            assertTrue("channel spread $spread should stay whisper-quiet", spread <= 45)
        }
    }

    @Test fun blackDotsSinkIntoThePage() {
        val dark = halftoneColor(0x000000, 0f)
        val r = (dark shr 16) and 0xFF
        val g = (dark shr 8) and 0xFF
        val b = dark and 0xFF
        assertTrue(r <= Halftone.BACKGROUND_R + 2)
        assertTrue(g <= Halftone.BACKGROUND_G + 2)
        assertTrue(b <= Halftone.BACKGROUND_B + 2)
    }

    @Test fun theSafeZoneDimsTheDotsAndFeathersBackOut() {
        val centre = safeZoneAttenuation(200f, 800f, 200f, 800f, 140f, 120f, 90f)
        assertEquals(Halftone.SAFE_ZONE_DIM, centre, 0.001f)
        val outside = safeZoneAttenuation(200f, 200f, 200f, 800f, 140f, 120f, 90f)
        assertEquals(1f, outside, 0.001f)
        val edge = safeZoneAttenuation(200f, 980f, 200f, 800f, 140f, 120f, 90f)
        assertTrue("edge should feather between dim and full, was $edge", edge > Halftone.SAFE_ZONE_DIM && edge < 1f)
    }

    @Test fun attenuationNeverEscapesItsRange() {
        for (x in listOf(-500f, 0f, 200f, 900f)) {
            for (y in listOf(-500f, 0f, 800f, 2000f)) {
                val value = safeZoneAttenuation(x, y, 200f, 800f, 140f, 120f, 90f)
                assertTrue(value in Halftone.SAFE_ZONE_DIM..1f)
            }
        }
    }
}
