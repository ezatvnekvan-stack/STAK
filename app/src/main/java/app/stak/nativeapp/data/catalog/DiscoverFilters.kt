package app.stak.nativeapp.data.catalog

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.util.Locale

/** One removable chip in the active filter bar. */
data class ActiveFilterChip(val key: String, val label: String)

val discoverMonetizationDefault: Set<String> = setOf("flatrate", "free", "ads")
val discoverMediaTypes = listOf("all" to "All", "series" to "Series", "movie" to "Movies")
val discoverSorts = listOf(
    "popular" to "Popular",
    "top" to "Top rated",
    "newest" to "Newest",
    "oldest" to "Oldest",
    "title" to "A–Z",
)
val discoverMonetizationOptions = listOf(
    "flatrate" to "Subscription",
    "free" to "Free",
    "ads" to "Ads",
    "rent" to "Rent",
    "buy" to "Buy",
)
val discoverSeriesTypes = listOf(
    "" to "Any",
    "4" to "Scripted",
    "2" to "Mini-series",
    "0" to "Documentary",
    "3" to "Reality",
    "5" to "Talk show",
    "1" to "News",
)
val discoverSeriesStatus = listOf(
    "" to "Any",
    "0" to "Returning",
    "2" to "In production",
    "3" to "Ended",
    "4" to "Canceled",
    "1" to "Planned",
)
val discoverImdbMinimums = listOf(
    "" to "Any",
    "6" to "6+",
    "6.5" to "6.5+",
    "7" to "7+",
    "7.5" to "7.5+",
    "8" to "8+",
    "8.5" to "8.5+",
    "9" to "9+",
)
val discoverTmdbMinimums = listOf("" to "Any", "6" to "6+", "7" to "7+", "8" to "8+", "9" to "9+")
val discoverVotesMinimums = listOf(
    "" to "Any",
    "50" to "50+",
    "100" to "100+",
    "250" to "250+",
    "500" to "500+",
    "1000" to "1000+",
)
val discoverEpisodeMinimums = listOf(
    "" to "Any",
    "6" to "6+",
    "20" to "20+",
    "50" to "50+",
    "100" to "100+",
)
val discoverEpisodeRuntimes = listOf(
    "" to "Any",
    "≤30" to "≤ 30 min",
    "30-60" to "30–60 min",
    "60+" to "60+ min",
)
val discoverMovieRuntimes = listOf(
    "" to "Any",
    "≤90" to "≤ 90 min",
    "90-120" to "90–120 min",
    "120-150" to "120–150 min",
    "150+" to "150+ min",
)
val discoverDecades = listOf(
    "" to "Any",
    "2020" to "2020s",
    "2010" to "2010s",
    "2000" to "2000s",
    "1990" to "1990s",
    "1980" to "1980s",
    "1970" to "1970s",
    "1900" to "≤ 1979",
)

/**
 * The detailed Discover filter model. Everything the TMDb discover endpoints
 * support (plus IMDb/series checks that run on the enriched page) is here.
 */
