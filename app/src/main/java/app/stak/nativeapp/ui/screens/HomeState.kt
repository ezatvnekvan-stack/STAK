package app.stak.nativeapp.ui.screens

import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.catalog.ContinueInfo
import app.stak.nativeapp.data.catalog.ReleaseEvent
import app.stak.nativeapp.data.catalog.parseRuntimeMinutes
import app.stak.nativeapp.data.library.NowPlayingProgress
import java.util.Locale
import kotlin.math.roundToInt

/**
 * The Home screen's two small state machines, kept out of the lazy list.
 *
 * `Up next` has four faces (connect, placeholder, rail, nothing) and every shelf row is one of three
 * slots (skeleton, shelf, hidden). The rules are easy to break while editing layout code, so they
 * live here with `HomeStateTest`.
 */
enum class HomeContinueState { Disconnected, Placeholder, Content, Empty }

fun homeContinueState(
    hasItems: Boolean,
    jellyfinConnected: Boolean,
    loading: Boolean,
    hasError: Boolean
): HomeContinueState = when {
    hasItems -> HomeContinueState.Content
    !jellyfinConnected -> HomeContinueState.Disconnected
    loading || !hasError -> HomeContinueState.Placeholder
    else -> HomeContinueState.Empty
}

fun homeContinueText(loading: Boolean): String =
    if (loading) "Loading from Jellyfin…" else "Nothing to resume in Jellyfin."

enum class HomeShelfSlot { Skeleton, Shelf, Hidden }

/**
 * A row is a skeleton only while its first load runs, a shelf when it has content or an error worth
 * retrying, and hidden otherwise. Trakt rows stay hidden until Trakt is configured.
 */
fun homeShelfSlot(
    loading: Boolean,
    hasItems: Boolean,
    hasError: Boolean,
    provider: String?,
    hasTrakt: Boolean
): HomeShelfSlot = when {
    loading && !hasItems && !hasError -> HomeShelfSlot.Skeleton
    (hasTrakt || provider != "Trakt") && (hasItems || hasError) -> HomeShelfSlot.Shelf
    else -> HomeShelfSlot.Hidden
}

/**
 * The hero pool: every whole title from the library, never episodes, and never a title the
 * Continue rail already shows. The seed keeps the order stable across rotation while a library
 * change can still reshuffle it. The whole pool is returned: the hero pages the entire library.
 * Pure so `HomeStateTest` can pin the rules.
 */
fun homeHeroBase(
    library: List<MediaItem>,
    continueWatching: List<MediaItem>,
    seed: Int,
    limit: Int = Int.MAX_VALUE
): List<MediaItem> {
    val continueKeys = continueWatching.mapTo(mutableSetOf()) { it.mediaKey }
    val continueSeries = continueWatching.mapNotNullTo(mutableSetOf()) { it.jellyfinSeriesId }
    val titles = library.filter { it.jellyfinSeriesId == null }
    val pool = titles.filterNot { it.mediaKey in continueKeys || it.jellyfinId in continueSeries }
    val source = when {
        pool.isNotEmpty() -> pool
        titles.isNotEmpty() -> titles
        else -> library
    }
    return source.distinctBy { it.mediaKey }
        .shuffled(kotlin.random.Random(seed))
        .take(limit.coerceAtLeast(1))
}

fun continueStatus(item: MediaItem): String = if (item.nextUp) "NEXT UP" else "IN PROGRESS"

/** S02 E04, or null when the item does not carry an episode identity. */
fun continueCode(item: MediaItem): String? {
    if (!item.isSeries) return null
    val season = item.season ?: return null
    val episode = item.episode ?: return null
    return String.format(java.util.Locale.ENGLISH, "S%02d E%02d", season, episode)
}

/** 32 min left / 1h 12m left; next-up items show their runtime instead of time left. */
fun continueTime(minutes: Int, left: Boolean): String {
    val suffix = if (left) " left" else ""
    return if (minutes >= 60) {
        val hours = minutes / 60
        val rest = minutes % 60
        if (rest == 0) "${hours}h$suffix" else "${hours}h ${rest}m$suffix"
    } else "$minutes min$suffix"
}

/** "32 min left · total runtime", using live playback while it is playing and metadata otherwise. */
fun continueMeta(item: MediaItem, live: NowPlayingProgress? = null, info: ContinueInfo? = null): String {
    val code = continueCode(item)
    val runtimeMinutes = info?.runtimeMinutes ?: parseRuntimeMinutes(item.runtime)
    val time: String? = when {
        live != null && live.durationMs > 0 -> {
            val total = continueTime((live.durationMs / 60_000L).toInt().coerceAtLeast(1), left = false)
            val leftMinutes = (((live.durationMs - live.positionMs).coerceAtLeast(0L) + 59_999L) / 60_000L).toInt()
            "$total · ${continueTime(leftMinutes, left = true)}"
        }
        runtimeMinutes != null && runtimeMinutes > 0 -> {
            val total = continueTime(runtimeMinutes, left = false)
            if (item.nextUp) total else {
                val left = (runtimeMinutes * (1f - item.progress.coerceIn(0f, 1f))).roundToInt().coerceAtLeast(1)
                "$total · ${continueTime(left, left = true)}"
            }
        }
        item.durationMs <= 0L -> null
        item.nextUp -> continueTime((item.durationMs / 60_000L).toInt(), left = false)
        else -> {
            val left = ((item.durationMs - item.positionMs).coerceAtLeast(0L) + 59_999L) / 60_000L
            continueTime(left.toInt(), left = true)
        }
    }
    return listOfNotNull(code, time).joinToString(" · ")
}

