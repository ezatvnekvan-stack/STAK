package app.stak.nativeapp.data

import org.junit.Assert.assertEquals
import org.junit.Test
import app.stak.nativeapp.ui.screens.seasonMeta

class SeasonMetaTest {
    @Test fun countRuntimeAndScoreShareOneLine() {
        val card = SeasonCard(number = 2, name = "Season 2", episodeCount = 10, rating = 8.7)
        assertEquals("10 episodes · 8h 20m · 8.7", seasonMeta(card, 50))
    }

    @Test fun aSingleEpisodeUsesTheSingular() {
        val card = SeasonCard(number = 0, name = "Specials", episodeCount = 1)
        assertEquals("1 episode · 1h 5m", seasonMeta(card, 65))
    }

    @Test fun shortSeasonsPrintMinutesOnly() {
        val card = SeasonCard(number = 3, name = "Season 3", episodeCount = 2)
        assertEquals("2 episodes · 40m", seasonMeta(card, 20))
    }

    @Test fun missingValuesAreSimplyAbsent() {
        assertEquals("", seasonMeta(SeasonCard(number = 1, name = "Season 1"), 50))
        assertEquals("8.1", seasonMeta(SeasonCard(number = 1, name = "Season 1", rating = 8.1), 50))
        // No average runtime means no total: never invent hours.
        assertEquals("10 episodes", seasonMeta(SeasonCard(number = 2, name = "Season 2", episodeCount = 10), null))
    }
}
