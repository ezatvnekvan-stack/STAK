package app.stak.nativeapp.data.catalog

import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.library.JellyfinPlayback
import app.stak.nativeapp.data.net.DirectJellyfin
import app.stak.nativeapp.data.net.number
import app.stak.nativeapp.data.net.objects
import app.stak.nativeapp.data.net.text
import app.stak.nativeapp.data.tracking.jellyfinScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/** Extra episode/movie facts that the Simkl cache does not carry for Continue Watching rows. */
data class ContinueInfo(
    val episodeTitle: String? = null,
    val runtimeMinutes: Int? = null,
)

/** Parse "145 min", "45m", "1h 25m", "2h" style runtime labels into minutes. */
fun parseRuntimeMinutes(raw: String?): Int? {
    val text = raw?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
    Regex("^(\\d+)\\s*(?:min|mins|minute|minutes|m)$").matchEntire(text)?.let { match ->
        return match.groupValues[1].toIntOrNull()?.takeIf { it > 0 }
    }
    Regex("^(?:(\\d+)\\s*h(?:ours?)?)?\\s*(?:(\\d+)\\s*m(?:in(?:utes?)?)?)?$").matchEntire(text)?.let { match ->
        val hours = match.groupValues[1].toIntOrNull() ?: 0
        val minutes = match.groupValues[2].toIntOrNull() ?: 0
        val total = hours * 60 + minutes
        if (total > 0) return total
    }
    return null
}

internal fun cleanEpisodeTitle(name: String?, seriesName: String): String? {
    val title = name?.trim().orEmpty()
    if (title.isEmpty()) return null
    if (title.equals(seriesName, ignoreCase = true)) return null
    if (title.matches(Regex("(?i)^episode\\s*\\d+$"))) return null
    return title
}

/**
 * Cache of episode names and runtimes for Continue Watching. Simkl only returns watched episodes
 * and `next_to_watch` codes, so the next episode's name and runtime come from the Jellyfin library
 * (when present) or the existing TMDb/Cinemeta metadata route. Results are cached in memory and
 * failed lookups wait five minutes before retrying; the UI never blocks on this.
 */
object ContinueMetadata {
    private const val PREFS = "stak_continue_metadata"
    private const val KEY = "entries_v1"
    private const val MAX_ENTRIES = 300
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _info = MutableStateFlow(loadPersisted())
    val info: StateFlow<Map<String, ContinueInfo>> = _info.asStateFlow()
    private val inflight = ConcurrentHashMap.newKeySet<String>()
    private val attempted = ConcurrentHashMap<String, Long>()
    private val retryAfterMs = 5 * 60_000L

    private fun loadPersisted(): Map<String, ContinueInfo> = runCatching {
        val context = NativeRuntime.settings.applicationContext
        val raw = context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyMap()
        val obj = com.google.gson.JsonParser.parseString(raw).asJsonObject
        obj.entrySet().mapNotNull { (key, value) ->
            val row = value.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            val title = row.get("e")?.takeIf { it.isJsonPrimitive }?.asString
            val runtime = runCatching { row.get("r")?.takeIf { it.isJsonPrimitive }?.asInt }.getOrNull()
            if (title == null && runtime == null) null else key to ContinueInfo(title, runtime)
        }.toMap()
    }.getOrDefault(emptyMap())

