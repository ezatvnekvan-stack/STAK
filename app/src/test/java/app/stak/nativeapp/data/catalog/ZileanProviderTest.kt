package app.stak.nativeapp.data.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ZileanProviderTest {
    private fun row(
        raw: String,
        parsed: String = "Show",
        seasons: String = "[2]",
        episodes: String = "[]",
        quality: String = "WEB-DL",
        hdr: String = "[\"DV\",\"HDR10+\"]",
        extra: String = ""
    ) = """
        [{"raw_title":"$raw","parsed_title":"$parsed","year":2026,"resolution":"2160p",
          "quality":"$quality","hdr":$hdr,"group":"playWEB","seasons":$seasons,"episodes":$episodes,
          "complete":false,"size":10240,"info_hash":"${"a".repeat(40)}","imdb_id":"tt33043892",
          "upscaled":false,"trash":false$extra}]
    """.trimIndent()

    @Test fun aSeasonPackNeverBecomesAnEpisode() {
        val release = parseZileanRows(row("Show S02 COMPLETE 2160p", episodes = "[1,2,3,4,5,6,7,8]")).single()
        assertEquals(2, release.season)
        assertNull(release.episode)
    }

    @Test fun aSingleEpisodeRowKeepsItsNumber() {
        val release = parseZileanRows(row("Show S02E02 2160p", episodes = "[2]")).single()
        assertEquals(2, release.episode)
    }

    @Test fun aJunkPrefixStillMatchesThroughTheParsedTitle() {
        val release = parseZileanRows(
            row("www UIndex org - Dexter Resurrection S02E02 Fallen 2160p", parsed = "Dexter Resurrection", episodes = "[2]")
        ).single()
        val query = ProviderQuery(title = "Dexter Resurrection", imdb = "tt33043892", season = 2, episode = 2)
        assertTrue(providerMatches(query, release))
    }

    @Test fun theQueryScopeRejectsAnotherEpisode() {
        val release = parseZileanRows(row("Show S02E03 2160p", parsed = "Show", episodes = "[3]")).single()
        val query = ProviderQuery(title = "Show", season = 2, episode = 2)
        assertEquals(false, providerMatches(query, release))
    }

    @Test fun structuredFlagsSurviveTheConversion() {
        val release = parseZileanRows(row("Show S02E02 2160p ATV WEB-DL DV HDR10+ Atmos", episodes = "[2]", quality = "WEB-DL")).single()
        val source = release.toSourceRelease()
        assertEquals("Zilean", source.addonName)
        assertTrue(source.hdr)
        assertTrue(source.dolbyVision)
        assertTrue(source.webdl)
        assertTrue(source.providers.contains("Zilean"))
        assertEquals("magnet:?xt=urn:btih:${"a".repeat(40)}", source.magnetUrl)
    }

    @Test fun aRemuxQualityBecomesARemuxRelease() {
        val release = parseZileanRows(row("Show S02E02 2160p REMUX", episodes = "[2]", quality = "BluRay REMUX")).single()
        assertTrue(release.toSourceRelease().remux)
    }
}
