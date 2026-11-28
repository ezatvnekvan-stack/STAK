package app.stak.nativeapp.ui.screens

/**
 * The decisions the Auto-add sheet shows, kept out of the composable.
 *
 * The sheet is a decision surface: a state line, a start season and a quality profile. Those three
 * have rules (what "tracked" means, which seasons are skipped, when a profile is called "Default"),
 * and they are tested in `AutoAddStateTest`.
 */
data class AutoAddStatus(
    val following: Boolean,
    val paused: Boolean,
    val label: String,
    val detail: String
) {
    val active: Boolean get() = following && !paused
}

fun autoAddStatus(following: Boolean, paused: Boolean, trackedEpisodes: Int?): AutoAddStatus {
    val label = when {
        !following -> "NOT FOLLOWING"
        paused -> "PAUSED"
        else -> "ACTIVE"
    }
    val detail = when {
        !following -> "cached releases only"
        paused -> "automatic additions paused"
        (trackedEpisodes ?: 0) > 0 -> "$trackedEpisodes episodes tracked"
        else -> "waiting for the first check"
    }
    return AutoAddStatus(following, paused, label, detail)
}

/** A follow starts at the season after everything already watched, never below the first season. */
fun autoAddStartSeason(watchedSeasons: List<Int>?): Int =
    (watchedSeasons?.maxOrNull()?.plus(1) ?: 1).coerceAtLeast(1)

/** Seasons that are deliberately skipped so an existing season is never searched again. */
fun autoAddSkippedSeasons(startSeason: Int): List<Int> =
    if (startSeason > 1) (1 until startSeason).toList() else emptyList()

fun autoAddStartSeasonNote(startSeason: Int): String =
    if (startSeason > 1) "earlier seasons skipped" else "every season"

fun autoAddProfileLabel(profileName: String, presetNames: Set<String>): String =
    if (profileName in presetNames) "Default" else profileName

fun autoAddActionLabel(following: Boolean): String = if (following) "Save changes" else "Follow series"

/** The status dot is lit while the rule exists, paused or not. */
fun autoAddIndicatorLit(status: AutoAddStatus): Boolean = status.following
