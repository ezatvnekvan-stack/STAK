package app.stak.nativeapp.ui.screens

import app.stak.nativeapp.data.SeasonCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SeasonSelectorTest {
    @Test fun chipLabelsShortenSeasonsAndSpecials() {
        assertEquals("S1", seasonChipLabel(1))
        assertEquals("S10", seasonChipLabel(10))
        assertEquals("SP", seasonChipLabel(0))
    }

    @Test fun selectorSortsDedupesAndPutsSpecialsLast() {
        val ordered = seasonSelectorCards(
            listOf(
                SeasonCard(number = 2, name = "Season 2"),
                SeasonCard(number = 0, name = "Specials"),
                SeasonCard(number = 1, name = "Season 1"),
                SeasonCard(number = 2, name = "Duplicate"),
                SeasonCard(number = 3, name = "Season 3")
            )
        )
        assertEquals(listOf(1, 2, 3, 0), ordered.map { it.number })
        assertEquals("Season 2", ordered.first { it.number == 2 }.name)
    }

    @Test fun selectorHandlesEmptyInput() {
        assertTrue(seasonSelectorCards(emptyList()).isEmpty())
    }

    @Test fun headerLineNamesTheSeasonAndEpisodeCount() {
        assertEquals("SEASON 1 · 10 EPISODES", seasonHeaderLine(SeasonCard(1, "Season 1", episodeCount = 10)))
        assertEquals("SPECIALS · 1 EPISODE", seasonHeaderLine(SeasonCard(0, "Specials", episodeCount = 1)))
        assertEquals("SEASON 2 · BOOK TWO · 9 EPISODES", seasonHeaderLine(SeasonCard(2, "Book Two", episodeCount = 9)))
        assertEquals("SEASON 3", seasonHeaderLine(SeasonCard(3, "Season 3")))
        assertEquals("", seasonHeaderLine(null))
    }
}
