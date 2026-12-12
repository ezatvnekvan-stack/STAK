package app.stak.nativeapp.data

import org.junit.Assert.assertEquals
import org.junit.Test
import app.stak.nativeapp.data.artwork.ArtworkKind
import app.stak.nativeapp.data.artwork.artworkKey
import app.stak.nativeapp.ui.screens.seasonLabel
import app.stak.nativeapp.ui.screens.seasonMeta

class SeasonMetaTest {
    @Test fun theRailShowsOnlyTheEpisodeCount() {
        assertEquals("9 eps", seasonMeta(SeasonCard(number = 1, name = "Season 1", episodeCount = 9)))
        assertEquals("10 eps", seasonMeta(SeasonCard(number = 2, name = "Season 2", episodeCount = 10)))
        // No score and no runtime: a season average read as an unexplained number on a poster rail.
        assertEquals("1 ep", seasonMeta(SeasonCard(number = 0, name = "Specials", episodeCount = 1)))
    }

    @Test fun aMissingCountLeavesTheLineEmpty() {
        assertEquals("", seasonMeta(SeasonCard(number = 1, name = "Season 1")))
        assertEquals("", seasonMeta(SeasonCard(number = 1, name = "Season 1", episodeCount = 0)))
    }

    @Test fun thePosterLabelNamesTheSeason() {
        assertEquals("SEASON 2", seasonLabel(2))
        assertEquals("SEASON 10", seasonLabel(10))
        assertEquals("SPECIALS", seasonLabel(0))
    }

    @Test fun artworkKeysStayStableForBackups() {
        assertEquals("poster|tt123", artworkKey(ArtworkKind.Poster, "tt123"))
        assertEquals("backdrop|tt123", artworkKey(ArtworkKind.Backdrop, "tt123"))
        assertEquals("logo|tt123", artworkKey(ArtworkKind.Logo, "tt123"))
        assertEquals("season|tt123|2", artworkKey(ArtworkKind.SeasonPoster, "tt123", season = 2))
        assertEquals("still|tt123|2|5", artworkKey(ArtworkKind.Still, "tt123", season = 2, episode = 5))
    }
}
