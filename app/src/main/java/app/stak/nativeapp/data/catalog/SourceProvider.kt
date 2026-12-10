package app.stak.nativeapp.data.catalog

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

/**
 * Direct, account-free source providers: the candidates that can replace the built-in Torrentio.
 *
 * Each provider speaks its own JSON and returns the same shape, so the probe, the matcher and the
 * (future) Find Sources integration see one contract. The client is passed in: the app hands over
 * `HttpNetwork.derived{...}`, the JVM probe a plain `OkHttpClient`, so none of this needs Android.
 */
data class ProviderQuery(
    val title: String,
    val year: String? = null,
    val imdb: String? = null,
    val season: Int? = null,
    val episode: Int? = null
) {
    /** The text a provider should look for: title + SxxExx / Sxx for TV, title + year for films. */
    fun searchText(): String = when {
        season != null && episode != null ->
            "$title S${season.toString().padStart(2, '0')}E${episode.toString().padStart(2, '0')}"
        season != null -> "$title S${season.toString().padStart(2, '0')}"
        year != null -> "$title $year"
        else -> title
    }
}

data class ProviderRelease(
    val provider: String,
    val name: String,
    val infoHash: String,
    val sizeBytes: Long,
    val seeders: Int,
    val imdb: String? = null,
    val season: Int? = null,
    val episode: Int? = null,
    /** Parsed title a provider reports, used for matching when the raw name has junk prefixes. */
    val parsedTitle: String? = null,
    val year: String? = null,
    val resolution: String? = null,
    val quality: String? = null,
    val hdrType: String? = null,
    val group: String? = null
)

interface SourceProvider {
    val id: String
    suspend fun search(client: OkHttpClient, query: ProviderQuery): List<ProviderRelease>
}

private fun JsonObject.optText(vararg keys: String): String? {
    for (key in keys) {
        val value = get(key) ?: continue
        if (value.isJsonPrimitive && value.asJsonPrimitive.isString) return value.asString
        if (value.isJsonPrimitive && value.asJsonPrimitive.isNumber) return value.asString
    }
    return null
}

private fun JsonObject.optLong(vararg keys: String): Long? {
    for (key in keys) {
        val value = get(key) ?: continue
        if (!value.isJsonPrimitive) continue
        val text = runCatching { value.asString }.getOrNull() ?: continue
        text.toDoubleOrNull()?.let { return it.toLong() }
    }
    return null
}

private fun JsonObject.optInt(vararg keys: String): Int? = optLong(*keys)?.toInt()

private fun hashOf(raw: String?): String? = raw?.trim()?.lowercase()?.takeIf { it.matches(Regex("[a-f0-9]{40}")) }

private fun get(client: OkHttpClient, url: String): String = client.newCall(Request.Builder().url(url).header("Accept", "application/json").header("User-Agent", "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36").build()).execute().use { response ->
    if (!response.isSuccessful) throw IOException("${response.code}")
    val body = response.body ?: throw IOException("empty body")
    val source = body.source()
    source.request(8L * 1024 * 1024 + 1)
    require(source.buffer.size <= 8L * 1024 * 1024) { "response too large" }
    source.buffer.readUtf8()
}

private suspend fun getText(client: OkHttpClient, url: String): String = withContext(Dispatchers.IO) { get(client, url) }

/** Knaben: a meta search over many public trackers. JSON POST, no key. */
object KnabenProvider : SourceProvider {
    override val id = "knaben"
    private const val ENDPOINT = "https://api.knaben.org/v1"

    override suspend fun search(client: OkHttpClient, query: ProviderQuery): List<ProviderRelease> {
        val payload = JsonObject().apply {
            addProperty("search_type", "100%")
            addProperty("search_field", "title")
            addProperty("query", query.searchText())
            addProperty("order_by", "peers")
            addProperty("order_direction", "desc")
            addProperty("from", 0)
            addProperty("size", 100)
        }
        val body = payload.toString().toRequestBody("application/json".toMediaType())
        val text = withContext(Dispatchers.IO) {
            client.newCall(Request.Builder().url(ENDPOINT).post(body).header("Accept", "application/json").build()).execute().use { response ->
                if (!response.isSuccessful) throw IOException("${response.code}")
                response.body?.string().orEmpty()
            }
        }
        val hits = runCatching { JsonParser.parseString(text).asJsonObject.getAsJsonArray("hits") }.getOrNull() ?: return emptyList()
        return hits.mapNotNull { element ->
            val row = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            hashOf(row.optText("hash", "infoHash", "info_hash"))?.let { hash ->
                ProviderRelease(
                    provider = id,
                    name = row.optText("title", "name").orEmpty(),
                    infoHash = hash,
                    sizeBytes = row.optLong("bytes", "size") ?: 0,
                    seeders = row.optInt("seeders", "peers") ?: 0,
                    imdb = row.optText("imdbId", "imdb")
                )
            }
        }
    }
}

