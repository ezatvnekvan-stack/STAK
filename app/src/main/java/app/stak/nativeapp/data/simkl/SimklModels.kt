package app.stak.nativeapp.data.simkl

import app.stak.nativeapp.data.MediaItem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Core Simkl domain models shared by the HTTP client, cache, sync engine and UI presenters. */

enum class SimklKind(val wire: String) {
    MOVIE("movie"), TV("tv"), ANIME("anime");

    companion object {
        fun fromTypeKey(key: String?): SimklKind? = when (key?.lowercase()) {
            "movies", "movie" -> MOVIE
            "shows", "show", "tv" -> TV
            "anime" -> ANIME
            else -> null
        }
    }
}

enum class SimklPlan(val wire: String) {
    FREE("free"), PRO("pro"), VIP("vip");

    companion object {
        fun parse(raw: String?): SimklPlan = entries.firstOrNull { it.wire == raw?.lowercase() } ?: FREE
    }

    val supportsRewatch: Boolean get() = this != FREE
    val supportsCustomLists: Boolean get() = this != FREE
}

data class SimklIds(
    val simkl: Long? = null,
    val imdb: String? = null,
    val tmdb: String? = null,
    val tvdb: String? = null,
    val mal: String? = null,
    val anidb: String? = null,
) {
    fun toWireMap(): Map<String, Any> = buildMap {
        simkl?.let { put("simkl", it) }
        imdb?.takeIf { it.isNotBlank() }?.let { put("imdb", it) }
        tmdb?.takeIf { it.isNotBlank() }?.let { put("tmdb", it) }
        tvdb?.takeIf { it.isNotBlank() }?.let { put("tvdb", it) }
        mal?.takeIf { it.isNotBlank() }?.let { put("mal", it) }
        anidb?.takeIf { it.isNotBlank() }?.let { put("anidb", it) }
    }
}

data class SimklEpisodeWatch(
    val season: Int,
    val episode: Int,
    val watchedAt: Long? = null,
    val title: String? = null,
)

data class SimklItem(
    val simklId: Long,
    val kind: SimklKind,
    val animeType: String? = null,
    val title: String,
    val year: Int? = null,
    val poster: String? = null,
    val ids: SimklIds = SimklIds(simkl = simklId),
    val status: String? = null,
    val watchedEpisodes: Int = 0,
    val totalEpisodes: Int = 0,
    val notAiredEpisodes: Int = 0,
    val lastWatchedAt: Long? = null,
    val nextToWatch: String? = null,
    val addedToWatchlistAt: Long? = null,
    val userRating: Int? = null,
    val userRatedAt: Long? = null,
    val memoText: String? = null,
    val memoPrivate: Boolean = false,
    val isRewatch: Boolean = false,
    val rewatchId: Long? = null,
    val rewatchStatus: String? = null,
    val episodes: List<SimklEpisodeWatch> = emptyList(),
    val updatedAt: Long = 0,
) {
    val isCompleted: Boolean get() = status == "completed"
    val isWatchedMovie: Boolean get() = kind == SimklKind.MOVIE && status == "completed"
    val posterUrl: String? get() = poster?.takeIf { it.isNotBlank() }?.let { fragment ->
        if (fragment.startsWith("http")) fragment else "https://wsrv.nl/?url=https://simkl.in/posters/${fragment}_m.webp&q=90"
    }
}

data class SimklPlayback(
    val playbackId: Long,
    val kind: SimklKind,
    val simklId: Long,
    val title: String,
    val year: Int? = null,
    val poster: String? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val progress: Double = 0.0,
    val pausedAt: Long? = null,
    val ids: SimklIds = SimklIds(simkl = simklId),
)

data class SimklListSummary(
    val listId: Long,
    val name: String,
    val slug: String? = null,
    val mediaType: String? = null,
    val type: String? = null,
    val privacy: String? = null,
    val role: String? = null,
    val pinned: Boolean = false,
    val itemCount: Int = 0,
    val description: String? = null,
    val updatedAt: Long? = null,
    val topItemsJson: String? = null,
)

data class SimklListItem(
    val listId: Long,
    val simklId: Long,
    val title: String,
    val year: Int? = null,
    val posterUrl: String? = null,
    val position: Int = 0,
    val userPosition: Int? = null,
    val mediaType: String? = null,
    val rawJson: String? = null,
)

data class SimklProfile(
    val userId: Long,
    val name: String = "",
    val avatar: String? = null,
    val plan: SimklPlan = SimklPlan.FREE,
    val timezone: String = "UTC",
    val animeTitleLanguage: String = "en",
    val hideAnime: Boolean = false,
    val spoilersJson: String? = null,
    val preferencesJson: String? = null,
    val updatedAt: Long = 0,
)

