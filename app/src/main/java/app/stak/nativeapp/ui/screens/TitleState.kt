package app.stak.nativeapp.ui.screens

import app.stak.nativeapp.data.Episode
import app.stak.nativeapp.data.SourceRelease
import app.stak.nativeapp.data.acquisition.episodeMatches
import app.stak.nativeapp.data.acquisition.seasonPackMatches

/**
 * The decisions inside `TitleViewModel` that do not need a coroutine or a network call.
 *
 * Season/episode defaults, which releases belong to the current request, and when a cached source
 * search may be reused are the parts that break quietly, so they live here with plain JVM tests
 * (`TitleStateTest`). The view model keeps the jobs and the state flows.
 */

/** The season to open: the caller's season when the title really has it, else the first one. */
fun titleInitialSeason(preferredSeason: Int?, seasons: List<Int>): Int =
    preferredSeason?.takeIf { it in seasons } ?: seasons.firstOrNull() ?: 1

/** The episode to open: the caller's exact episode first, else the first episode of the season. */
fun titleInitialEpisode(episodes: List<Episode>, season: Int, preferred: Pair<Int, Int>?): Episode? {
    val exact = preferred?.let { (s, e) -> episodes.firstOrNull { it.season == s && it.episode == e } }
    return exact ?: episodes.firstOrNull { it.season == season }
}

/** Seasons the rating grid still has to fetch; specials (season 0) never count. */
fun titleMissingSeasons(seasons: List<Int>, loaded: Set<Int>): List<Int> =
    seasons.filter { it > 0 && it !in loaded }

/** Everything that must change before a cached source search is reused. */
fun titleSourceFingerprint(
    account: String,
    config: String,
    type: String,
    id: String,
    season: Int,
    episode: Int?,
    packs: Boolean
): String = "$account:$config:$type:$id:$season:$episode:$packs"

/** A running search belongs to an older request and must be cancelled. */
fun sourceSearchInterrupted(running: Boolean, fingerprint: String, requested: String): Boolean =
    running && fingerprint != requested

/** What the compact Jellyfin mark on the Details status bar communicates. */
enum class JellyfinLibraryState { InLibrary, NotInLibrary, Disconnected }

fun jellyfinLibraryState(available: Boolean, connected: Boolean): JellyfinLibraryState = when {
    available -> JellyfinLibraryState.InLibrary
    connected -> JellyfinLibraryState.NotInLibrary
    else -> JellyfinLibraryState.Disconnected
}

/** Screen-reader text for the icon-only Jellyfin status indicator. */
fun jellyfinLibraryDescription(state: JellyfinLibraryState): String = when (state) {
    JellyfinLibraryState.InLibrary -> "In library on Jellyfin"
    JellyfinLibraryState.NotInLibrary -> "Not in library on Jellyfin"
    JellyfinLibraryState.Disconnected -> "Jellyfin not connected. Open settings"
}

/** True when a new source search has to start (force, different request, stale result or an error). */
fun sourceRefreshDue(
    current: String,
    requested: String,
    finishedAt: Long,
    now: Long,
    force: Boolean,
    hasError: Boolean,
    freshWindowMillis: Long = 60_000
): Boolean = force || hasError || current != requested || now - finishedAt >= freshWindowMillis

/**
 * Which releases belong to the request, used to skip torrent metadata work for unrelated episodes
 * or packs. Movies always match; a pack request matches only season packs; an episode request
 * matches that episode (an unknown episode lets everything through).
 */
fun sourceMatchesRequest(type: String, packs: Boolean, season: Int, episode: Episode?): (SourceRelease) -> Boolean = { source ->
    when {
        type != "series" -> true
        packs -> seasonPackMatches(source.name, season)
        else -> {
            val selected = episode
            selected == null || episodeMatches(source.name, selected.season, selected.episode)
        }
    }
}
