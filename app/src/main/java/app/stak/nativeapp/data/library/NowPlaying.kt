package app.stak.nativeapp.data.library

import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.net.DirectJellyfin
import app.stak.nativeapp.data.net.number
import app.stak.nativeapp.data.net.objectOrNull
import app.stak.nativeapp.data.net.text
import app.stak.nativeapp.data.simkl.sameContinueTitle
import app.stak.nativeapp.data.tracking.jellyfinScope
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** A playback session currently running (or paused) on the user's Jellyfin server. */
data class NowPlaying(
    val media: MediaItem,
    val positionMs: Long,
    val durationMs: Long,
    val paused: Boolean,
    val updatedAt: Long,
    val sessionId: String?,
)

/** Smoothly interpolated live progress for the currently playing item. */
data class NowPlayingProgress(
    val media: MediaItem,
    val positionMs: Long,
    val durationMs: Long,
    val progress: Float,
    val paused: Boolean,
)

sealed interface NowPlayingSignal {
    data class Update(val value: NowPlaying) : NowPlayingSignal
    data object Clear : NowPlayingSignal
    data object Ignore : NowPlayingSignal
}

private fun JsonObject.bool(key: String): Boolean? =
    get(key)?.takeIf { it.isJsonPrimitive }?.let { runCatching { it.asBoolean }.getOrNull() }

private fun ticksToMs(value: Double?): Long = ((value ?: 0.0) / 10_000.0).toLong().coerceAtLeast(0)

/**
 * Interpret one Jellyfin WebSocket playback message. Supports the PlaybackProgressInfo shape
 * (`Data.PlaybackInfo`/`Data.Item`/`Data.PlayState`) and the flatter PlaybackStart/Stopped shape.
 */
fun parseNowPlayingSignal(
    text: String,
    user: String,
    server: String,
    now: Long,
    current: NowPlaying? = null,
): NowPlayingSignal {
    val root = runCatching { JsonParser.parseString(text).asJsonObject }.getOrNull() ?: return NowPlayingSignal.Ignore
    val type = root.text("MessageType") ?: return NowPlayingSignal.Ignore
    if (type !in setOf("PlaybackStart", "PlaybackProgress", "PlaybackStopped")) return NowPlayingSignal.Ignore
    val data = root.objectOrNull("Data") ?: return NowPlayingSignal.Ignore
    val dataUser = data.text("UserId") ?: data.objectOrNull("User")?.text("Id")
    if (!dataUser.isNullOrBlank() && user.isNotBlank() && dataUser != user) return NowPlayingSignal.Ignore
    if (type == "PlaybackStopped") return NowPlayingSignal.Clear

    val playbackInfo = data.objectOrNull("PlaybackInfo")
    val playState = data.objectOrNull("PlayState")
    val sessionId = data.text("SessionId") ?: playbackInfo?.text("SessionId") ?: playState?.text("SessionId")
        ?: current?.sessionId
    val itemObj = data.objectOrNull("Item") ?: data.objectOrNull("NowPlayingItem") ?: playbackInfo?.objectOrNull("Item")
    val built = itemObj?.let { runCatching { jellyfinMediaItem(it, server) }.getOrNull() }
    val previous = current?.takeIf { sessionId == null || it.sessionId == sessionId }
    val media = built ?: previous?.media ?: return NowPlayingSignal.Ignore
    val ticks = playState?.number("PositionTicks")
        ?: playbackInfo?.number("PositionTicks")
        ?: data.number("PositionTicks")
    val position = if (ticks != null) ticksToMs(ticks) else (previous?.positionMs ?: 0L)
    val duration = media.durationMs.takeIf { it > 0 }
        ?: previous?.durationMs?.takeIf { it > 0 }
        ?: ticksToMs(itemObj?.number("RunTimeTicks"))
    val paused = playState?.bool("IsPaused") ?: playbackInfo?.bool("IsPaused") ?: data.bool("IsPaused") ?: (previous?.paused ?: false)
    return NowPlayingSignal.Update(
        NowPlaying(
            media = if (previous != null && previous.media.jellyfinId == media.jellyfinId) previous.media else media,
            positionMs = position,
            durationMs = duration,
            paused = paused,
            updatedAt = now,
            sessionId = sessionId,
        )
    )
}

/**
 * Fold a fresh Jellyfin report into the live state. A poll that repeats the last reported position
 * while the title keeps playing must not reset the local clock (some clients report progress only
 * occasionally); in that case the existing anchor/updatedAt is kept so the UI keeps advancing.
 * Real forward reports, seeks and pause/resume changes are accepted.
 */
fun mergeNowPlaying(current: NowPlaying?, incoming: NowPlaying, now: Long): NowPlaying {
    if (current == null || current.sessionId != incoming.sessionId ||
        current.media.jellyfinId != incoming.media.jellyfinId || current.paused != incoming.paused) {
        return incoming.copy(updatedAt = now)
    }
    val duration = incoming.durationMs.takeIf { it > 0 } ?: current.durationMs
    if (current.paused) return current.copy(durationMs = duration)
    val reported = incoming.positionMs
    return when {
        reported > current.positionMs + 750L -> incoming.copy(durationMs = duration, updatedAt = now)
        reported < current.positionMs - 5_000L -> incoming.copy(durationMs = duration, updatedAt = now)
        else -> current.copy(durationMs = duration)
    }
}

/** Live now-playing state, fed by the Jellyfin WebSocket and reconciled with `/Sessions`. */
object NowPlayingTracker {
    private val _state = MutableStateFlow<NowPlaying?>(null)
    val state: StateFlow<NowPlaying?> = _state.asStateFlow()

