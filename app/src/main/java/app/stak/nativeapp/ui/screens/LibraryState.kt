package app.stak.nativeapp.ui.screens

import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.library.TorviaLibrary

/**
 * The copy and the small rules of the Library screen, kept out of the grid.
 *
 * Everything here is decided from plain values (counts, the selected item, the sync state), so the
 * Library list keeps only layout, and `LibraryStateTest` can pin the wording.
 */
data class LibraryEmptyState(val title: String, val summary: String, val action: String?)

fun libraryEmptyState(rawIsEmpty: Boolean): LibraryEmptyState = if (rawIsEmpty) {
    LibraryEmptyState("Nothing here yet", "Jellyfin returned an empty library.", null)
} else {
    LibraryEmptyState("No matching titles", "Try another search or clear the filters.", "Clear filters")
}

/** `12 titles`, or `12 titles · loading` while a refresh is in flight and a total is known. */
fun libraryCountLabel(shown: Int, loading: Boolean, total: Int?): String =
    if (loading && total != null) "$shown titles · loading" else "$shown titles"

/** 0..100, safe for NaN and out-of-range progress coming from Jellyfin. */
fun watchedPercent(progress: Float): Int = when {
    progress.isNaN() -> 0
    progress <= 0f -> 0
    progress >= 1f -> 100
    else -> (progress * 100).toInt()
}

/** The two meta lines of a library row: year/type, then the watched state. */
fun libraryRowMeta(item: MediaItem): List<String> {
    val facts = listOfNotNull(item.year, if (item.isSeries) "Series" else "Movie").joinToString(" · ")
    val state = when {
        item.watched -> "Watched"
        item.progress > 0f -> "${watchedPercent(item.progress)}% watched"
        else -> null
    }
    return listOfNotNull(facts.ifBlank { null }, state)
}

fun libraryVersionsLabel(count: Int): String = "$count VERSIONS"

/** The shared Torvia sync state shown by the Library header. */
internal fun jellyfinSyncState(state: TorviaLibrary.SyncState): JellyfinSyncState = when (state) {
    TorviaLibrary.SyncState.Syncing -> JellyfinSyncState.Syncing
    TorviaLibrary.SyncState.Done -> JellyfinSyncState.Done
    TorviaLibrary.SyncState.Failed -> JellyfinSyncState.Failed
    else -> JellyfinSyncState.Idle
}
