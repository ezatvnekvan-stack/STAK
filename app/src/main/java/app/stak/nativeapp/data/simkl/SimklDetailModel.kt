package app.stak.nativeapp.data.simkl

import app.stak.nativeapp.data.Episode
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.db.SimklEpisodeEntity
import java.time.LocalDate

/** Pure presentation model for the single-scroll Details page and its Simkl controls. */

/** Simkl stores plain calendar dates; the API wants UTC midnight for the selected local day. */
fun watchDateMillis(date: LocalDate): Long =
    date.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()

/** The calendar day shown for a stored Simkl watch timestamp (null for the unknown-date placeholder). */
fun watchDateOf(ms: Long?): LocalDate? = SimklTime.day(ms)

/** True while the selected date may be sent to Simkl: never in the future. */
fun watchDateAllowed(date: LocalDate, today: LocalDate = LocalDate.now()): Boolean = !date.isAfter(today)

fun formatWatchDate(ms: Long?): String? =
    watchDateOf(ms)?.format(java.time.format.DateTimeFormatter.ofPattern("MMM d, yyyy", java.util.Locale.US))?.uppercase(java.util.Locale.US)

/** One column of the 30-day activity strip on the Simkl statistics tab. */
data class WatchActivityDay(val date: LocalDate, val count: Int)

/**
 * Watched events per local calendar day for the activity strip: every watched episode and every
 * completed movie with a real date. The unknown-date placeholder is deliberately ignored.
 */
fun watchActivity(
    episodes: List<SimklEpisodeEntity>,
    items: List<SimklItem>,
    days: Int = 30,
    today: LocalDate = LocalDate.now(),
    zone: java.time.ZoneId = java.time.ZoneId.systemDefault(),
): List<WatchActivityDay> {
    val span = days.coerceIn(1, 180)
    val start = today.minusDays((span - 1).toLong())
    val counts = HashMap<LocalDate, Int>()
    fun add(ms: Long?) {
        if (ms == null || SimklTime.isUnknown(ms)) return
        val day = java.time.Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
        if (!day.isBefore(start) && !day.isAfter(today)) counts[day] = (counts[day] ?: 0) + 1
    }
    episodes.forEach { add(it.watchedAt) }
    items.filter { it.kind == SimklKind.MOVIE && it.status == "completed" }.forEach { add(it.lastWatchedAt) }
    return (0 until span).map { offset -> val day = start.plusDays(offset.toLong()); WatchActivityDay(day, counts[day] ?: 0) }
}

data class NextEpisodeRef(val season: Int, val episode: Int) {
    val code: String get() = "S%02dE%02d".format(season, episode)
}

fun parseNextEpisode(value: String?): NextEpisodeRef? {
    val match = Regex("S(\\d+)E(\\d+)", RegexOption.IGNORE_CASE).find(value ?: return null) ?: return null
    val season = match.groupValues[1].toIntOrNull() ?: return null
    val episode = match.groupValues[2].toIntOrNull() ?: return null
    return NextEpisodeRef(season, episode)
}

enum class SeasonWatchState { NONE, PARTIAL, FULL }

data class SeasonWatchProgress(val watched: Int, val total: Int, val state: SeasonWatchState) {
    val fraction: Float get() = if (total > 0) (watched.toFloat() / total).coerceIn(0f, 1f) else 0f
}

fun seasonWatchProgress(watched: Int, total: Int): SeasonWatchProgress {
    val safeTotal = total.coerceAtLeast(0)
    val safeWatched = watched.coerceIn(0, safeTotal)
    val state = when {
        safeTotal == 0 || safeWatched == 0 -> SeasonWatchState.NONE
        safeWatched >= safeTotal -> SeasonWatchState.FULL
        else -> SeasonWatchState.PARTIAL
    }
    return SeasonWatchProgress(safeWatched, safeTotal, state)
}

fun simklStatusLabel(status: String?): String = when (status) {
    "watching" -> "WATCHING"
    "plantowatch" -> "PLAN TO WATCH"
    "completed" -> "COMPLETED"
    "hold" -> "ON HOLD"
    "dropped" -> "DROPPED"
    else -> "TRACK"
}

fun statusOptions(isSeries: Boolean): List<String> =
    if (isSeries) listOf("watching", "plantowatch", "completed", "hold", "dropped")
    else listOf("plantowatch", "completed", "dropped")

