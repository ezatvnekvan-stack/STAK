package app.stak.nativeapp.data.simkl

import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.library.JellyfinIntelligence
import app.stak.nativeapp.data.library.jellyfinMediaItem
import app.stak.nativeapp.data.net.DirectJellyfin
import app.stak.nativeapp.data.net.objects
import app.stak.nativeapp.data.net.text

/** One watched-state change observed in Jellyfin that Simkl does not know about yet. */
sealed interface MirrorAction {
    data class Movie(val media: MediaItem, val watched: Boolean) : MirrorAction
    data class Episode(val media: MediaItem, val season: Int, val episode: Int, val watched: Boolean) : MirrorAction
}

/** Base identity for unwatch tombstones: imdb, tmdb or the media key. */
fun unwatchTombstoneBase(media: MediaItem): String {
    val ids = simklIdsOf(media)
    return ids.imdb ?: ids.tmdb?.let { "tmdb:$it" } ?: media.mediaKey
}

/** Keys checked for one Jellyfin watched entry: whole title, season and one episode. */
fun unwatchTombstoneKeys(media: MediaItem, season: Int? = null, episode: Int? = null): List<String> {
    val base = unwatchTombstoneBase(media)
    val out = mutableListOf(base)
    if (season != null) {
        out += "$base:s$season"
        if (episode != null) out += "$base:$season:$episode"
    }
    return out
}

fun parseUnwatchTombstones(raw: String?): Map<String, Long> {
    val obj = raw?.let { runCatching { com.google.gson.JsonParser.parseString(it).asJsonObject }.getOrNull() } ?: return emptyMap()
    val out = HashMap<String, Long>()
    for ((key, value) in obj.entrySet()) {
        runCatching { out[key] = value.asLong }.getOrNull()
    }
    return out
}

fun encodeUnwatchTombstones(map: Map<String, Long>): String {
    val obj = com.google.gson.JsonObject()
    map.entries.sortedByDescending { it.value }.take(2_000).forEach { (key, value) -> obj.addProperty(key, value) }
    return obj.toString()
}

fun isUnwatchSuppressed(tombstones: Map<String, Long>, media: MediaItem, season: Int?, episode: Int?, watchedAt: Long): Boolean =
    unwatchTombstoneKeys(media, season, episode).any { (tombstones[it] ?: 0L) >= watchedAt }

/**
 * Compare Jellyfin's watched flags with the local Simkl cache and return only the real differences.
 * Already-synced rows (for example a plugin echo of our own Simkl write) produce no action, so the
 * mirror never loops or overwrites a deliberate in-app change with stale Jellyfin state.
 */
fun mirrorActions(
    observed: List<MediaItem>,
    itemFor: (MediaItem) -> SimklItem?,
    episodeWatched: (Long, Int, Int) -> Boolean,
): List<MirrorAction> {
    val out = mutableListOf<MirrorAction>()
    for (media in observed) {
        if (media.jellyfinUserDataKnown != true) continue
        if (media.isSeries) {
            val season = media.season ?: continue
            val episode = media.episode ?: continue
            val item = itemFor(media)
            val simklWatched = item?.let { episodeWatched(it.simklId, season, episode) } ?: false
            if (media.watched != simklWatched) out += MirrorAction.Episode(media, season, episode, media.watched)
        } else {
            val item = itemFor(media)
            val simklWatched = item?.status == "completed"
            if (media.watched != simklWatched) out += MirrorAction.Movie(media, media.watched)
        }
    }
    return out
}

/**
 * Mirror a live Jellyfin `UserDataChanged` event into Simkl. The app still never writes Jellyfin:
 * Jellyfin stays the library/playback source, Simkl stays the writable tracking authority, and a
 * manual Jellyfin watched toggle is imported once instead of being ignored.
 */
suspend fun mirrorJellyfinWatchedChanges(ids: Set<String>, repository: SimklRepository): Boolean {
    if (ids.isEmpty() || !NativeRuntime.settings.jellyfinConnected) return false
    return try {
        val data = JellyfinIntelligence.items(
            mapOf(
                "Ids" to ids.joinToString(","),
                "Fields" to "ProviderIds,UserData",
                "Limit" to "100",
            )
        )
        val server = DirectJellyfin.normalizeServer(NativeRuntime.settings.jellyfinUrl.orEmpty())
        val observed = data.objects("Items")
            .filter { it.text("Type") in setOf("Movie", "Episode") }
            .map { jellyfinMediaItem(it, server) }
        val items = repository.cachedItemsSnapshot()
        val watchedEpisodes = repository.cachedWatchedEpisodesSnapshot()
        val actions = mirrorActions(
            observed = observed,
            itemFor = { media -> items.matchFor(media) },
            episodeWatched = { simklId, season, episode -> (season to episode) in watchedEpisodes[simklId].orEmpty() },
        )
        var any = false
        for (action in actions) {
            val ok = when (action) {
                is MirrorAction.Movie -> repository.setMovieWatched(action.media, action.watched, keepOnWatchlist = true)
                is MirrorAction.Episode -> repository.setEpisodeWatched(action.media, action.season, action.episode, action.watched)
            }
            any = any || ok
        }
        any
    } catch (cancelled: kotlinx.coroutines.CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        false
    }
}
