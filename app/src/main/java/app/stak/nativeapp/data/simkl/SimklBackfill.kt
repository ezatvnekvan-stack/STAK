package app.stak.nativeapp.data.simkl

import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.tracking.JournalEntry
import com.google.gson.JsonArray
import com.google.gson.JsonObject

data class BackfillMovie(val media: MediaItem, val watchedAt: Long?)

data class BackfillEpisode(val show: MediaItem, val season: Int, val episode: Int, val watchedAt: Long?)

data class BackfillPlan(
    val movies: List<BackfillMovie>,
    val episodes: List<BackfillEpisode>,
    val skippedExistingMovies: Int,
    val skippedExistingEpisodes: Int,
    val unmatched: List<String>,
    val localWatchlist: List<MediaItem>,
) {
    val total: Int get() = movies.size + episodes.size
    val isEmpty: Boolean get() = total == 0 && localWatchlist.isEmpty()
}

data class BackfillRunResult(
    val moviesAdded: Int,
    val episodesAdded: Int,
    val notFound: List<String>,
    val failedBatches: Int,
    val error: String? = null,
)

data class WatchlistImportResult(
    val added: Int,
    val notFound: List<String>,
    val error: String? = null,
)

/**
 * Pure planner for the one-time Jellyfin -> Simkl backfill. Only sends items Jellyfin has as played
 * and Simkl does not know as watched yet; existing Simkl dates and entries are never overwritten.
 */
fun planBackfill(
    history: List<JournalEntry>,
    localWatchlist: List<MediaItem>,
    simklItems: List<SimklItem>,
    simklEpisodes: List<SimklEpisodeWatchWithShow>,
): BackfillPlan {
    val watchedEpisodes = simklEpisodes.map { it.simklId to (it.season to it.episode) }.toSet()
    val movies = mutableListOf<BackfillMovie>()
    val episodes = mutableListOf<BackfillEpisode>()
    val unmatched = mutableListOf<String>()
    var skippedMovies = 0
    var skippedEpisodes = 0
    val seenMovies = HashSet<String>()
    val seenEpisodes = HashSet<String>()
    for (entry in history) {
        if (!entry.played) continue
        val media = entry.media
        val isEpisode = media.season != null && media.episode != null
        if (!isEpisode) {
            if (media.isSeries) {
                // A series-level played flag without episode identity cannot be sent safely.
                unmatched += media.name
                continue
            }
            val item = simklItems.matchFor(media)
            if (item != null && (item.status == "completed" || item.lastWatchedAt != null)) {
                skippedMovies++
                continue
            }
            val key = media.mediaKey
            if (!seenMovies.add(key)) continue
            movies += BackfillMovie(media, entry.watchedAt)
        } else {
            val season = media.season ?: continue
            val episode = media.episode ?: continue
            val show = media.copy(type = "series", season = null, episode = null)
            val item = simklItems.matchFor(show)
            if (item != null && item.simklId to (season to episode) in watchedEpisodes) {
                skippedEpisodes++
                continue
            }
            val key = "${show.mediaKey}:$season:$episode"
            if (!seenEpisodes.add(key)) continue
            episodes += BackfillEpisode(show, season, episode, entry.watchedAt)
        }
    }
    val watchlistToImport = localWatchlist.filter { media ->
        val isEpisode = media.season != null && media.episode != null
        if (isEpisode) return@filter false
        simklItems.matchFor(media) == null
    }
    return BackfillPlan(movies, episodes, skippedMovies, skippedEpisodes, unmatched.distinct(), watchlistToImport)
}

data class SimklEpisodeWatchWithShow(val simklId: Long, val season: Int, val episode: Int, val watchedAt: Long?)

fun buildIds(media: MediaItem, item: SimklItem? = null): JsonObject {
    val ids = item?.ids ?: simklIdsOf(media)
    return JsonObject().apply {
        ids.toWireMap().forEach { (key, value) ->
            if (value is Number) addProperty(key, value) else addProperty(key, value.toString())
        }
    }
}

private fun JsonObject.putIds(media: MediaItem, item: SimklItem? = null) {
    add("ids", buildIds(media, item))
    if (media.name.isNotBlank()) addProperty("title", media.name)
    media.year?.toIntOrNull()?.let { addProperty("year", it) }
}

