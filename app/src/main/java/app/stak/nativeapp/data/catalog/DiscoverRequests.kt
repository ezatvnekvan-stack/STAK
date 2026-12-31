package app.stak.nativeapp.data.catalog

import app.stak.nativeapp.data.MediaItem
import java.time.LocalDate

data class DiscoverRequestPlan(
    val type: String,
    val path: String,
    val params: Map<String, String>,
    val empty: Boolean = false,
)

data class DiscoverPageResult(
    val items: List<MediaItem>,
    val totalPages: Int,
)

/** Extra information TMDb only exposes on the title detail endpoint. */
data class DiscoverTitleMeta(
    val imdbId: String? = null,
    val imdbRating: Double? = null,
    val seasons: Int? = null,
    val episodes: Int? = null,
    val contentRating: String? = null,
)

data class KnownTitles(
    val watched: Set<String> = emptySet(),
    val library: Set<String> = emptySet(),
    val watchlist: Set<String> = emptySet(),
)

/** A page source so the browse controller can be unit tested without a network. */
interface DiscoverPageSource {
    suspend fun discoverPage(type: String, filters: DiscoverFilters, region: String, page: Int, known: KnownTitles): DiscoverPageResult
    suspend fun services(region: String): List<DiscoveryOption>
    suspend fun regions(): List<DiscoveryOption>
    suspend fun genres(): Pair<List<DiscoveryOption>, List<DiscoveryOption>>
    suspend fun certifications(type: String, region: String): List<String>
}

/** True when any active filter needs title details beyond the discover row. */
fun needsEnrichment(type: String, filters: DiscoverFilters): Boolean =
    filters.imdbMin.isNotBlank() ||
        (type == "series" && (filters.seasonsMin.isNotBlank() || filters.seasonsMax.isNotBlank() || filters.episodesMin.isNotBlank() || filters.tvRating.isNotBlank()))

/**
 * Builds the TMDb `/discover/{tv|movie}` request for one media type. Genre
 * names are resolved through [genreIdsByName] (the TMDb genre id differs
 * between movies and series).
 */
fun buildDiscoverRequest(
    type: String,
    filters: DiscoverFilters,
    region: String,
    genreIdsByName: Map<String, String>,
    page: Int,
    today: LocalDate = LocalDate.now(),
): DiscoverRequestPlan {
    require(type == "series" || type == "movie") { "Choose movies or series." }
    require(region.matches(Regex("[A-Z]{2}"))) { "Choose a valid region." }
    filters.validationError()?.let { throw IllegalArgumentException(it) }
    val kind = if (type == "series") "tv" else "movie"
    val date = if (kind == "tv") "first_air_date" else "primary_release_date"
    val sortBy = when (filters.sort) {
        "top" -> "vote_average.desc"
        "newest" -> "$date.desc"
        "oldest" -> "$date.asc"
        "title" -> if (kind == "tv") "original_name.asc" else "original_title.asc"
        else -> "popularity.desc"
    }
    val params = mutableMapOf(
        "page" to page.coerceIn(1, 500).toString(),
        "include_adult" to "false",
        "watch_region" to region,
        "sort_by" to sortBy,
    )
    if (filters.services.isNotEmpty()) {
        params["with_watch_providers"] = filters.services.filter { it.matches(Regex("\\d+")) }.sorted().joinToString("|")
        params["with_watch_monetization_types"] = filters.monetization.sorted().joinToString("|")
    }
    val genreIds = filters.genres.mapNotNull { genreIdsByName[it] }.distinct()
    if (genreIds.isNotEmpty()) {
        params["with_genres"] = genreIds.joinToString(if (filters.genreMatchAll) "," else "|")
    }
    if (filters.yearFrom.isNotBlank()) params["$date.gte"] = "${filters.yearFrom}-01-01"
    if (filters.yearTo.isNotBlank()) params["$date.lte"] = "${filters.yearTo}-12-31"
    if (filters.releasedOnly) {
        val todayStr = today.toString()
        val existing = params["$date.lte"]
        params["$date.lte"] = if (existing == null) todayStr else minOf(existing, todayStr)
        val from = params["$date.gte"]
        if (from != null && from > params.getValue("$date.lte")) {
            return DiscoverRequestPlan(type, "/discover/$kind", params, empty = true)
        }
    }
    if (filters.tmdbMin.isNotBlank()) params["vote_average.gte"] = filters.tmdbMin
    if (filters.votesMin.isNotBlank()) params["vote_count.gte"] = filters.votesMin
    else if (filters.sort == "top") params["vote_count.gte"] = "100"
    if (filters.language.isNotBlank()) params["with_original_language"] = filters.language
    if (filters.country.isNotBlank()) params["with_origin_country"] = filters.country
    if (filters.runtimeMin.isNotBlank()) params["with_runtime.gte"] = filters.runtimeMin
    if (filters.runtimeMax.isNotBlank()) params["with_runtime.lte"] = filters.runtimeMax
    if (kind == "tv") {
        if (filters.seriesType.isNotBlank()) params["with_type"] = filters.seriesType
        if (filters.status.isNotBlank()) params["with_status"] = filters.status
    } else {
        if (filters.certification.isNotBlank()) {
            params["certification_country"] = region
            params["certification"] = filters.certification
        }
    }
    return DiscoverRequestPlan(type, "/discover/$kind", params)
}

/** Filters applied after the page has been enriched with title details / local tracking. */
fun passesLocalFilters(
    item: MediaItem,
    meta: DiscoverTitleMeta?,
    filters: DiscoverFilters,
    known: KnownTitles,
): Boolean {
    val keys = setOf(item.mediaKey, item.id)
    if (filters.hideWatched && keys.any { it in known.watched }) return false
    if (filters.hideLibrary && keys.any { it in known.library }) return false
    if (filters.hideWatchlist && keys.any { it in known.watchlist }) return false
    if (filters.imdbMin.isNotBlank()) {
        val min = filters.imdbMin.toDoubleOrNull() ?: return false
        val rating = meta?.imdbRating ?: return false
        if (rating < min) return false
    }
    if (item.type.equals("series", ignoreCase = true)) {
        if (filters.seasonsMin.isNotBlank() || filters.seasonsMax.isNotBlank()) {
            val seasons = meta?.seasons ?: return false
            val min = filters.seasonsMin.toIntOrNull()
            val max = filters.seasonsMax.toIntOrNull()
            if (min != null && seasons < min) return false
            if (max != null && seasons > max) return false
        }
        if (filters.episodesMin.isNotBlank()) {
            val episodes = meta?.episodes ?: return false
            val min = filters.episodesMin.toIntOrNull() ?: return false
            if (episodes < min) return false
        }
        if (filters.tvRating.isNotBlank()) {
            val rating = meta?.contentRating?.takeIf { it.isNotBlank() } ?: return false
            if (!rating.equals(filters.tvRating, ignoreCase = true)) return false
        }
    }
    return true
}
