package app.stak.nativeapp.data

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import app.stak.nativeapp.data.catalog.ImdbRatingsCache
import app.stak.nativeapp.data.catalog.ImdbRatingsFormat
import app.stak.nativeapp.data.catalog.ImdbRatingsSnapshot
import app.stak.nativeapp.data.catalog.ImdbRatingsSync
import app.stak.nativeapp.data.catalog.ImdbRatingsWanted
import app.stak.nativeapp.data.catalog.ImdbScore

class ImdbRatingsFormatTest {
    @get:Rule val temp = TemporaryFolder()

    private fun ratingLines(vararg lines: String) = sequenceOf("tconst\taverageRating\tnumVotes", *lines)
    private fun episodeLines(vararg lines: String) = sequenceOf("tconst\tparentTconst\tseasonNumber\tepnr", *lines)

    @Test fun aRatingLineNeedsAValidIdAndScore() {
        assertEquals("tt0111161" to ImdbScore(9.3, 3_100_000), ImdbRatingsFormat.parseRating("tt0111161\t9.3\t3100000"))
        assertEquals("tt0111161" to ImdbScore(8.7, 0), ImdbRatingsFormat.parseRating("tt0111161\t8.7\t\\N"))
        assertNull(ImdbRatingsFormat.parseRating("tconst\taverageRating\tnumVotes"))
        assertNull(ImdbRatingsFormat.parseRating("not-an-id\t8.0\t10"))
        assertNull(ImdbRatingsFormat.parseRating("tt0111161\t\\N\t10"))
        assertNull(ImdbRatingsFormat.parseRating("tt0111161\t11.0\t10"))
        assertNull(ImdbRatingsFormat.parseRating("tt0111161\t0\t10"))
        assertNull(ImdbRatingsFormat.parseRating("tt0111161"))
    }

    @Test fun anEpisodeLineNeedsASeriesAndNumbers() {
        val ref = ImdbRatingsFormat.parseEpisode("tt0959621\ttt0903747\t1\t2")
        assertEquals(ImdbRatingsFormat.EpisodeRef("tt0959621", "tt0903747", 1, 2), ref)
        assertNull(ImdbRatingsFormat.parseEpisode("tt0959621\ttt0903747\t\\N\t2"))
        assertNull(ImdbRatingsFormat.parseEpisode("tt0959621\ttt0903747\t1\t\\N"))
        assertNull(ImdbRatingsFormat.parseEpisode("tt0959621\tbad\t1\t2"))
        assertNull(ImdbRatingsFormat.parseEpisode("tt0959621\ttt0903747\t1"))
    }

    @Test fun onlyTheWantedSeriesKeepTheirEpisodes() {
        val kept = ImdbRatingsFormat.keepEpisodes(
            episodeLines(
                "tt001\ttt100\t1\t1",
                "tt002\ttt100\t1\t2",
                "tt003\ttt200\t2\t5",
                "tt004\tbad\t1\t1"
            ),
            setOf("tt100")
        )
        assertEquals(setOf("tt001", "tt002"), kept.keys)
        assertEquals(2, kept.getValue("tt002").episode)
        assertTrue(ImdbRatingsFormat.keepEpisodes(episodeLines("tt001\ttt100\t1\t1"), emptySet()).isEmpty())
    }

    @Test fun ratingsAreSplitIntoTitleAndEpisodeScores() {
        val episodes = mapOf(
            "tt001" to ImdbRatingsFormat.EpisodeRef("tt001", "tt100", 1, 1),
            "tt002" to ImdbRatingsFormat.EpisodeRef("tt002", "tt100", 1, 2)
        )
        val (titles, episodeScores) = ImdbRatingsFormat.collectRatings(
            ratingLines(
                "tt100\t8.9\t120000",
                "tt001\t9.1\t5000",
                "tt002\t8.4\t4200",
                "tt999\t7.2\t10"
            ),
            setOf("tt100"),
            episodes
        )
        assertEquals(setOf("tt100"), titles.keys)
        assertEquals(8.9, titles.getValue("tt100").rating, 0.0)
        assertEquals(setOf("tt100:S01E01", "tt100:S01E02"), episodeScores.keys)
        assertNull(episodeScores["tt999"])
    }

    @Test fun episodeScoresUseTheSeasonEpisodeKey() {
        val episodes = mapOf(
            "tt001" to ImdbRatingsFormat.EpisodeRef("tt001", "tt100", 1, 1),
            "tt002" to ImdbRatingsFormat.EpisodeRef("tt002", "tt100", 10, 12)
        )
        val (titles, scores) = ImdbRatingsFormat.collectRatings(
            ratingLines("tt100\t8.9\t120000", "tt001\t9.1\t5000", "tt002\t8.4\t4200"),
            setOf("tt100"),
            episodes
        )
        assertEquals(8.9, titles.getValue("tt100").rating, 0.0)
        assertEquals(9.1, scores.getValue("tt100:S01E01").rating, 0.0)
        assertEquals(8.4, scores.getValue("tt100:S10E12").rating, 0.0)
        assertEquals(5000, scores.getValue("tt100:S01E01").votes)
    }

    @Test fun anEmptyFilterKeepsNothing() {
        val (titles, episodes) = ImdbRatingsFormat.collectRatings(ratingLines("tt100\t8.9\t10"), emptySet(), emptyMap())
        assertTrue(titles.isEmpty())
        assertTrue(episodes.isEmpty())
    }