fun historyMovieBatch(movies: List<BackfillMovie>, now: Long = System.currentTimeMillis()): JsonObject {
    val array = JsonArray()
    for (movie in movies) {
        array.add(JsonObject().apply {
            putIds(movie.media)
            addProperty("watched_at", SimklTime.stamp(movie.watchedAt))
        })
    }
    return JsonObject().apply { add("movies", array) }
}

fun historyEpisodeBatch(episodes: List<BackfillEpisode>, now: Long = System.currentTimeMillis()): JsonObject {
    val grouped = episodes.groupBy { it.show.mediaKey }
    val shows = JsonArray()
    for ((_, list) in grouped) {
        val show = list.first().show
        val seasons = list.groupBy { it.season }.toSortedMap().map { (season, eps) ->
            JsonObject().apply {
                addProperty("number", season)
                val epArray = JsonArray()
                eps.sortedBy { it.episode }.forEach { ep ->
                    epArray.add(JsonObject().apply {
                        addProperty("number", ep.episode)
                        addProperty("watched_at", SimklTime.stamp(ep.watchedAt))
                    })
                }
                add("episodes", epArray)
            }
        }
        shows.add(JsonObject().apply {
            putIds(show)
            addProperty("use_tmdb_seasons", true)
            add("seasons", JsonArray().apply { seasons.forEach { add(it) } })
        })
    }
    return JsonObject().apply { add("shows", shows) }
}

/** Split a backfill plan into bounded /sync/history batches. */
fun backfillHistoryBatches(plan: BackfillPlan, maxMovies: Int = 50, maxEpisodes: Int = 150): List<JsonObject> {
    val out = mutableListOf<JsonObject>()
    plan.movies.chunked(maxMovies).forEach { out += historyMovieBatch(it) }
    plan.episodes.chunked(maxEpisodes).forEach { out += historyEpisodeBatch(it) }
    return out
}

fun watchlistImportBatch(items: List<MediaItem>): JsonObject {
    val movies = JsonArray()
    val shows = JsonArray()
    for (media in items) {
        val entry = JsonObject().apply {
            addProperty("to", "plantowatch")
            putIds(media)
        }
        if (media.isSeries) shows.add(entry) else movies.add(entry)
    }
    return JsonObject().apply {
        if (movies.size() > 0) add("movies", movies)
        if (shows.size() > 0) add("shows", shows)
    }
}

/** Extract counts from a POST /sync/history response. */
fun historyResponseCounts(obj: JsonObject): Triple<Int, Int, List<String>> {
    val added = obj.getAsJsonObject("added")
    val movies = runCatching { added?.get("movies")?.asInt }.getOrNull() ?: 0
    val episodes = runCatching { added?.get("episodes")?.asInt }.getOrNull() ?: 0
    val notFound = obj.getAsJsonObject("not_found")?.let { collectNotFound(it) }.orEmpty()
    return Triple(movies, episodes, notFound)
}

fun addToListResponseCounts(obj: JsonObject): Pair<Int, List<String>> {
    val added = obj.getAsJsonObject("added")
    val count = (runCatching { added?.get("movies")?.asInt }.getOrNull() ?: 0) + (runCatching { added?.get("shows")?.asInt }.getOrNull() ?: 0)
    val notFound = obj.getAsJsonObject("not_found")?.let { collectNotFound(it) }.orEmpty()
    return count to notFound
}

private fun collectNotFound(obj: JsonObject): List<String> {
    val out = mutableListOf<String>()
    for (key in listOf("movies", "shows", "episodes")) {
        val array = obj.get(key)?.takeIf { it.isJsonArray }?.asJsonArray ?: continue
        for (el in array) {
            val row = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
            val title = row.get("title")?.takeIf { it.isJsonPrimitive }?.asString
            val nested = row.getAsJsonObject("show")?.get("title")?.takeIf { it.isJsonPrimitive }?.asString
            val ids = row.getAsJsonObject("ids")
            val imdb = ids?.get("imdb")?.takeIf { it.isJsonPrimitive }?.asString
            out += title ?: nested ?: imdb ?: key
        }
    }
    return out
}
