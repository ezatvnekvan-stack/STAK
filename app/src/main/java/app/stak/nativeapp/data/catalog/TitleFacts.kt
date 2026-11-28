package app.stak.nativeapp.data.catalog
import java.util.Locale

/**
 * The single line under the title: year, runtime (or the season count) and the
 * age rating, separated by " · ". Blanks are dropped, so a missing value never
 * leaves a dangling separator, and the rating is uppercased once here instead of
 * each caller doing its own decoration.
 */
fun titleFactsLine(year: String?, runtimeOrSeasons: String?, certification: String?): String =
    listOfNotNull(
        year?.trim()?.takeIf { it.isNotEmpty() },
        runtimeOrSeasons?.trim()?.takeIf { it.isNotEmpty() },
        certification?.trim()?.takeIf { it.isNotEmpty() }?.uppercase(Locale.ROOT)
    ).joinToString(" · ")