    @Test fun snapshotJsonRoundTrips() {
        val snapshot = ImdbRatingsSnapshot(
            updated = 1_795_450_000_000,
            titles = mapOf("tt0111161" to ImdbScore(9.3, 3_100_000)),
            episodes = mapOf("tt0903747:S01E02" to ImdbScore(8.4, 12_345)),
            episodeStamps = mapOf("tt0903747" to 1_795_450_000_000)
        )
        assertEquals(snapshot, ImdbRatingsFormat.decode(ImdbRatingsFormat.encode(snapshot)))
        assertNull(ImdbRatingsFormat.decode(null))
        assertNull(ImdbRatingsFormat.decode("{"))
        assertNull(ImdbRatingsFormat.decode("""{"titles":{}}"""))
        assertNotNull(ImdbRatingsFormat.decode("""{"updated":1,"titles":{},"episodes":{}}"""))
    }

    @Test fun theCacheDeletesAnExpiredSnapshot() {        val directory = temp.newFolder("imdb-ratings")
        ImdbRatingsCache.directory = directory
        ImdbRatingsCache.clear()
        val now = System.currentTimeMillis()
        ImdbRatingsCache.save(ImdbRatingsSnapshot(now, mapOf("tt100" to ImdbScore(8.9, 10))))
        assertEquals(8.9, ImdbRatingsCache.title("tt100")!!.rating, 0.0)
        assertEquals(8.9, ImdbRatingsCache.snapshot(now + 47L * 3600 * 1000)!!.titles.getValue("tt100").rating, 0.0)
        assertNull(ImdbRatingsCache.snapshot(now + 49L * 3600 * 1000))
        assertFalse(java.io.File(directory, "ratings.json").exists())
        assertNull(ImdbRatingsCache.title("tt100"))
    }

    @Test fun episodeLookupNeedsASeriesAndNumbers() {
        val directory = temp.newFolder("imdb-ratings-2")
        ImdbRatingsCache.directory = directory
        ImdbRatingsCache.clear()
        ImdbRatingsCache.save(
            ImdbRatingsSnapshot(
                System.currentTimeMillis(),
                episodes = mapOf(ImdbRatingsSnapshot.episodeKey("tt100", 3, 7) to ImdbScore(9.4, 1000))
            )
        )
        assertEquals(9.4, ImdbRatingsCache.episode("tt100", 3, 7)!!.rating, 0.0)
        assertNull(ImdbRatingsCache.episode("tt100", 3, 8))
        assertNull(ImdbRatingsCache.episode(null, 3, 7))
        ImdbRatingsCache.clear()
        assertFalse(java.io.File(directory, "ratings.json").exists())
    }

    @Test fun anEmptyWantedListNeverDownloads() {
        val sync = ImdbRatingsSync { _, _ -> throw AssertionError("must not download a dataset") }
        val snapshot = sync.run(ImdbRatingsWanted.Wanted(emptySet(), emptySet()), directory = temp.newFolder("empty"))
        assertTrue(snapshot.isEmpty)
    }

    @Test fun theSyncKeepsOnlyTheWantedTitlesAndEpisodes() {
        val episodesTsv = "tconst\tparentTconst\tseasonNumber\tepisodeNumber\n" +
            "tt001\ttt100\t1\t1\n" +
            "tt002\ttt100\t1\t2\n" +
            "tt003\ttt200\t2\t5\n"
        val ratingsTsv = "tconst\taverageRating\tnumVotes\n" +
            "tt100\t8.9\t120000\n" +
            "tt001\t9.1\t5000\n" +
            "tt002\t8.4\t4200\n" +
            "tt999\t7.2\t10\n"
        val directory = temp.newFolder("datasets")
        val sync = ImdbRatingsSync { url, target ->
            target.writeText(if (url == ImdbRatingsFormat.EPISODE_URL) episodesTsv else ratingsTsv)
        }
        val snapshot = sync.run(
            ImdbRatingsWanted.Wanted(setOf("tt100"), setOf("tt100")),
            now = 123L,
            directory = directory
        )
        assertEquals(123L, snapshot.updated)
        assertEquals(setOf("tt100"), snapshot.titles.keys)
        assertEquals(8.9, snapshot.title("tt100")!!.rating, 0.0)
        assertEquals(setOf("tt100:S01E01", "tt100:S01E02"), snapshot.episodes.keys)
        assertEquals(9.1, snapshot.episode("tt100", 1, 1)!!.rating, 0.0)
        assertNull(snapshot.episode("tt200", 2, 5))
    }

    @Test fun episodeParsingCanBeTurnedOff() {
        val ratingsTsv = "tconst\taverageRating\tnumVotes\ntt100\t8.9\t120000\n"
        var episodeDownloads = 0
        val directory = temp.newFolder("no-episodes")
        val sync = ImdbRatingsSync { url, target ->
            if (url == ImdbRatingsFormat.EPISODE_URL) episodeDownloads++
            target.writeText(ratingsTsv)
        }
        val snapshot = sync.run(
            ImdbRatingsWanted.Wanted(setOf("tt100"), setOf("tt100")),
            episodesEnabled = false,
            directory = directory
        )
        assertEquals(0, episodeDownloads)
        assertEquals(setOf("tt100"), snapshot.titles.keys)
        assertTrue(snapshot.episodes.isEmpty())
    }
}
