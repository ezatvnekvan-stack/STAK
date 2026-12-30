package app.stak.nativeapp

import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.simkl.BackfillEpisode
import app.stak.nativeapp.data.simkl.BackfillMovie
import app.stak.nativeapp.data.simkl.BackfillPlan
import app.stak.nativeapp.data.simkl.SIMKL_UNKNOWN_DATE_MS
import app.stak.nativeapp.data.simkl.SimklEpisodeWatchWithShow
import app.stak.nativeapp.data.simkl.SimklItem
import app.stak.nativeapp.data.simkl.SimklKind
import app.stak.nativeapp.data.simkl.SimklIds
import app.stak.nativeapp.data.simkl.backfillHistoryBatches
import app.stak.nativeapp.data.simkl.planBackfill
import app.stak.nativeapp.data.tracking.JournalEntry
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SimklBackfillTest {
    private fun movie(id: String, name: String, year: String = "2021") = MediaItem(id = id, imdbId = id, type = "movie", name = name, year = year)
    private fun show(id: String, name: String) = MediaItem(id = id, imdbId = id, type = "series", name = name, year = "2022")

    @Test fun planSendsOnlyMissingItemsAndNeverOverwritesExisting() {
        val dune = movie("tt1160419", "Dune")
        val arrival = movie("tt2543164", "Arrival")
        val severance = show("tt11280740", "Severance")
        val history = listOf(
            JournalEntry(dune, watchedAt = 1_700_000_000_000L, played = true, source = "Jellyfin"),
            JournalEntry(arrival, watchedAt = null, played = true, source = "Jellyfin"),
            JournalEntry(severance.copy(season = 1, episode = 1), watchedAt = 1_700_000_100_000L, played = true, source = "Jellyfin"),
            JournalEntry(severance.copy(season = 1, episode = 2), watchedAt = 1_700_000_200_000L, played = true, source = "Jellyfin"),
        )
        val simklItems = listOf(
            SimklItem(simklId = 55, kind = SimklKind.MOVIE, title = "Dune", ids = SimklIds(simkl = 55, imdb = "tt1160419"), status = "completed", lastWatchedAt = 1_600_000_000_000L),
            SimklItem(simklId = 123, kind = SimklKind.TV, title = "Severance", ids = SimklIds(simkl = 123, imdb = "tt11280740"), status = "watching"),
        )
        val simklEpisodes = listOf(SimklEpisodeWatchWithShow(123, 1, 1, 1_700_000_100_000L))
        val localWatchlist = listOf(dune, movie("tt9999999", "Local Only"))

        val plan = planBackfill(history, localWatchlist, simklItems, simklEpisodes)
        assertEquals(listOf("Arrival"), plan.movies.map { it.media.name })
        assertEquals(1, plan.movies.size)
        assertEquals(null, plan.movies[0].watchedAt)
        assertEquals(listOf(1 to 2), plan.episodes.map { it.season to it.episode }.toList())
        assertEquals(1, plan.skippedExistingMovies)
        assertEquals(1, plan.skippedExistingEpisodes)
        assertEquals(listOf("Local Only"), plan.localWatchlist.map { it.name })
    }

    @Test fun batchesUseSimklHistoryShapeAndPlaceholderDate() {
        val plan = BackfillPlan(
            movies = listOf(BackfillMovie(movie("tt1160419", "Dune"), null)),
            episodes = listOf(
                BackfillEpisode(show("tt11280740", "Severance"), 1, 2, 1_700_000_200_000L),
                BackfillEpisode(show("tt11280740", "Severance"), 1, 1, null),
            ),
            skippedExistingMovies = 0, skippedExistingEpisodes = 0, unmatched = emptyList(), localWatchlist = emptyList(),
        )
        val batches = backfillHistoryBatches(plan)
        assertEquals(2, batches.size)
        val movieBody = batches[0]
        val movie = movieBody.getAsJsonArray("movies")[0].asJsonObject
        assertEquals("tt1160419", movie.getAsJsonObject("ids").get("imdb").asString)
        assertEquals("1970-01-01T00:00:01Z", movie.get("watched_at").asString)
        assertEquals(SimklTimeStamp.placeholder, movie.get("watched_at").asString)
        assertEquals(SIMKL_UNKNOWN_DATE_MS, 1000L)

        val showBody = batches[1]
        val show = showBody.getAsJsonArray("shows")[0].asJsonObject
        assertTrue(show.get("use_tmdb_seasons").asBoolean)
        val season = show.getAsJsonArray("seasons")[0].asJsonObject
        assertEquals(1, season.get("number").asInt)
        val episodes = season.getAsJsonArray("episodes")
        assertEquals(2, episodes.size())
        assertEquals(1, episodes[0].asJsonObject.get("number").asInt)
        assertEquals("1970-01-01T00:00:01Z", episodes[0].asJsonObject.get("watched_at").asString)
        assertEquals(2, episodes[1].asJsonObject.get("number").asInt)
        assertEquals("2023-11-14T22:16:40Z", episodes[1].asJsonObject.get("watched_at").asString)
        assertFalse(showBody.has("anime"))
    }

    private object SimklTimeStamp { const val placeholder = "1970-01-01T00:00:01Z" }
}