/** The caption title line: movie title, or series title with the episode name. */
fun continueTitleLine(item: MediaItem, info: ContinueInfo? = null): String {
    if (!item.isSeries) return item.name
    val episode = info?.episodeTitle ?: continueEpisodeTitle(item) ?: return item.name
    return "${item.name} · $episode"
}

/** "NEXT · S02 E05" when the rail actually carries the next episode; never episode + 1. */
fun continueNextLine(next: MediaItem?): String? =
    next?.let(::continueCode)?.let { "NEXT · $it" }

/**
 * The episode name under the caption. Jellyfin puts it in `releaseInfo` as "S01 E01 · Name";
 * unnamed placeholders ("Episode 1") and a name equal to the series are dropped.
 */
fun continueEpisodeTitle(item: MediaItem): String? {
    val raw = item.releaseInfo?.trim().orEmpty()
    val title = raw.substringAfter(" · ", missingDelimiterValue = "").trim()
    if (title.isBlank()) return null
    if (title.matches(Regex("(?i)^episode(\\s+\\d+)?$"))) return null
    if (title.equals(item.name, ignoreCase = true)) return null
    return title
}

private fun continueSeriesKey(item: MediaItem): String =
    item.jellyfinSeriesId ?: item.jellyfinId ?: item.mediaKey

/**
 * One card per series: a started episode wins over its next-up sibling, and the later play wins a
 * tie. Movies stay per media key. Pure so the rail does not show the same show twice.
 */
fun continueCards(items: List<MediaItem>): List<MediaItem> {
    val cards = LinkedHashMap<String, MediaItem>()
    for (item in items) {
        val key = continueSeriesKey(item)
        val current = cards[key]
        if (current == null ||
            (current.nextUp && !item.nextUp) ||
            (current.nextUp == item.nextUp && item.lastPlayedAt > current.lastPlayedAt)
        ) {
            cards[key] = item
        }
    }
    return cards.values.toList()
}

/** The next-up sibling for the same series, used only for the NEXT line under a started card. */
fun nextEpisodeFor(item: MediaItem, all: List<MediaItem>): MediaItem? {
    if (item.nextUp) return null
    val key = continueSeriesKey(item)
    return all.firstOrNull {
        it.nextUp && it.mediaKey != item.mediaKey && continueSeriesKey(it) == key &&
            (it.season != item.season || it.episode != item.episode)
    }
}

/**
 * One Coming Up row per Auto-add title: the next dated event when one exists, otherwise an
 * undated row so the Home set matches the Auto-add set. Sorted by date, undated last.
 */
data class ComingItem(val media: MediaItem, val event: ReleaseEvent?, val date: java.time.LocalDate?)

fun comingItems(titles: List<MediaItem>, events: List<ReleaseEvent>): List<ComingItem> {
    val next = events.groupBy { it.media.mediaKey }
        .mapValues { (_, list) -> list.minByOrNull { it.date } }
    return titles.distinctBy { it.mediaKey }
        .map { title ->
            next[title.mediaKey]?.let { ComingItem(it.media, it, it.date) }
                ?: ComingItem(title, null, null)
        }
        .sortedWith(compareBy<ComingItem>({ it.date == null }, { it.date ?: java.time.LocalDate.MAX }, { it.media.name }))
}

/** The row's first line: a real episode title, or the kind label when the provider has no name. */
fun comingLabel(item: ComingItem): String {
    if (item.media.isSeries) {
        val title = item.event?.title?.trim().orEmpty()
            .takeIf { it.isNotBlank() }
            ?.takeUnless {
                it.matches(Regex("(?i)^episode(\\s+\\d+)?$")) || it.equals(item.media.name, ignoreCase = true)
            }
        return title ?: "NEXT EPISODE"
    }
    val label = item.event?.releaseLabel?.trim().orEmpty()
    return label.substringAfter(" · ", missingDelimiterValue = label).ifBlank { "RELEASE" }
}

/** The row's second line: the episode code, or the movie's year and runtime; never a date. */
fun comingSpec(item: ComingItem): String {
    if (item.media.isSeries) {
        val season = item.event?.season
        val episode = item.event?.episode
        return if (season != null && episode != null) {
            String.format(Locale.ENGLISH, "S%02d E%02d", season, episode)
        } else "TBA"
    }
    return listOfNotNull(item.media.year, item.media.runtime).joinToString(" · ").ifBlank { "TBA" }
}
