package app.stak.nativeapp.data

import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import app.stak.nativeapp.data.catalog.ImdbLocalIndex
import app.stak.nativeapp.data.catalog.ImdbRatingsCache
import app.stak.nativeapp.data.catalog.ImdbRatingsSnapshot
import app.stak.nativeapp.data.catalog.ImdbScore

class ImdbLocalIndexTest {
    @get:Rule val temp = TemporaryFolder()
    private lateinit var directory: java.io.File

    @Before fun setUp() {
        directory = temp.newFolder("imdb")
        ImdbRatingsCache.directory = directory
        ImdbRatingsCache.clear()
        directory.resolve(ImdbRatingsCache.RATINGS_FILE).writeText(
            "tconst\taverageRating\tnumVotes\n" +
                "tt0903747\t9.5\t2100000\n" +
                "tt0959621\t9.0\t45000\n" +
                "tt0903748\t8.6\t30000\n" +
                "tt9999999\t7.1\t10\n"
        )
        directory.resolve(ImdbRatingsCache.EPISODES_FILE).writeText(
            "tconst\tparentTconst\tseasonNumber\tepisodeNumber\n" +
                "tt0959621\ttt0903747\t1\t2\n" +
                "tt0903748\ttt0903747\t1\t3\n" +
                "tt1111111\ttt7654321\t2\t1\n"
        )
    }

    @After fun tearDown() {
        ImdbRatingsCache.clear()
    }

    private fun freshSnapshot() {
        ImdbRatingsCache.save(ImdbRatingsSnapshot(System.currentTimeMillis()))
    }

    @Test fun aTitleIsReadLocallyAndRemembered() {
        freshSnapshot()
        val score = ImdbLocalIndex.titleScore("tt0903747")
        assertNotNull(score)
        assertEquals(9.5, score!!.rating, 0.0)
        // The extraction is merged into the snapshot, so the second read is memory-only.
        assertEquals(9.5, ImdbRatingsCache.title("tt0903747")!!.rating, 0.0)
    }

    @Test fun anUnknownTitleReturnsNull() {
        freshSnapshot()
        assertNull(ImdbLocalIndex.titleScore("tt0000001"))
        assertNull(ImdbLocalIndex.titleScore("nope"))
        assertNull(ImdbLocalIndex.titleScore(null))
    }

    @Test fun episodeScoresOfOneSeriesAreExtractedKeyedBySeasonEpisode() {
        freshSnapshot()
        val episodes = ImdbLocalIndex.seriesEpisodes("tt0903747")
        assertNotNull(episodes)
        assertEquals(setOf("tt0903747:S01E02", "tt0903747:S01E03"), episodes!!.keys)
        assertEquals(9.0, episodes.getValue("tt0903747:S01E02").rating, 0.0)
        assertEquals(45000, episodes.getValue("tt0903747:S01E02").votes)
        // Only this series is kept, and it is now known without touching the file again.
        assertTrue(ImdbLocalIndex.seriesKnown("tt0903747"))
        assertFalse(ImdbLocalIndex.seriesKnown("tt7654321"))
    }

    @Test fun withoutFilesNothingIsRead() {
        ImdbRatingsCache.save(ImdbRatingsSnapshot(System.currentTimeMillis()))
        directory.resolve(ImdbRatingsCache.RATINGS_FILE).delete()
        directory.resolve(ImdbRatingsCache.EPISODES_FILE).delete()
        assertFalse(ImdbRatingsCache.hasFiles())
        assertNull(ImdbLocalIndex.titleScore("tt0903747"))
        assertNull(ImdbLocalIndex.seriesEpisodes("tt0903747"))
    }

    @Test fun anExpiredSnapshotDropsTheFilesToo() {
        val now = System.currentTimeMillis()
        ImdbRatingsCache.save(ImdbRatingsSnapshot(now, mapOf("tt0903747" to ImdbScore(9.5, 10))))
        assertTrue(ImdbRatingsCache.hasFiles(now))
        assertNull(ImdbRatingsCache.snapshot(now + 49L * 3600 * 1000))
        assertFalse(directory.resolve(ImdbRatingsCache.RATINGS_FILE).exists())
        assertFalse(directory.resolve(ImdbRatingsCache.EPISODES_FILE).exists())
    }

    @Test fun aPartialSnapshotIsRefreshedWhenTheDatasetFilesAreNewer() {
        val now = System.currentTimeMillis()
        ImdbRatingsCache.save(ImdbRatingsSnapshot(
            now,
            episodes = mapOf("tt0903747:S01E02" to ImdbScore(7.0, 5))
        ))
        // A new download replaced the files after the snapshot was written.
        directory.resolve(ImdbRatingsCache.RATINGS_FILE).setLastModified(now + 5_000)
        directory.resolve(ImdbRatingsCache.EPISODES_FILE).setLastModified(now + 5_000)
        assertFalse(ImdbLocalIndex.seriesKnown("tt0903747"))
        val episodes = ImdbLocalIndex.seriesEpisodes("tt0903747")
        assertNotNull(episodes)
        assertEquals(setOf("tt0903747:S01E02", "tt0903747:S01E03"), episodes!!.keys)
        assertEquals(9.0, episodes.getValue("tt0903747:S01E02").rating, 0.0)
        assertEquals(9.0, ImdbRatingsCache.episode("tt0903747", 1, 2)!!.rating, 0.0)
        assertTrue(ImdbLocalIndex.seriesKnown("tt0903747"))
    }

    @Test fun aSeriesMissingFromTheRatingsFileIsCheckedOnlyOnce() {
        freshSnapshot()
        // tt7654321 has an episode row but no rating row in the current files.
        assertTrue(ImdbLocalIndex.seriesEpisodes("tt7654321").isNullOrEmpty())
        assertTrue(ImdbLocalIndex.seriesKnown("tt7654321"))
        val revision = ImdbRatingsCache.revision.value
        assertTrue(ImdbLocalIndex.seriesEpisodes("tt7654321").isNullOrEmpty())
        assertEquals(revision, ImdbRatingsCache.revision.value)
    }
}