    fun onMessage(text: String, user: String, server: String) {
        val now = System.currentTimeMillis()
        when (val signal = parseNowPlayingSignal(text, user, server, now, _state.value)) {
            is NowPlayingSignal.Update -> _state.update { mergeNowPlaying(it, signal.value, now) }
            NowPlayingSignal.Clear -> _state.value = null
            NowPlayingSignal.Ignore -> Unit
        }
    }

    fun clear() {
        _state.value = null
    }

    fun positionAt(nowPlaying: NowPlaying, now: Long = System.currentTimeMillis()): Long {
        val elapsed = if (nowPlaying.paused) 0L else (now - nowPlaying.updatedAt).coerceAtLeast(0L)
        val raw = nowPlaying.positionMs + elapsed
        return if (nowPlaying.durationMs > 0) raw.coerceAtMost(nowPlaying.durationMs) else raw.coerceAtLeast(0L)
    }

    fun progressAt(nowPlaying: NowPlaying, now: Long = System.currentTimeMillis()): Float {
        if (nowPlaying.durationMs <= 0) return 0f
        return (positionAt(nowPlaying, now).toDouble() / nowPlaying.durationMs.toDouble()).toFloat().coerceIn(0f, 1f)
    }

    /**
     * Reconcile with Jellyfin's active sessions. Called on connect, on playback signals and while a
     * session is active (a few seconds apart); a fetch failure keeps the WebSocket-fed state.
     */
    suspend fun refreshFromSessions() {
        val settings = runCatching { NativeRuntime.settings }.getOrNull() ?: return
        if (!settings.jellyfinConnected) {
            _state.value = null
            return
        }
        val user = settings.jellyfinUserId.orEmpty()
        val server = DirectJellyfin.normalizeServer(settings.jellyfinUrl.orEmpty())
        try {
            val response = DirectJellyfin.sessionValue(
                "/Sessions",
                mapOf("ActiveWithinSeconds" to "120"),
                expectedScope = jellyfinScope(),
            )
            if (!response.isJsonArray) return
            val now = System.currentTimeMillis()
            val found = response.asJsonArray.firstNotNullOfOrNull { element ->
                val row = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@firstNotNullOfOrNull null
                val rowUser = row.text("UserId") ?: row.objectOrNull("User")?.text("Id")
                if (user.isNotBlank() && rowUser != null && rowUser != user) return@firstNotNullOfOrNull null
                val item = row.objectOrNull("NowPlayingItem") ?: return@firstNotNullOfOrNull null
                if (item.text("Id") == null) return@firstNotNullOfOrNull null
                val media = runCatching { jellyfinMediaItem(item, server) }.getOrNull() ?: return@firstNotNullOfOrNull null
                val playState = row.objectOrNull("PlayState")
                val position = ticksToMs(playState?.number("PositionTicks"))
                val duration = media.durationMs.takeIf { it > 0 } ?: ticksToMs(item.number("RunTimeTicks"))
                val paused = playState?.bool("IsPaused") ?: false
                NowPlaying(media, position, duration, paused, now, row.text("Id"))
            }
            _state.update { current -> found?.let { mergeNowPlaying(current, it, now) } }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Transient fetch error: keep what the WebSocket already told us.
        }
    }
}

/** True when a Home Continue row is the episode/movie currently playing on Jellyfin. */
fun nowPlayingMatches(item: MediaItem, playing: NowPlaying?): Boolean {
    val media = playing?.media ?: return false
    if (!sameContinueTitle(item, media)) return false
    if (!media.isSeries && !item.isSeries) return true
    return item.season == media.season && item.episode == media.episode
}

/**
 * Put the currently playing title first in Continue Watching. A row for the same show/movie keeps
 * its Simkl artwork and identity but adopts the playing episode; an untracked title gets a temporary
 * row that disappears when playback stops.
 */
fun arrangeContinueWatching(rows: List<MediaItem>, playing: MediaItem?): List<MediaItem> {
    if (playing == null) return rows
    val live = playing.copy(progress = 0f, nextUp = false)
    val index = rows.indexOfFirst { sameContinueTitle(it, live) }
    if (index < 0) return listOf(live) + rows
    val matched = rows[index]
    val merged = matched.copy(
        imdbId = matched.imdbId ?: live.imdbId,
        season = live.season ?: matched.season,
        episode = live.episode ?: matched.episode,
        progress = live.progress,
        positionMs = live.positionMs,
        durationMs = live.durationMs.takeIf { it > 0 } ?: matched.durationMs,
        nextUp = false,
        jellyfinId = live.jellyfinId ?: matched.jellyfinId,
        jellyfinSeriesId = live.jellyfinSeriesId ?: matched.jellyfinSeriesId,
        poster = matched.poster ?: live.poster,
        background = matched.background ?: live.background,
        name = matched.name.ifBlank { live.name },
        type = matched.type,
        releaseInfo = live.releaseInfo ?: matched.releaseInfo,
        runtime = live.runtime ?: matched.runtime,
    )
    return listOf(merged) + rows.take(index) + rows.drop(index + 1)
}

/** Snapshot of live progress for a Continue row, or null when that row is not playing. */
fun nowPlayingProgressFor(item: MediaItem, playing: NowPlaying?, now: Long = System.currentTimeMillis()): NowPlayingProgress? {
    if (!nowPlayingMatches(item, playing)) return null
    val current = playing ?: return null
    return NowPlayingProgress(
        media = current.media,
        positionMs = NowPlayingTracker.positionAt(current, now),
        durationMs = current.durationMs,
        progress = NowPlayingTracker.progressAt(current, now),
        paused = current.paused,
    )
}
