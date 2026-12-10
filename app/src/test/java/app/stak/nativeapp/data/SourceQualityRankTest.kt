package app.stak.nativeapp.data

import app.stak.nativeapp.data.catalog.bestQualityOrder
import org.junit.Assert.assertEquals
import org.junit.Test

/** The TRaSH layer on top of the resolution-first order. */
class SourceQualityRankTest {
    private val tenGb = 10L * 1024 * 1024 * 1024

    @Test fun trustedWebGroupBeatsAnUnknownGroupAtTheSameFormat() {
        val trusted = SourceRelease("Movie 2023 2160p WEB-DL DDP5.1 HDR-NTb", resolution = "2160p", webdl = true, hdr = true, sizeBytes = tenGb)
        val unknown = trusted.copy(name = "Movie 2023 2160p WEB-DL DDP5.1 HDR-NOGRP")
        assertEquals(trusted, bestQualityOrder(listOf(unknown, trusted), emptySet(), false).first())
    }

    @Test fun lowQualityGroupDropsBelowAnUnknownGroup() {
        val lq = SourceRelease("Movie 2023 2160p WEB-DL-GalaxyRG", resolution = "2160p", webdl = true, sizeBytes = tenGb)
        val unknown = lq.copy(name = "Movie 2023 2160p WEB-DL-SOMEGRP")
        assertEquals(unknown, bestQualityOrder(listOf(lq, unknown), emptySet(), false).first())
    }

    @Test fun aFakeUhdUpscaleNeverBeatsARealHdRemux() {
        val fake = SourceRelease("Movie 2023 2160p BDRip x265", resolution = "2160p", sizeBytes = 6L * 1024 * 1024 * 1024)
        val real = SourceRelease("Movie 2023 1080p BluRay REMUX", resolution = "1080p", remux = true, sizeBytes = 25L * 1024 * 1024 * 1024)
        assertEquals(real, bestQualityOrder(listOf(fake, real), emptySet(), false).first())
    }

    @Test fun aMicroEncodeLosesWithinItsResolution() {
        val micro = SourceRelease("Movie 2023 2160p WEB-DL", resolution = "2160p", webdl = true, sizeBytes = 4L * 1024 * 1024 * 1024)
        val solid = micro.copy(sizeBytes = 15L * 1024 * 1024 * 1024)
        assertEquals(solid, bestQualityOrder(listOf(micro, solid), emptySet(), false).first())
    }

    @Test fun providerCountBreaksAPerfectTie() {
        val single = SourceRelease("Movie 2023 2160p WEB-DL DDP5.1", resolution = "2160p", webdl = true, sizeBytes = tenGb, providers = setOf("Knaben"))
        val shared = single.copy(providers = setOf("Knaben", "TorrentDownloads", "TorrentLeech"))
        assertEquals(shared, bestQualityOrder(listOf(single, shared), emptySet(), false).first())
    }

    @Test fun anLqGroupDropsOneSourceStep() {
        val lq = SourceRelease("Movie 2023 2160p WEB-DL-GalaxyRG", resolution = "2160p", webdl = true, sizeBytes = tenGb)
        val clean = SourceRelease("Movie 2023 2160p WEB-DL-SOMEGRP", resolution = "2160p", webdl = true, sizeBytes = tenGb)
        assertEquals(clean, bestQualityOrder(listOf(lq, clean), emptySet(), false).first())
    }

    @Test fun hdr10PlusOutranksPlainHdr() {
        val hdr10Plus = SourceRelease("Movie 2023 2160p WEB-DL HDR10+", resolution = "2160p", webdl = true, hdr = true, sizeBytes = tenGb)
        val hdr10 = hdr10Plus.copy(name = "Movie 2023 2160p WEB-DL HDR10")
        assertEquals(hdr10Plus, bestQualityOrder(listOf(hdr10, hdr10Plus), emptySet(), false).first())
    }

    @Test fun resolutionStillOutranksTheGroupBonus() {
        val goodHd = SourceRelease("Movie 2023 1080p BluRay REMUX-FraMeSToR", resolution = "1080p", remux = true, sizeBytes = 30L * 1024 * 1024 * 1024)
        val uhdWeb = SourceRelease("Movie 2023 2160p WEB-DL-GalaxyRG", resolution = "2160p", webdl = true, sizeBytes = tenGb)
        assertEquals(uhdWeb, bestQualityOrder(listOf(goodHd, uhdWeb), emptySet(), false).first())
    }
}