data class DiscoverFilters(
    val type: String = "all",
    val services: Set<String> = emptySet(),
    val monetization: Set<String> = discoverMonetizationDefault,
    val genres: Set<String> = emptySet(),
    val genreMatchAll: Boolean = false,
    val yearFrom: String = "",
    val yearTo: String = "",
    val releasedOnly: Boolean = true,
    val tmdbMin: String = "",
    val imdbMin: String = "",
    val votesMin: String = "",
    val seriesType: String = "",
    val status: String = "",
    val seasonsMin: String = "",
    val seasonsMax: String = "",
    val episodesMin: String = "",
    val runtimeMin: String = "",
    val runtimeMax: String = "",
    val language: String = "",
    val country: String = "",
    val certification: String = "",
    val tvRating: String = "",
    val hideWatched: Boolean = false,
    val hideLibrary: Boolean = false,
    val hideWatchlist: Boolean = false,
    val sort: String = "popular",
) {
    fun validationError(): String? {
        if (type !in discoverMediaTypes.map { it.first }) return "Choose a valid media type."
        if (discoverSorts.none { it.first == sort }) return "Choose a valid sort order."
        if (monetization.isEmpty() || monetization.any { id -> discoverMonetizationOptions.none { it.first == id } }) return "Choose at least one availability type."
        val years = listOf(yearFrom, yearTo).filter { it.isNotBlank() }
        if (years.any { !it.matches(Regex("\\d{4}")) || it.toInt() !in 1880..2100 }) return "Use years between 1880 and 2100."
        if (yearFrom.isNotBlank() && yearTo.isNotBlank() && yearFrom.toInt() > yearTo.toInt()) return "Choose a start year before the end year."
        if (tmdbMin !in discoverTmdbMinimums.map { it.first }) return "Choose a valid TMDb score."
        if (imdbMin !in discoverImdbMinimums.map { it.first }) return "Choose a valid IMDb rating."
        if (votesMin !in discoverVotesMinimums.map { it.first }) return "Choose a valid vote count."
        if (seriesType !in discoverSeriesTypes.map { it.first }) return "Choose a valid series type."
        if (status !in discoverSeriesStatus.map { it.first }) return "Choose a valid series status."
        if (seasonsMin.isNotBlank() && seasonsMin.toIntOrNull()?.let { it in 0..60 } != true) return "Use between 0 and 60 seasons."
        if (seasonsMax.isNotBlank() && seasonsMax.toIntOrNull()?.let { it in 0..60 } != true) return "Use between 0 and 60 seasons."
        if (seasonsMin.isNotBlank() && seasonsMax.isNotBlank() && seasonsMin.toInt() > seasonsMax.toInt()) return "Choose a start season before the end season."
        if (episodesMin !in discoverEpisodeMinimums.map { it.first }) return "Choose a valid episode minimum."
        if (runtimeMin.isNotBlank() && runtimeMin.toIntOrNull()?.let { it in 1..600 } != true) return "Use runtimes between 1 and 600 minutes."
        if (runtimeMax.isNotBlank() && runtimeMax.toIntOrNull()?.let { it in 1..600 } != true) return "Use runtimes between 1 and 600 minutes."
        if (runtimeMin.isNotBlank() && runtimeMax.isNotBlank() && runtimeMin.toInt() > runtimeMax.toInt()) return "Choose a start runtime before the end runtime."
        if (language.isNotBlank() && !language.matches(Regex("[a-z]{2}"))) return "Choose a valid two-letter language code."
        if (country.isNotBlank() && !country.matches(Regex("[A-Z]{2}"))) return "Choose a valid two-letter country code."
        if (services.any { !it.matches(Regex("\\d+")) }) return "Choose valid streaming services."
        if (genres.size > 12) return "Choose at most 12 genres."
        return null
    }

    fun isDefault(): Boolean = this == DiscoverFilters()

    fun activeChips(providers: List<DiscoveryOption>): List<ActiveFilterChip> = buildList {
        if (services.isNotEmpty()) {
            val names = services.mapNotNull { id -> providers.firstOrNull { it.id == id }?.name }.distinct()
            val label = when {
                names.isEmpty() -> "${services.size} SERVICES"
                names.size <= 3 -> names.joinToString(" · ")
                else -> names.take(3).joinToString(" · ") + " +${names.size - 3}"
            }
            add(ActiveFilterChip("services", label))
        }
        if (monetization != discoverMonetizationDefault) {
            add(ActiveFilterChip("monetization", monetization.sorted().joinToString(" · ") { id -> discoverMonetizationOptions.firstOrNull { it.first == id }?.second ?: id }))
        }
        if (genres.isNotEmpty()) {
            val names = genres.sorted().joinToString(" · ")
            add(ActiveFilterChip("genres", if (genreMatchAll) "ALL: $names" else names))
        }
        if (yearFrom.isNotBlank() || yearTo.isNotBlank()) {
            add(ActiveFilterChip("year", when {
                yearFrom.isNotBlank() && yearTo.isNotBlank() -> "$yearFrom–$yearTo"
                yearFrom.isNotBlank() -> "$yearFrom–"
                else -> "–$yearTo"
            }))
        }
        if (!releasedOnly) add(ActiveFilterChip("releasedOnly", "INCLUDES UPCOMING"))
        if (tmdbMin.isNotBlank()) add(ActiveFilterChip("tmdb", "TMDB $tmdbMin+"))
        if (imdbMin.isNotBlank()) add(ActiveFilterChip("imdb", "IMDB $imdbMin+"))
        if (votesMin.isNotBlank()) add(ActiveFilterChip("votes", "$votesMin+ VOTES"))
        if (seriesType.isNotBlank()) add(ActiveFilterChip("stype", discoverSeriesTypes.firstOrNull { it.first == seriesType }?.second ?: "TYPE"))
        if (status.isNotBlank()) add(ActiveFilterChip("status", discoverSeriesStatus.firstOrNull { it.first == status }?.second?.uppercase(Locale.ENGLISH) ?: "STATUS"))
        if (seasonsMin.isNotBlank() || seasonsMax.isNotBlank()) {
            add(ActiveFilterChip("seasons", when {
                seasonsMin.isNotBlank() && seasonsMax.isNotBlank() && seasonsMin == seasonsMax -> "$seasonsMin SEASON" + if (seasonsMin == "1") "" else "S"
                seasonsMin.isNotBlank() && seasonsMax.isNotBlank() -> "$seasonsMin–$seasonsMax SEASONS"
                seasonsMin.isNotBlank() -> "$seasonsMin+ SEASONS"
                else -> "≤$seasonsMax SEASONS"
            }))
        }
        if (episodesMin.isNotBlank()) add(ActiveFilterChip("episodes", "$episodesMin+ EPISODES"))
        if (runtimeMin.isNotBlank() || runtimeMax.isNotBlank()) {
            add(ActiveFilterChip("runtime", when {
                runtimeMin.isNotBlank() && runtimeMax.isNotBlank() -> "$runtimeMin–$runtimeMax MIN"
                runtimeMin.isNotBlank() -> "$runtimeMin+ MIN"
                else -> "≤$runtimeMax MIN"
            }))
        }
        if (language.isNotBlank()) add(ActiveFilterChip("language", Locale(language).getDisplayLanguage(Locale.ENGLISH).uppercase(Locale.ENGLISH)))
        if (country.isNotBlank()) add(ActiveFilterChip("country", Locale("", country).getDisplayCountry(Locale.ENGLISH).uppercase(Locale.ENGLISH)))
        if (certification.isNotBlank()) add(ActiveFilterChip("cert", "RATED $certification"))
        if (tvRating.isNotBlank()) add(ActiveFilterChip("tvRating", "RATED $tvRating"))
        if (hideWatched) add(ActiveFilterChip("hideWatched", "HIDE WATCHED"))
        if (hideLibrary) add(ActiveFilterChip("hideLibrary", "HIDE LIBRARY"))
        if (hideWatchlist) add(ActiveFilterChip("hideWatchlist", "HIDE WATCHLIST"))
    }

    fun activeCount(): Int = activeChips(emptyList()).size

    fun without(key: String): DiscoverFilters = when (key) {
        "services" -> copy(services = emptySet())
        "monetization" -> copy(monetization = discoverMonetizationDefault)
        "genres" -> copy(genres = emptySet(), genreMatchAll = false)
        "year" -> copy(yearFrom = "", yearTo = "")
        "releasedOnly" -> copy(releasedOnly = true)
        "tmdb" -> copy(tmdbMin = "")
        "imdb" -> copy(imdbMin = "")
        "votes" -> copy(votesMin = "")
        "stype" -> copy(seriesType = "")
        "status" -> copy(status = "")
        "seasons" -> copy(seasonsMin = "", seasonsMax = "")
        "episodes" -> copy(episodesMin = "")
        "runtime" -> copy(runtimeMin = "", runtimeMax = "")
        "language" -> copy(language = "")
        "country" -> copy(country = "")
        "cert" -> copy(certification = "")
        "tvRating" -> copy(tvRating = "")
        "hideWatched" -> copy(hideWatched = false)
        "hideLibrary" -> copy(hideLibrary = false)
        "hideWatchlist" -> copy(hideWatchlist = false)
        else -> this
    }
}

