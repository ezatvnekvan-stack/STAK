package app.stak.nativeapp.ui.screens

import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.catalog.ReleaseEvent
import java.time.LocalDate

/**
 * The decisions behind the HOME WALL, kept out of the composable.
 *
 * The wall is a single grid of library tiles with two full-width inserts. Its order has to feel
 * curated while staying deterministic, the captions must never show an unknown value, and the empty
 * states have to be real layouts - so all of it is pure and tested in `HomeWallStateTest`.
 */

sealed interface WallCell {
    data class Continue(val item: MediaItem) : WallCell
    data class Poster(val item: MediaItem) : WallCell
    data class Coming(val event: ReleaseEvent) : WallCell
    data object Add : WallCell
    data object End : WallCell
    data object Skeleton : WallCell

    val isFullWidth: Boolean
        get() = this is Continue || this is Coming || this is Add || this is End || this is Skeleton
}

const val WALL_FRESH_DAYS = 14
private const val DAY_MILLIS = 86_400_000L

/** Fresh first, then unwatched by last played, then watched by last played. Deterministic. */
fun wallOrder(items: List<MediaItem>, now: Long = System.currentTimeMillis(), freshDays: Int = WALL_FRESH_DAYS): List<MediaItem> {
    fun fresh(item: MediaItem) = freshDays > 0 && item.addedAt > 0 && now - item.addedAt <= freshDays * DAY_MILLIS
    val freshItems = items.filter(::fresh).sortedWith(compareByDescending<MediaItem> { it.addedAt }.thenBy { it.mediaKey })
    val rest = items.filterNot(::fresh)
    val unwatched = rest.filter { !it.watched }
        .sortedWith(compareByDescending<MediaItem> { it.lastPlayedAt }.thenByDescending { it.addedAt }.thenBy { it.mediaKey })
    val watched = rest.filter { it.watched }
        .sortedWith(compareByDescending<MediaItem> { it.lastPlayedAt }.thenBy { it.mediaKey })
    return freshItems + unwatched + watched
}

/**
 * The wall in reading order: optional continue insert, tiles with the Coming band after the third row
 * (ninth tile), and a closing row. An empty library gets one Add tile instead of a grid.
 */
fun wallCells(
    items: List<MediaItem>,
    continueItem: MediaItem?,
    coming: ReleaseEvent?,
    now: Long = System.currentTimeMillis()
): List<WallCell> {
    val cells = mutableListOf<WallCell>()
    if (continueItem != null) cells += WallCell.Continue(continueItem)
    val ordered = wallOrder(items, now)
    if (ordered.isEmpty()) {
        cells += WallCell.Add
        return cells
    }
    var placedComing = false
    ordered.forEachIndexed { index, item ->
        cells += WallCell.Poster(item)
        if (coming != null && !placedComing && (index == 8 || index == ordered.lastIndex)) {
            cells += WallCell.Coming(coming)
            placedComing = true
        }
    }
    cells += WallCell.End
    return cells
}

/** One line of facts under a tile title: the year, then the season or the quality. Max two parts. */
fun wallMeta(item: MediaItem): String {
    val quality = wallQuality(item)
    val second = if (item.isSeries) item.season?.let { "S${it.toString().padStart(2, '0')}" } ?: quality else quality
    return listOfNotNull(item.year?.takeIf { it.isNotBlank() }, second).distinct().joinToString(" · ")
}

/** Only facts we are sure of: a video height we know, nothing guessed. */
fun wallQuality(item: MediaItem): String? = when (val height = item.jellyfinVideoHeight ?: 0) {
    in 1800..Int.MAX_VALUE -> "4K"
    in 1000..1799 -> "1080p"
    else -> null
}

/** The corner stamp: a resolution only, and only when it is known. */
fun wallStamp(item: MediaItem): String? = when (val height = item.jellyfinVideoHeight ?: 0) {
    in 1800..Int.MAX_VALUE -> "4K"
    in 1000..1799 -> "1080P"
    else -> null
}

/** The opening line of the wall: a real count, never a placeholder. */
fun wallCountLine(count: Int): String = when (count) {
    0 -> "ÜRES KÖNYVTÁR"
    1 -> "1 CÍM · KÖNYVTÁR"
    else -> "$count CÍM · KÖNYVTÁR"
}

/** Only two values exist; anything unknown falls back to the wall. */
fun parseHomeStyle(raw: String?): String = if (raw == "classic") "classic" else "wall"

/** The Coming band's date block: weekday above, day number large, month below. */
fun comingDateParts(date: LocalDate): Triple<String, String, String> {
    val weekday = when (date.dayOfWeek.value) {
        1 -> "HÉ"; 2 -> "KE"; 3 -> "SZE"; 4 -> "CS"; 5 -> "PÉ"; 6 -> "SZO"; else -> "VA"
    }
    val month = when (date.monthValue) {
        1 -> "JAN"; 2 -> "FEB"; 3 -> "MÁR"; 4 -> "ÁPR"; 5 -> "MÁJ"; 6 -> "JÚN"
        7 -> "JÚL"; 8 -> "AUG"; 9 -> "SZE"; 10 -> "OKT"; 11 -> "NOV"; else -> "DEC"
    }
    return Triple(weekday, date.dayOfMonth.toString(), month)
}
