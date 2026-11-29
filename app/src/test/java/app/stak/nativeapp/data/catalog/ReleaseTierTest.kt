package app.stak.nativeapp.data.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseTierTest {
    @Test fun aUhdRemuxIsTierOne() {
        val name = "Dune.2021.2160p.BluRay.REMUX.HEVC.DTS-HD.MA.TrueHD.7.1.Atmos-FGT"
        assertEquals(1, releaseTier(name))
        val facts = releaseFacts(name)
        assertEquals(2160, facts.resolution)
        assertTrue(facts.remux)
        assertTrue(facts.atmos)
        assertEquals("fgt", facts.group)
        assertTrue(facts.group in TRUSTED_GROUPS)
    }

    @Test fun aUhdWebDlIsTierTwo() {
        assertEquals(2, releaseTier("Dune.2021.2160p.HMAX.WEB-DL.DDP5.1.Atmos.HDR.HEVC-EVO"))
        assertEquals(2, releaseTier("Dune Part Two (2024) [2160p] [BluRay] [YTS.MX]"))
    }

    @Test fun fullHdRemuxAndWebDlShareTierThree() {
        assertEquals(3, releaseTier("Dune.2021.1080p.BluRay.REMUX.AVC.DTS-HD.MA.TrueHD.7.1.Atmos-FGT"))
        assertEquals(3, releaseTier("Dune.2021.1080p.HMAX.WEB-DL.DDP5.1.Atmos.x264-CMRG"))
    }

    @Test fun ripsAndLowResAreTierFour() {
        assertEquals(4, releaseTier("Dune (2021) [1080p] [WEBRip]"))
        assertEquals(4, releaseTier("Dune (2021) [720p] [BluRay]"))
        assertEquals(4, releaseTier("Some.Show.2020.HDTV.XviD"))
    }

    @Test fun camsAndThreeDimensionalReleasesAreRejected() {
        assertEquals(0, releaseTier("Dune.2021.2160p.HDCAM-C1NEM4"))
        assertEquals(0, releaseTier("Dune.2021.1080p.HDTS.x264"))
        assertEquals(0, releaseTier("Dune (2021) 3D HSBS 1080p BluRay"))
        assertTrue(releaseFacts("Dune.2021.2160p.HDCAM-C1NEM4").rejected)
    }

    @Test fun dolbyVisionIsNotConfusedWithOtherWords() {
        assertTrue(releaseFacts("Dune.2021.2160p.WEB-DL.DV.HDR.H265").dolbyVision)
        assertFalse(releaseFacts("Dune.2021.2160p.WEB-DL.x265").dolbyVision)
        assertTrue(releaseFacts("Dune.2021.2160p.WEB-DL.HDR10+").hdr)
    }

    @Test fun titlesNormaliseAwayPunctuationAndDiacritics() {
        assertEquals("dune part two", normalizeTitle("Dune: Part Two"))
        assertEquals("dune part two 2024", normalizeTitle("Dune.Part.Two.2024"))
        assertEquals("csendes hely", normalizeTitle("Csendes hely"))
    }

    @Test fun episodesParseFromTheUsualShapes() {
        assertEquals(2 to 5, releaseEpisode("Show.S02E05.1080p.WEB-DL"))
        assertEquals(1 to 3, releaseEpisode("Show 1x03 HDTV"))
        assertEquals(4, releaseSeasonOnly("The.Boys.S04.2160p.WEB-DL"))
        assertNull(releaseEpisode("Dune.2021.2160p"))
    }

    @Test fun aMovieQueryNeedsTheTitlePrefixAndTheYear() {
        val query = ProviderQuery("Dune", "2021", "tt1160419")
        assertTrue(providerMatches(query, release("Dune.2021.2160p.BluRay.REMUX-FGT")))
        assertFalse(providerMatches(query, release("Planet.Dune.2021.1080p.BluRay")))
        assertFalse(providerMatches(query, release("Dune.1984.1080p.BluRay")))
        assertFalse(providerMatches(query, release("Dune.2021.2160p.HDCAM-C1NEM4")))
    }

    @Test fun anEpisodeQueryNeedsThatEpisode() {
        val query = ProviderQuery("The Boys", "2019", "tt1190634", 4, 1)
        assertTrue(providerMatches(query, release("The.Boys.S04E01.2160p.WEB-DL")))
        assertFalse(providerMatches(query, release("The.Boys.S04E02.2160p.WEB-DL")))
        assertFalse(providerMatches(query, release("The.Boys.S03E01.2160p.WEB-DL")))
        assertFalse(providerMatches(query, release("The.Boys.S04.2160p.WEB-DL")))
    }

    @Test fun aPackQueryAcceptsPacks() {
        val query = ProviderQuery("The Boys", "2019", "tt1190634", 4, null)
        assertTrue(providerMatches(query, release("The.Boys.S04.2160p.WEB-DL")))
        assertFalse(providerMatches(query, release("The.Boys.S03.2160p.WEB-DL")))
    }

    @Test fun providerSeasonsAreTrustedWhenTheNameLacksThem() {
        val query = ProviderQuery("Severance", "2022", "tt11280740", 2, 1)
        val release = ProviderRelease("eztv", "Severance", "a".repeat(40), 1_000, 10, "tt11280740", 2, 1)
        // The name has no SxxExx, but the provider told us the scope and the title still has to match.
        assertTrue(providerMatches(query, release))
        assertFalse(providerMatches(query, release.copy(season = 2, episode = 2)))
    }

    private fun release(name: String) = ProviderRelease("apibay", name, "b".repeat(40), 1_000_000_000, 10)
}