/** Tolerant JSON codec; corrupt or invalid stored filters fall back to defaults. */
object DiscoverFiltersCodec {
    private fun JsonObject.strings(key: String): Set<String> {
        val array = get(key)?.takeIf { it.isJsonArray }?.asJsonArray ?: return emptySet()
        return array.mapNotNull { element -> element.takeIf { it.isJsonPrimitive }?.asString }.toSet()
    }

    private fun JsonObject.textOr(key: String, fallback: String): String =
        get(key)?.takeIf { it.isJsonPrimitive }?.asString ?: fallback

    private fun JsonObject.boolOr(key: String, fallback: Boolean): Boolean =
        get(key)?.takeIf { it.isJsonPrimitive }?.asBoolean ?: fallback

    fun encode(filters: DiscoverFilters): String {
        val obj = JsonObject()
        obj.addProperty("type", filters.type)
        obj.add("services", JsonArray().apply { filters.services.sorted().forEach { add(it) } })
        obj.add("monetization", JsonArray().apply { filters.monetization.sorted().forEach { add(it) } })
        obj.add("genres", JsonArray().apply { filters.genres.sorted().forEach { add(it) } })
        obj.addProperty("genreMatchAll", filters.genreMatchAll)
        obj.addProperty("yearFrom", filters.yearFrom)
        obj.addProperty("yearTo", filters.yearTo)
        obj.addProperty("releasedOnly", filters.releasedOnly)
        obj.addProperty("tmdbMin", filters.tmdbMin)
        obj.addProperty("imdbMin", filters.imdbMin)
        obj.addProperty("votesMin", filters.votesMin)
        obj.addProperty("seriesType", filters.seriesType)
        obj.addProperty("status", filters.status)
        obj.addProperty("seasonsMin", filters.seasonsMin)
        obj.addProperty("seasonsMax", filters.seasonsMax)
        obj.addProperty("episodesMin", filters.episodesMin)
        obj.addProperty("runtimeMin", filters.runtimeMin)
        obj.addProperty("runtimeMax", filters.runtimeMax)
        obj.addProperty("language", filters.language)
        obj.addProperty("country", filters.country)
        obj.addProperty("certification", filters.certification)
        obj.addProperty("tvRating", filters.tvRating)
        obj.addProperty("hideWatched", filters.hideWatched)
        obj.addProperty("hideLibrary", filters.hideLibrary)
        obj.addProperty("hideWatchlist", filters.hideWatchlist)
        obj.addProperty("sort", filters.sort)
        return obj.toString()
    }

