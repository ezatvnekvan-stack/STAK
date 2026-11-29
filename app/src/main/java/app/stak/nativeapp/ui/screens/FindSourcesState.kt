package app.stak.nativeapp.ui.screens

import app.stak.nativeapp.data.acquisition.SourceFilters
import app.stak.nativeapp.data.SourceRelease
import app.stak.nativeapp.data.acquisition.filteredSources
import app.stak.nativeapp.data.acquisition.seasonPackMatches
import app.stak.nativeapp.data.Episode
import app.stak.nativeapp.data.net.number

/**
 * The copy and the derived numbers of the Find Sources sheet, kept out of the composable.
 *
 * The sheet itself only streams state and draws; every sentence a user reads about releases,
 * filters, progress and empty results comes from here, so it can be tested without Compose.
 */
fun sourcesCountLabel(shown: Int, found: Int, cachedOnly: Boolean = true): String =
    listOfNotNull(
        "$shown ${if (cachedOnly) "cached" else "shown"}",
        if (found > shown) "$found found" else null
    ).joinToString(" · ")

fun sourcesEmptyTitle(filters: SourceFilters, packs: Boolean, isSeries: Boolean, showAll: Boolean, remaining: Int): String = when {
    packs && isSeries && !showAll -> "No matching season pack"
    remaining > 0 -> "No cached matches yet"
    filters.cachedOnly -> "No cached releases"
    else -> "No releases match your filters"
}

fun sourcesEmptyBody(found: Int): String = if (found > 0) {
    "$found releases were found, but none are confirmed in the TorBox cache. Turn on Show uncached in Source filters, or try a more popular release."
} else {
    "Refresh cache checks, search individual episodes, or adjust the source filters."
}

/** `Torrentio 120 · Comet 415`, capped so a search with many sources stays one line. */
fun sourcesProviderProgress(all: List<SourceRelease>, limit: Int = 6): String? =
    all.groupBy { it.addonName ?: it.indexer ?: "Sources" }
        .map { (name, rows) -> "$name ${rows.size}" }
        .take(limit)
        .joinToString(" · ")
        .ifEmpty { null }

/** The number under a resolution filter cell; the cache filter narrows it like the list does. */
fun sourcesFilterCount(all: List<SourceRelease>, cached: Set<String>, cachedOnly: Boolean, resolution: String): Int =
    all.count { it.resolution == resolution && (!cachedOnly || it.infoHash in cached) }

/** Release count behind `Show individual episodes (n)` while the sheet is in season-pack mode. */
fun sourcesHiddenEpisodes(all: List<SourceRelease>, cached: Set<String>, filters: SourceFilters, season: Int): Int =
    filteredSources(all, cached, filters, season, false, true).count { !seasonPackMatches(it.name, season) }

fun sourcesRemainingLabel(remaining: Int): String =
    "Check remaining $remaining ${if (remaining == 1) "release" else "releases"}"

fun sourcesRemainingNote(remaining: Int): String =
    "$remaining ${if (remaining == 1) "release still needs" else "releases still need"} metadata checks"

/** `SEASON PACKS` / `EPISODE` switch as one value instead of a boolean pair in the sheet. */
fun sourcesPackModeLabel(packs: Boolean): String = if (packs) "packs" else "episode"
