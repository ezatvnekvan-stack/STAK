package app.stak.nativeapp.data

import app.stak.nativeapp.data.acquisition.mergeReleaseVariants
import app.stak.nativeapp.data.acquisition.releaseAllowed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceFilterTest {
    private val tenGb = 10L * 1024 * 1024 * 1024

    @Test fun onlyRealHdAndUhdReleasesAreShown() {
        assertTrue(releaseAllowed(SourceRelease("Movie 2023 1080p WEB-DL", resolution = "1080p")))
        assertTrue(releaseAllowed(SourceRelease("Movie 2023 2160p BluRay", resolution = "2160p")))
        assertFalse(releaseAllowed(SourceRelease("Movie 2023 720p WEB-DL", resolution = "720p")))
        assertFalse(releaseAllowed(SourceRelease("Movie 2023 480p", resolution = "480p")))
        assertFalse(releaseAllowed(SourceRelease("Movie 2023 REMUX", resolution = "Unknown")))
    }

    @Test fun upscalesAreDroppedEntirely() {
        assertFalse(releaseAllowed(SourceRelease("Movie 2023 2160p BRRip x265", resolution = "2160p")))
        assertFalse(releaseAllowed(SourceRelease("Movie 2023 2160p AI Upscaled", resolution = "2160p")))
        assertFalse(releaseAllowed(SourceRelease("Movie 2023 2160p WEB-DL", resolution = "2160p", upscaled = true)))
        assertFalse(releaseAllowed(SourceRelease("Movie 2023 2160p WEB-DL", resolution = "2160p", trash = true)))
        // A BDRip is an encode from the UHD disc, not an upscale.
        assertTrue(releaseAllowed(SourceRelease("Movie 2023 2160p BDRip x265", resolution = "2160p")))
    }

    @Test fun theSameReleaseFromSeveralUploadsCollapsesToOneRow() {
        val first = SourceRelease("The.Odyssey.2026.2160p.UHD.Blu-ray.Remux.HDR.HEVC.DTS-HD.MA.5.1-CiNEPHiLES", resolution = "2160p", infoHash = "a".repeat(40), sizeBytes = tenGb, providers = setOf("Comet"))
        val second = first.copy(name = "The Odyssey 2026 2160p UHD Blu-ray Remux HDR HEVC DTS-HD MA 5 1-CiNEPHiLES", infoHash = "b".repeat(40), providers = setOf("TorrentLeech"))
        val merged = mergeReleaseVariants(listOf(first, second), emptySet())
        assertEquals(1, merged.size)
        assertEquals(2, merged.single().variants)
        assertEquals(setOf("Comet", "TorrentLeech"), merged.single().providers)
    }

    @Test fun theCachedUploadWinsTheVariantGroup() {
        val uncached = SourceRelease("Movie 2023 2160p WEB-DL-GROUP", resolution = "2160p", infoHash = "a".repeat(40), sizeBytes = tenGb)
        val cached = uncached.copy(infoHash = "b".repeat(40))
        val merged = mergeReleaseVariants(listOf(uncached, cached), setOf("b".repeat(40)))
        assertEquals("b".repeat(40), merged.single().infoHash)
        assertEquals(2, merged.single().variants)
    }

    @Test fun aProperUploadWinsTheVariantGroup() {
        val plain = SourceRelease("Movie 2023 2160p WEB-DL-GROUP", resolution = "2160p", infoHash = "a".repeat(40), sizeBytes = tenGb)
        val proper = plain.copy(name = "Movie 2023 2160p WEB-DL PROPER-GROUP", infoHash = "b".repeat(40))
        val merged = mergeReleaseVariants(listOf(plain, proper), emptySet())
        assertEquals("b".repeat(40), merged.single().infoHash)
    }

    @Test fun aDifferentSizeStaysASeparateRow() {
        val first = SourceRelease("Movie 2023 2160p REMUX-GROUP", resolution = "2160p", infoHash = "a".repeat(40), sizeBytes = tenGb)
        val other = first.copy(infoHash = "b".repeat(40), sizeBytes = tenGb * 2)
        assertEquals(2, mergeReleaseVariants(listOf(first, other), emptySet()).size)
    }
}