/**
 * The next episode to watch from the show's metadata and the current watched flags.
 *
 * Only episodes that have aired (or carry no date) compete; when everything aired is watched the
 * server's `next_to_watch` is kept only if it points at an unwatched episode, otherwise the show
 * is caught up. Future episodes never turn a finished season into "next up".
 */
fun nextEpisodeFor(episodes: List<Episode>, fallback: String? = null, today: LocalDate = LocalDate.now()): NextEpisodeRef? {
    val sorted = episodes.filter { it.season > 0 && it.episode > 0 }
        .distinctBy { it.season to it.episode }
        .sortedWith(compareBy({ it.season }, { it.episode }))
    if (sorted.isEmpty()) return parseNextEpisode(fallback)
    val limit = today.plusDays(1)
    val aired = sorted.filter { ep ->
        val date = ep.released?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        date == null || !date.isAfter(limit)
    }
    val candidate = aired.firstOrNull { !it.watched }
    if (candidate != null) return NextEpisodeRef(candidate.season, candidate.episode)
    val fallbackRef = parseNextEpisode(fallback) ?: return null
    val fallbackEpisode = sorted.firstOrNull { it.season == fallbackRef.season && it.episode == fallbackRef.episode }
    return if (fallbackEpisode == null || !fallbackEpisode.watched) fallbackRef else null
}

/** Watched (season, episode) pairs for one show from the Simkl episode cache. */
fun watchedEpisodePairs(episodes: List<SimklEpisodeEntity>, simklId: Long): Set<Pair<Int, Int>> =
    episodes.asSequence().filter { it.simklId == simklId && it.watchedAt != null }.map { it.season to it.episode }.toSet()

/**
 * Paused playback rows that still make sense for Continue Watching: a completed title or a paused
 * row whose episode is already marked watched locally is stale and must not hide the next episode.
 */
fun activePlaybackRows(
    playback: List<SimklPlayback>,
    items: List<SimklItem>,
    watched: Map<Long, Set<Pair<Int, Int>>>,
): List<SimklPlayback> = playback.filter { row ->
    val item = items.firstOrNull { it.simklId == row.simklId }
    if (item?.status == "completed") return@filter false
    val season = row.season
    val episode = row.episode
    if (season != null && episode != null && (season to episode) in watched[row.simklId].orEmpty()) return@filter false
    true
}

/** Simkl mode's Watchlist is Plan to Watch only; watched/watching titles never stay there. */
fun planToWatchItems(items: List<SimklItem>): List<SimklItem> = items.filter { it.status == "plantowatch" }

/** Same title across Jellyfin live resume and the Simkl account (different servers included). */
fun sameContinueTitle(a: MediaItem, b: MediaItem): Boolean {
    if (a.imdbId != null && b.imdbId != null) return a.imdbId.equals(b.imdbId, ignoreCase = true)
    if (a.id == b.id) return true
    return a.type == b.type && a.name.trim().equals(b.name.trim(), ignoreCase = true) &&
        (a.year == null || b.year == null || a.year == b.year)
}

/**
 * Home Continue Watching merge.
 *
 * With Simkl connected (the default) the Simkl row is authoritative for a title: a stale Jellyfin
 * resume/next-up row on another episode can no longer keep showing the previous episode after an
 * in-app watched change. A live Jellyfin resume row only overlays progress when it is on the same
 * episode, and Jellyfin rows for titles unknown to Simkl are appended.
 */
fun mergeContinueWatching(live: List<MediaItem>, simkl: List<MediaItem>, simklWins: Boolean = true): List<MediaItem> {
    if (!simklWins) {
        if (live.isEmpty()) return simkl
        val out = live.toMutableList()
        for (entry in simkl) if (out.none { sameContinueTitle(it, entry) }) out += entry
        return out
    }
    if (simkl.isEmpty()) return live
    val out = mutableListOf<MediaItem>()
    val usedLive = mutableSetOf<Int>()
    for (entry in simkl) {
        val match = live.withIndex().firstOrNull { (_, row) -> sameContinueTitle(row, entry) }
        if (match == null) {
            out += entry
            continue
        }
        usedLive += match.index
        val row = match.value
        val sameEpisode = row.season == entry.season && row.episode == entry.episode
        val liveActive = row.positionMs > 0 && !row.nextUp
        out += if (sameEpisode && liveActive) {
            row.copy(nextUp = false, season = entry.season, episode = entry.episode)
        } else entry
    }
    live.forEachIndexed { index, row -> if (index !in usedLive) out += row }
    return out
}