    private fun persist(map: Map<String, ContinueInfo>) {
        runCatching {
            val context = NativeRuntime.settings.applicationContext
            val obj = com.google.gson.JsonObject()
            map.entries.toList().takeLast(MAX_ENTRIES).forEach { (key, info) ->
                obj.add(key, com.google.gson.JsonObject().apply {
                    info.episodeTitle?.let { addProperty("e", it) }
                    info.runtimeMinutes?.let { addProperty("r", it) }
                })
            }
            context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).edit().putString(KEY, obj.toString()).apply()
        }
    }

    fun key(media: MediaItem, season: Int? = media.season, episode: Int? = media.episode): String =
        if (media.isSeries && season != null && episode != null) "${media.mediaKey}:$season:$episode"
        else "${media.mediaKey}:movie"

    fun ensure(media: MediaItem, season: Int? = media.season, episode: Int? = media.episode) {
        val cacheKey = key(media, season, episode)
        if (_info.value.containsKey(cacheKey)) return
        val now = System.currentTimeMillis()
        attempted[cacheKey]?.let { if (now - it < retryAfterMs) return }
        if (!inflight.add(cacheKey)) return
        attempted[cacheKey] = now
        scope.launch {
            try {
                val loaded = load(media, season, episode) ?: return@launch
                if (loaded.episodeTitle != null || loaded.runtimeMinutes != null) {
                    _info.update { current ->
                        val next = if (current.size >= MAX_ENTRIES) current.entries.drop(current.size - MAX_ENTRIES + 1).associate { it.key to it.value } + (cacheKey to loaded) else current + (cacheKey to loaded)
                        persist(next)
                        next
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
            } finally {
                inflight.remove(cacheKey)
            }
        }
    }

    private suspend fun load(media: MediaItem, season: Int?, episode: Int?): ContinueInfo? {
        if (media.isSeries && season != null && episode != null) {
            val jf = runCatching { jellyfinEpisodeInfo(media, season, episode) }.getOrNull()
            if (jf?.episodeTitle != null && jf.runtimeMinutes != null) return jf
            val meta = runCatching { metadataEpisodeInfo(media, season, episode) }.getOrNull()
            return ContinueInfo(
                episodeTitle = jf?.episodeTitle ?: meta?.episodeTitle,
                runtimeMinutes = jf?.runtimeMinutes ?: meta?.runtimeMinutes,
            )
        }
        parseRuntimeMinutes(media.runtime)?.let { return ContinueInfo(runtimeMinutes = it) }
        val meta = runCatching { metadataMovieRuntime(media) }.getOrNull()
        return ContinueInfo(runtimeMinutes = meta)
    }

    private suspend fun jellyfinEpisodeInfo(media: MediaItem, season: Int, episode: Int): ContinueInfo? {
        val settings = runCatching { NativeRuntime.settings }.getOrNull() ?: return null
        if (!settings.jellyfinConnected) return null
        val user = settings.jellyfinUserId.orEmpty()
        if (user.isBlank()) return null
        val seriesMedia = media.copy(
            jellyfinId = null,
            jellyfinSeriesId = media.jellyfinSeriesId ?: media.jellyfinId?.takeIf { media.episode == null },
            season = null,
            episode = null,
        )
        val seriesId = JellyfinPlayback.resolve(seriesMedia) ?: return null
        val data = DirectJellyfin.sessionRequest(
            "/Shows/$seriesId/Episodes",
            mapOf(
                "UserId" to user,
                "Season" to season.toString(),
                "Fields" to "ProviderIds,UserData,RunTimeTicks",
            ),
            expectedScope = jellyfinScope(settings),
        )
        val row = data.objects("Items").firstOrNull { item ->
            item.number("ParentIndexNumber")?.toInt() == season && item.number("IndexNumber")?.toInt() == episode
        } ?: return null
        val title = cleanEpisodeTitle(row.text("Name"), media.name)
        val ticks = row.number("RunTimeTicks") ?: 0.0
        val minutes = if (ticks > 0) ((ticks / 10_000.0) / 60_000.0).roundToInt().takeIf { it > 0 } else null
        return ContinueInfo(title, minutes)
    }

    private suspend fun metadataEpisodeInfo(media: MediaItem, season: Int, episode: Int): ContinueInfo? {
        val id = media.mediaKey
        if (!id.matches(Regex("tt\\d+|tmdb:\\d+"))) return null
        val repo = MediaRepository()
        val episodes = if (!NativeRuntime.settings.tmdbKey.isNullOrBlank()) {
            runCatching { repo.seasonDetails(id, season) }.getOrDefault(emptyList())
        } else emptyList()
        val rows = episodes.ifEmpty {
            runCatching { repo.details("series", id, firstSeasonOnly = false).episodes }.getOrDefault(emptyList())
        }
        val found = rows.firstOrNull { it.season == season && it.episode == episode } ?: return null
        return ContinueInfo(
            episodeTitle = cleanEpisodeTitle(found.name, media.name),
            runtimeMinutes = parseRuntimeMinutes(found.runtime),
        )
    }

    private suspend fun metadataMovieRuntime(media: MediaItem): Int? {
        val id = media.mediaKey
        if (!id.matches(Regex("tt\\d+|tmdb:\\d+"))) return null
        val details = MediaRepository().details("movie", id, firstSeasonOnly = true)
        return parseRuntimeMinutes(details.item.runtime)
    }
}