    fun decode(raw: String?): DiscoverFilters {
        if (raw.isNullOrBlank()) return DiscoverFilters()
        return try {
            val obj = JsonParser.parseString(raw).asJsonObject
            val defaults = DiscoverFilters()
            val filters = DiscoverFilters(
                type = obj.textOr("type", defaults.type),
                services = obj.strings("services"),
                monetization = obj.strings("monetization").ifEmpty { defaults.monetization },
                genres = obj.strings("genres"),
                genreMatchAll = obj.boolOr("genreMatchAll", defaults.genreMatchAll),
                yearFrom = obj.textOr("yearFrom", defaults.yearFrom),
                yearTo = obj.textOr("yearTo", defaults.yearTo),
                releasedOnly = obj.boolOr("releasedOnly", defaults.releasedOnly),
                tmdbMin = obj.textOr("tmdbMin", defaults.tmdbMin),
                imdbMin = obj.textOr("imdbMin", defaults.imdbMin),
                votesMin = obj.textOr("votesMin", defaults.votesMin),
                seriesType = obj.textOr("seriesType", defaults.seriesType),
                status = obj.textOr("status", defaults.status),
                seasonsMin = obj.textOr("seasonsMin", defaults.seasonsMin),
                seasonsMax = obj.textOr("seasonsMax", defaults.seasonsMax),
                episodesMin = obj.textOr("episodesMin", defaults.episodesMin),
                runtimeMin = obj.textOr("runtimeMin", defaults.runtimeMin),
                runtimeMax = obj.textOr("runtimeMax", defaults.runtimeMax),
                language = obj.textOr("language", defaults.language),
                country = obj.textOr("country", defaults.country),
                certification = obj.textOr("certification", defaults.certification),
                tvRating = obj.textOr("tvRating", defaults.tvRating),
                hideWatched = obj.boolOr("hideWatched", defaults.hideWatched),
                hideLibrary = obj.boolOr("hideLibrary", defaults.hideLibrary),
                hideWatchlist = obj.boolOr("hideWatchlist", defaults.hideWatchlist),
                sort = obj.textOr("sort", defaults.sort),
            )
            if (filters.validationError() != null) defaults else filters
        } catch (_: Exception) {
            DiscoverFilters()
        }
    }
}
