package app.stak.nativeapp.data.net

import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.catalog.DiscoverFilters
import app.stak.nativeapp.data.catalog.DiscoverPageResult
import app.stak.nativeapp.data.catalog.DiscoverPageSource
import app.stak.nativeapp.data.catalog.DiscoverTitleMeta
import app.stak.nativeapp.data.catalog.DiscoveryOption
import app.stak.nativeapp.data.catalog.ImdbRatingsCache
import app.stak.nativeapp.data.catalog.KnownTitles
import app.stak.nativeapp.data.catalog.buildDiscoverRequest
import app.stak.nativeapp.data.catalog.needsEnrichment
import app.stak.nativeapp.data.catalog.passesLocalFilters
import com.google.gson.JsonObject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap

/**
 * The new Discover data source: detailed TMDb discover queries plus the
 * detail enrichment needed for IMDb ratings, season/episode counts and series
 * content ratings. Everything is cached for the session; plain discover pages
 * never make per-title calls.
 */
class DiscoverCatalog(
    private val key: () -> String = { NativeRuntime.settings.tmdbKey.orEmpty() },
    private val request: (String, Map<String, String>, String?) -> JsonObject = ::providerJson,
    private val imdbFallback: suspend (String, String) -> Double? = { imdb, type ->
        runCatching { sharedMdbList.imdbScore(imdb, type) }.getOrNull()
    },
    private val today: () -> LocalDate = { LocalDate.now() },
) : DiscoverPageSource {
    private val genreCache = ConcurrentHashMap<String, List<DiscoveryOption>>()
    private val metaCache = ConcurrentHashMap<String, DiscoverTitleMeta>()
    private val certCache = ConcurrentHashMap<String, List<String>>()
    @Volatile private var regionsCache: List<DiscoveryOption>? = null

    private fun tmdb(path: String, params: Map<String, String> = emptyMap()): JsonObject {
        val token = key().trim()
        if (token.isBlank()) throw IOException("Configure your TMDb API key or read access token in Metadata sources.")
        return request(
            "https://api.themoviedb.org/3$path",
            params + if (token.contains('.')) emptyMap() else mapOf("api_key" to token),
            token.takeIf { it.contains('.') },
        )
    }

    private suspend fun genreList(type: String): List<DiscoveryOption> = withContext(Dispatchers.IO) {
        val kind = if (type == "series") "tv" else "movie"
        genreCache[kind]?.let { return@withContext it }
        val list = tmdb("/genre/$kind/list").requiredArray("genres")
            .map { DiscoveryOption(it.text("id").orEmpty(), it.text("name").orEmpty()) }
            .filter { it.id.isNotBlank() && it.name.isNotBlank() }
        genreCache[kind] = list
        list
    }

    override suspend fun genres(): Pair<List<DiscoveryOption>, List<DiscoveryOption>> = coroutineScope {
        val tv = async { runCatching { genreList("series") }.getOrDefault(emptyList()) }
        val movie = async { runCatching { genreList("movie") }.getOrDefault(emptyList()) }
        tv.await() to movie.await()
    }

    override suspend fun discoverPage(type: String, filters: DiscoverFilters, region: String, page: Int, known: KnownTitles): DiscoverPageResult =
        withContext(Dispatchers.IO) {
            val genreMap = runCatching { genreList(type) }.getOrDefault(emptyList()).associate { it.name to it.id }
            val plan = buildDiscoverRequest(type, filters, region, genreMap, page, today())
            if (plan.empty) return@withContext DiscoverPageResult(emptyList(), page)
            val data = tmdb(plan.path, plan.params)
            val rows = data.array("results").mapNotNull { row ->
                try { DirectCatalog.tmdbItem(row, type) } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { null }
            }
            val metas = if (needsEnrichment(type, filters)) enrich(rows, type, region, filters) else emptyMap()
            val visible = rows
                .filter { passesLocalFilters(it, metas["$type:${it.mediaKey}"], filters, known) }
                .distinctBy { "${it.type}:${it.mediaKey}" }
            val totalPages = (data.number("total_pages")?.toInt() ?: page).coerceIn(1, 500)
            DiscoverPageResult(visible, totalPages)
        }

    private suspend fun enrich(
        items: List<MediaItem>,
        type: String,
        region: String,
        filters: DiscoverFilters,
    ): Map<String, DiscoverTitleMeta> = coroutineScope {
        val gate = Semaphore(5)
        items.map { item ->
            async { gate.withPermit { metaFor(item, type, region, filters) } }
        }.awaitAll().mapNotNull { it }.toMap()
    }

    private suspend fun metaFor(
        item: MediaItem,
        type: String,
        region: String,
        filters: DiscoverFilters,
    ): Pair<String, DiscoverTitleMeta>? {
        val itemKey = "$type:${item.mediaKey}"
        val cacheKey = "$itemKey:$region"
        var meta = metaCache[cacheKey]
        if (meta == null) {
            val id = item.id.removePrefix("tmdb:").takeIf { it.matches(Regex("\\d+")) } ?: return null
            meta = try {
                val kind = if (type == "series") "tv" else "movie"
                val append = if (kind == "tv") "external_ids,content_ratings" else "external_ids"
                val detail = tmdb("/$kind/$id", mapOf("append_to_response" to append))
                val imdbId = (detail.objectOrNull("external_ids")?.text("imdb_id") ?: detail.text("imdb_id"))
                    ?.takeIf { it.matches(Regex("tt\\d+")) }
                DiscoverTitleMeta(
                    imdbId = imdbId,
                    imdbRating = null,
                    seasons = detail.number("number_of_seasons")?.toInt(),
                    episodes = detail.number("number_of_episodes")?.toInt(),
                    contentRating = detail.objectOrNull("content_ratings")?.objects("results")
                        ?.firstOrNull { it.text("iso_3166_1") == region }?.text("rating")?.takeIf { it.isNotBlank() },
                )
            } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { null } ?: return null
            metaCache[cacheKey] = meta
        }
        if (filters.imdbMin.isNotBlank() && meta.imdbId != null && meta.imdbRating == null) {
            val imdbId = meta.imdbId
            val rating = ImdbRatingsCache.title(imdbId)?.rating ?: imdbFallback(imdbId, type)
            if (rating != null) {
                meta = meta.copy(imdbRating = rating)
                metaCache[cacheKey] = meta
            }
        }
        return itemKey to meta
    }

    override suspend fun services(region: String): List<DiscoveryOption> = withContext(Dispatchers.IO) {
        suspend fun list(kind: String): List<DiscoveryOption> =
            tmdb("/watch/providers/$kind", mapOf("watch_region" to region)).requiredArray("results").map {
                DiscoveryOption(
                    it.text("provider_id").orEmpty(),
                    it.text("provider_name").orEmpty(),
                    it.text("logo_path")?.let { path -> "https://image.tmdb.org/t/p/w300$path" },
                )
            }
        coroutineScope {
            val tv = async { runCatching { list("tv") } }
            val movie = async { runCatching { list("movie") } }
            val tvList = tv.await()
            val movieList = movie.await()
            if (tvList.isFailure && movieList.isFailure) throw tvList.exceptionOrNull() ?: IOException("Could not load services.")
            val merged = tvList.getOrDefault(emptyList()) + movieList.getOrDefault(emptyList())
            merged.filter { it.id.matches(Regex("\\d+")) && it.name.isNotBlank() }.distinctBy { it.id }
        }
    }

    override suspend fun regions(): List<DiscoveryOption> = withContext(Dispatchers.IO) {
        regionsCache?.let { return@withContext it }
        val list = tmdb("/watch/providers/regions").requiredArray("results")
            .map { DiscoveryOption(it.text("iso_3166_1").orEmpty(), it.text("english_name").orEmpty()) }
            .filter { it.id.matches(Regex("[A-Z]{2}")) }
            .sortedBy { it.name }
        regionsCache = list
        list
    }

    override suspend fun certifications(type: String, region: String): List<String> = withContext(Dispatchers.IO) {
        val kind = if (type == "series") "tv" else "movie"
        val cacheKey = "$kind:$region"
        certCache[cacheKey]?.let { return@withContext it }
        val list = try {
            val data = tmdb("/certification/$kind/list")
            val entries = data.objectOrNull("certifications")?.objects(region)?.ifEmpty { data.objects(region) } ?: data.objects(region)
            entries.sortedBy { it.number("order") ?: 0.0 }
                .mapNotNull { it.text("certification")?.takeIf { c -> c.isNotBlank() } }
                .distinct()
        } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { emptyList() }
        certCache[cacheKey] = list
        list
    }
}