/** The Pirate Bay's public JSON: hashes, seeders and, in practice, the scene remux/web groups. */
object ApibayProvider : SourceProvider {
    override val id = "apibay"

    override suspend fun search(client: OkHttpClient, query: ProviderQuery): List<ProviderRelease> {
        val url = "https://apibay.org/q.php".toHttpUrl().newBuilder()
            .addQueryParameter("q", query.searchText())
            .build()
        val text = getText(client, url.toString())
        val rows = runCatching { JsonParser.parseString(text).asJsonArray }.getOrNull() ?: return emptyList()
        return rows.mapNotNull { element ->
            val row = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            if (row.optText("id") == "0") return@mapNotNull null
            hashOf(row.optText("info_hash"))?.let { hash ->
                ProviderRelease(
                    provider = id,
                    name = row.optText("name").orEmpty(),
                    infoHash = hash,
                    sizeBytes = row.optLong("size") ?: 0,
                    seeders = row.optInt("seeders") ?: 0,
                    imdb = row.optText("imdb")?.takeIf { it.startsWith("tt") }
                )
            }
        }
    }
}

/** Torrents-CSV: a DHT aggregate with hashes and seeder counts, no key. */
object TorrentsCsvProvider : SourceProvider {
    override val id = "torrentscsv"

    override suspend fun search(client: OkHttpClient, query: ProviderQuery): List<ProviderRelease> {
        val url = "https://torrents-csv.com/service/search".toHttpUrl().newBuilder()
            .addQueryParameter("q", query.searchText())
            .addQueryParameter("size", "100")
            .build()
        val text = getText(client, url.toString())
        val rows = runCatching { JsonParser.parseString(text).asJsonObject.getAsJsonArray("torrents") }.getOrNull() ?: return emptyList()
        return rows.mapNotNull { element ->
            val row = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            hashOf(row.optText("infohash"))?.let { hash ->
                ProviderRelease(
                    provider = id,
                    name = row.optText("name").orEmpty(),
                    infoHash = hash,
                    sizeBytes = row.optLong("size_bytes") ?: 0,
                    seeders = row.optInt("seeders") ?: 0
                )
            }
        }
    }
}

val SOURCE_PROVIDERS: List<SourceProvider> = listOf(KnabenProvider, ApibayProvider, TorrentsCsvProvider)

/**
 * Does a provider result belong to the requested title and scope?
 *
 * Strict on purpose: the release name has to *start* with the normalised title (so "Planet Dune"
 * never answers a "Dune" query) and movies need the year; series need the requested season, and the
 * episode when one was asked.
 */
fun providerMatches(query: ProviderQuery, release: ProviderRelease): Boolean {
    // A provider may report a clean parsed title; the raw name can carry tracker junk before it.
    val name = normalizeTitle(release.parsedTitle ?: release.name)
    val title = normalizeTitle(query.title)
    if (name.isBlank() || title.isBlank()) return false
    if (!name.startsWith(title)) return false
    if (releaseFacts(release.name).rejected) return false
    val season = query.season
    if (season != null) {
        val parsed = releaseEpisode(release.name)
        val releaseSeason = release.season ?: parsed?.first ?: releaseSeasonOnly(release.name)
        if (releaseSeason != season) return false
        val wantedEpisode = query.episode
        if (wantedEpisode != null) {
            val releaseEpisode = release.episode ?: parsed?.second
            if (releaseEpisode != wantedEpisode) return false
        } else {
            // A pack request accepts a pack; a single episode is also fine to show.
            if (release.episode != null && parsed != null) return true
        }
        return true
    }
    val year = query.year
    if (year == null) return true
    val reported = release.year?.takeIf { it.matches(Regex("\\d{4}")) }
    if (reported != null) return reported == year
    return name.contains(year) || normalizeTitle(release.name).contains(year)
}

