package app.stak.nativeapp.data.catalog
import java.util.Locale

/**
 * The single line under the title: year, runtime (or the season count) and the
 * age rating, separated by " · ". Blanks are dropped, so a missing value never
 * leaves a dangling separator, and the rating is uppercased once here instead of
 * each caller doing its own decoration.
 */
fun titleFactsLine(year: String?, runtimeOrSeasons: String?, certification: String?, status: String? = null): String =
    listOfNotNull(
        year?.trim()?.takeIf { it.isNotEmpty() },
        runtimeOrSeasons?.trim()?.takeIf { it.isNotEmpty() },
        certification?.trim()?.takeIf { it.isNotEmpty() }?.uppercase(Locale.ROOT),
        status?.trim()?.takeIf { it.isNotEmpty() }
    ).joinToString(" · ")

/**
 * TMDb reports a series as "Returning Series" / "Ended" / "Canceled" plus a type such as
 * "Miniseries". The facts line only has room for one short word, and a limited series reads
 * better as "Limited" than as "Ended".
 */
fun titleStatusLabel(status: String?, type: String?, isSeries: Boolean): String? {
    val kind = type?.trim()?.lowercase(Locale.ROOT)
    if (isSeries && (kind == "miniseries" || kind == "limited series")) return "Limited"
    val value = status?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return when (value.lowercase(Locale.ROOT)) {
        "returning series", "returning" -> "Returning"
        "ended" -> "Ended"
        "canceled", "cancelled" -> "Canceled"
        "in production" -> "In production"
        "post production" -> "Post production"
        "planned" -> "Planned"
        "pilot" -> "Pilot"
        "rumored" -> "Rumored"
        // A released film says nothing new next to its year and runtime.
        "released" -> if (isSeries) "Ended" else null
        else -> value
    }
}
