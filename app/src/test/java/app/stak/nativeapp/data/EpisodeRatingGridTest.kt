package app.stak.nativeapp.data

import org.junit.Assert.*
import org.junit.Test
import app.stak.nativeapp.data.catalog.EpisodeGrid
import app.stak.nativeapp.data.catalog.EpisodeRatingBands
import app.stak.nativeapp.data.catalog.ImdbRatingsSnapshot
import app.stak.nativeapp.data.net.number

class EpisodeRatingGridTest {

    private fun episode(season: Int, number: Int) = Episode(season = season, episode = number, name = "S${season}E$number")

    @Test fun bandsFollowTheReferenceColours() {
        assertEquals("Absolute Cinema", EpisodeRatingBands.label(9.5))
        assertEquals("Absolute Cinema", EpisodeRatingBands.label(10.0))
        assertEquals("Awesome", EpisodeRatingBands.label(9.4))
        assertEquals("Awesome", EpisodeRatingBands.label(9.0))
        assertEquals("Great", EpisodeRatingBands.label(8.9))
        assertEquals("Great", EpisodeRatingBands.label(8.0))
        assertEquals("Good", EpisodeRatingBands.label(7.9))
        assertEquals("Good", EpisodeRatingBands.label(7.0))
        assertEquals("Regular", EpisodeRatingBands.label(6.9))
        assertEquals("Regular", EpisodeRatingBands.label(6.0))
        assertEquals("Bad", EpisodeRatingBands.label(5.9))
        assertEquals("Bad", EpisodeRatingBands.label(5.0))
        assertEquals("Garbage", EpisodeRatingBands.label(4.9))
        assertEquals("Garbage", EpisodeRatingBands.label(1.0))
        assertNull(EpisodeRatingBands.label(null))
        assertNull(EpisodeRatingBands.label(0.0))
        assertNull(EpisodeRatingBands.label(Double.NaN))
    }

    @Test fun scoresAreRoundedBeforeTheBandIsChosen() {
        assertEquals(9.0, EpisodeRatingBands.round(8.95), 0.0)
        assertEquals("Awesome", EpisodeRatingBands.label(8.95))
        assertEquals("Great", EpisodeRatingBands.label(7.95))
        assertEquals("Good", EpisodeRatingBands.label(7.94))
        assertEquals("Absolute Cinema", EpisodeRatingBands.label(9.45))
    }

    @Test fun theGridIsSeasonColumnsAndEpisodeRows() {
        val episodes = (1..3).map { episode(1, it) } + (1..2).map { episode(2, it) }
        val ratings = mapOf("1:1" to 8.4, "1:2" to 8.6, "2:1" to 9.6)
        val grid = EpisodeGrid.build(episodes) { season, number -> ratings["$season:$number"] }
        assertEquals(listOf(1, 2), grid.seasons)
        assertEquals(3, grid.maxEpisodes)
        assertTrue(grid.exists(1, 3))
        assertFalse(grid.exists(2, 3))
        assertEquals(8.4, grid.cell(1, 1)!!, 0.0)
        assertEquals(null, grid.cell(1, 3))
        assertEquals(9.6, grid.cell(2, 1)!!, 0.0)
        assertTrue(grid.hasRatings())
    }

    @Test fun averagesUseOnlyTheKnownScoresAndOneDecimal() {
        val episodes = (1..4).map { episode(1, it) }
        val ratings = mapOf("1:1" to 8.0, "1:2" to 8.5, "1:4" to 9.0)
        val grid = EpisodeGrid.build(episodes) { season, number -> ratings["$season:$number"] }
        assertEquals(8.5, grid.averages.getValue(1)!!, 0.0)
        assertEquals(null, grid.averages[2])
    }

    @Test fun specialsStayOutAndUnevenSeasonsKeepTheirRows() {
        val episodes = listOf(episode(0, 1), episode(1, 1), episode(1, 2), episode(3, 7))
        val grid = EpisodeGrid.build(episodes) { _, _ -> 8.0 }
        assertEquals(listOf(1, 3), grid.seasons)
        assertEquals(7, grid.maxEpisodes)
        assertEquals(null, grid.cell(3, 1))
        assertTrue(grid.exists(3, 7))
    }

    @Test fun anEmptySeriesBuildsAnEmptyGrid() {
        val grid = EpisodeGrid.build(emptyList()) { _, _ -> null }
        assertTrue(grid.seasons.isEmpty())
        assertEquals(0, grid.maxEpisodes)
        assertFalse(grid.hasRatings())
    }

    @Test fun theEpisodeKeyPadsSeasonAndEpisode() {
        assertEquals("tt123:S01E02", ImdbRatingsSnapshot.episodeKey("tt123", 1, 2))
        assertEquals("tt123:S10E100", ImdbRatingsSnapshot.episodeKey("tt123", 10, 100))
    }
}