data class SimklStats(
    val totalMinutes: Int = 0,
    val moviesCompleted: Int = 0,
    val moviesMinutes: Int = 0,
    val tvWatching: Int = 0,
    val tvWatchedEpisodes: Int = 0,
    val tvMinutes: Int = 0,
    val animeWatching: Int = 0,
    val animeWatchedEpisodes: Int = 0,
    val animeMinutes: Int = 0,
    val lastWeekMinutes: Int = 0,
    val fetchedAt: Long = 0,
)

data class SimklDeviceCode(
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val verificationUriComplete: String,
    val expiresIn: Long,
    val interval: Long,
)

sealed interface SimklPollResult {
    data object Pending : SimklPollResult
    data object SlowDown : SimklPollResult
    data object Expired : SimklPollResult
    data object InvalidClient : SimklPollResult
    data class Tokens(val accessToken: String, val refreshToken: String, val scope: String, val expiresInSeconds: Long) : SimklPollResult
}

data class SimklTokenPair(val accessToken: String, val refreshToken: String?, val scope: String?, val expiresInSeconds: Long)

/** A write waiting in the outbox. The payload is already the exact JSON body expected by Simkl. */
data class SimklOutboxRow(
    val id: Long = 0,
    val kind: String,
    val method: String,
    val path: String,
    val queryJson: String? = null,
    val bodyJson: String? = null,
    val coalesceKey: String? = null,
    val createdAt: Long = 0,
    val attempts: Int = 0,
    val state: String = "pending",
    val lastError: String? = null,
    val label: String? = null,
)

sealed class SimklError(message: String, val retryAfterSeconds: Long? = null) : Exception(message) {
    class Unauthorized(message: String = "Simkl authorization failed.", val error: String? = null, retryAfterSeconds: Long? = null) : SimklError(message, retryAfterSeconds)
    class NeedsReauth(message: String = "Simkl sign-in expired. Please reconnect your account.") : SimklError(message)
    class InsufficientScope(message: String = "Simkl write permission is missing. Reconnect to grant it.") : SimklError(message)
    class PremiumOnly(message: String = "This is a Simkl PRO/VIP feature.") : SimklError(message)
    class RateLimited(message: String, retryAfterSeconds: Long?, val daily: Boolean) : SimklError(message, retryAfterSeconds)
    class InvalidClient(message: String = "Simkl client configuration is invalid.") : SimklError(message)
    class Server(message: String, val code: Int = 0, retryAfterSeconds: Long? = null) : SimklError(message, retryAfterSeconds)
    class Network(cause: Throwable) : SimklError("Could not reach Simkl. ${cause.message ?: "Check your connection."}")
    class Api(message: String, val code: Int = 0, val error: String? = null) : SimklError(message)
}

/** Simkl's placeholder for "a very long time ago" — never render the literal 1970 date. */
const val SIMKL_UNKNOWN_DATE_MS: Long = 1000L

object SimklTime {
    fun parseMillis(raw: String?): Long? {
        val value = raw?.takeIf { it.isNotBlank() }?.trim() ?: return null
        return runCatching { Instant.parse(value).toEpochMilli() }
            .recoverCatching { java.time.OffsetDateTime.parse(value).toInstant().toEpochMilli() }
            .recoverCatching { LocalDate.parse(value).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli() }
            .getOrNull()
    }

    fun iso(ms: Long?): String? = ms?.let { Instant.ofEpochMilli(it).toString() }

    /** Never null: an unknown date becomes Simkl's "very long time ago" placeholder. */
    fun stamp(ms: Long?): String = Instant.ofEpochMilli(ms ?: SIMKL_UNKNOWN_DATE_MS).toString()

    fun isUnknown(ms: Long?): Boolean = ms != null && ms <= 86_400_000L * 2

    fun day(ms: Long?): LocalDate? = ms?.takeIf { !isUnknown(it) }?.let { Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).toLocalDate() }
}

/** Extract ids from a Simkl item/movie/show container. */
fun simklIdsOf(media: MediaItem): SimklIds {
    val id = media.id
    val imdb = media.imdbId?.takeIf { it.startsWith("tt") } ?: id.takeIf { it.matches(Regex("tt\\d+")) }
    return SimklIds(
        simkl = id.removePrefix("simkl:").toLongOrNull()?.takeIf { id.startsWith("simkl:") },
        imdb = imdb,
        tmdb = id.removePrefix("tmdb:").takeIf { id.startsWith("tmdb:") && it.matches(Regex("\\d+")) },
    )
}

fun SimklItem.matches(ids: SimklIds): Boolean {
    if (ids.simkl != null && ids.simkl == simklId) return true
    if (ids.imdb != null && this.ids.imdb != null && ids.imdb.equals(this.ids.imdb, ignoreCase = true)) return true
    if (ids.tmdb != null && this.ids.tmdb != null && ids.tmdb == this.ids.tmdb) return true
    if (ids.tvdb != null && this.ids.tvdb != null && ids.tvdb == this.ids.tvdb) return true
    return false
}

fun SimklItem.matches(media: MediaItem): Boolean = matches(simklIdsOf(media))
