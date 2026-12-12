package app.stak.nativeapp.data

import org.junit.Assert.assertEquals
import org.junit.Test
import app.stak.nativeapp.ui.screens.seasonLabel
import app.stak.nativeapp.ui.screens.seasonMeta

class SeasonMetaTest {
    @Test fun countAndRuntimeShareOneShortLine() {
        val card = SeasonCard(number = 2, name = "Season 2", episodeCount = 10)
        assertEquals("10 eps · 8h 20m", seasonMeta(card, 50))
    }

    @Test fun aSingleEpisodeUsesTheSingular() {
        val card = SeasonCard(number = 0, name = "Specials", episodeCount = 1)
        assertEquals("1 ep · 1h 5m", seasonMeta(card, 65))
    }

    @Test fun shortSeasonsPrintMinutesOnly() {
        val card = SeasonCard(number = 3, name = "Season 3", episodeCount = 2)
        assertEquals("2 eps · 40m", seasonMeta(card, 20))
    }

    @Test fun missingValuesAreSimplyAbsent() {
        // No episode count means no line at all, not "0 episodes".
        assertEquals("", seasonMeta(SeasonCard(number = 1, name = "Season 1"), 50))
        // No average runtime means no total: never invent hours.
        assertEquals("10 eps", seasonMeta(SeasonCard(number = 2, name = "Season 2", episodeCount = 10), null))
        assertEquals("10 eps", seasonMeta(SeasonCard(number = 2, name = "Season 2", episodeCount = 10), 0))
    }

    @Test fun thePosterLabelNamesTheSeason() {
        assertEquals("SEASON 2", seasonLabel(2))
        assertEquals("SEASON 10", seasonLabel(10))
        assertEquals("SPECIALS", seasonLabel(0))
    }

    @Test fun theLineStaysShortEnoughForATile() {
        // A 96 dp tile holds about 16 monospaced characters; the longest honest line must fit.
        val longest = SeasonCard(number = 12, name = "Season 12", episodeCount = 24)
        assertEquals("24 eps · 20h", seasonMeta(longest, 50).takeIf { it.length <= 16 } ?: "too long")
    }
}
