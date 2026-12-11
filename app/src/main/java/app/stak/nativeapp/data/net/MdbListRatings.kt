package app.stak.nativeapp.data.net
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import app.stak.nativeapp.data.catalog.ImdbScore
import app.stak.nativeapp.data.catalog.PublicMetadataCache
import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.ParentalCategory
import app.stak.nativeapp.data.ParentalGuide

/**
 * Rotten Tomatoes and Metacritic scores, read from MDBList.
 *
 * IMDb is never taken from here: the app already owns the official daily IMDb
 * dataset, and this client only fills the two critic sources. One request per
 * title, cached for a week (a day for "no score yet"), because the free MDBList
 * key has a daily request budget that the app must not burn.
 */
data class ExternalRatings(
    val tomatoes: Int? = null,
    val tomatoesReviews: Int? = null,
    val metacritic: Int? = null,
    val metacriticReviews: Int? = null,
    val imdb: Double? = null,
    val imdbVotes: Int? = null,
    val letterboxd: Double? = null,
    val letterboxdVotes: Int? = null,
    val awards: String? = null,
    val parental: ParentalGuide? = null
) {
    val isEmpty: Boolean get() = tomatoes == null && metacritic == null
}

/** One shared client so the seven-day cache is reused across screens. */
val sharedMdbList = MdbListRatings()

class MdbListRatings(
    private val key: () -> String = { NativeRuntime.settings.effectiveMdbListKey },
    private val request: (String, Map<String, String>, String?) -> JsonObject = ::providerJson,
    private val now: () -> Long = { System.currentTimeMillis() }
) {
    private val memory = ConcurrentHashMap<String, Pair<Long, ExternalRatings>>()
    private val locks = ConcurrentHashMap<String, Mutex>()

    suspend fun get(imdb: String, type: String): ExternalRatings = withContext(Dispatchers.IO) {
        require(imdb.matches(Regex("tt\\d+"))) { "Ratings need an IMDb identifier." }
        val secret = key().trim()
        if (secret.isBlank()) return@withContext ExternalRatings()
        val kind = if (type == "series") "show" else "movie"
        val cacheKey = "$imdb-$kind"
        // One request per title even when two screens ask at the same time.
        locks.computeIfAbsent(cacheKey) { Mutex() }.withLock { fetch(cacheKey, imdb, kind, secret) }
    }

    /** Warm the cache while the metadata is still loading. */
    suspend fun prefetch(imdb: String, type: String) {
        runCatching { get(imdb, type) }
    }

    private suspend fun fetch(cacheKey: String, imdb: String, kind: String, secret: String): ExternalRatings {
        val week = 7L * 86_400_000L
        memory[cacheKey]?.let { if (now() - it.first < week) return it.second }
        val file = PublicMetadataCache.directory?.parentFile?.resolve("mdblist")?.resolve("$cacheKey.json")
        // Cache version 2 added the parental guide, awards and Letterboxd; an older file is
        // ignored so those fields fill in on the next lookup instead of staying absent for a week.
        val cached = runCatching {
            file?.takeIf { it.isFile }?.let { parsed ->
                val root = JsonParser.parseString(parsed.readText()).asJsonObject
                if ((root.number("v")?.toInt() ?: 1) < 2) null
                else (root.number("saved")?.toLong() ?: 0L) to decode(root)
            }
        }.getOrNull()
        val ttl = if (cached?.second?.isEmpty == true) 86_400_000L else week
        if (cached != null && now() - cached.first < ttl) {
            memory[cacheKey] = cached
            return cached.second
        }
        val data = try {
            request("https://api.mdblist.com/imdb/$kind/$imdb", mapOf("apikey" to secret, "append_to_response" to "parental"), null)
        } catch (error: ProviderFailure) {
            throw IOException(when (error.status) {
                401, 403 -> "MDBList rejected the API key."
                429 -> "MDBList daily request limit reached. Ratings refresh later."
                else -> "MDBList ratings are unavailable right now."
            })
        }
        val result = decode(data)
        memory[cacheKey] = now() to result
        runCatching {
            file?.parentFile?.mkdirs()
            val wrapper = JsonObject().apply {
                addProperty("saved", now())
                addProperty("v", 2)
                add("ratings", data.get("ratings") ?: JsonArray())
                data.get("parental")?.let { add("parental", it) }
                data.get("awards")?.let { add("awards", it) }
            }
            file?.writeText(wrapper.toString())
        }
        return result
    }

    /** IMDb score from MDBList, used only when the local dataset has no value. */
    suspend fun imdbScore(imdb: String, type: String): Double? = runCatching { get(imdb, type).imdb }.getOrNull()

    private fun decode(data: JsonObject): ExternalRatings {
        val rows = data.objects("ratings")
        fun row(vararg names: String) = rows.firstOrNull { entry -> names.any { entry.text("source")?.equals(it, true) == true } }
        fun value(name: String): Int? = row(name)?.number("value")?.takeIf { it > 0 }?.toInt()?.takeIf { it in 0..100 }
        fun count(name: String): Int? = row(name)?.let { it.number("votes") ?: it.number("reviews") }?.takeIf { it > 0 }?.toInt()
        // MDBList calls the critics score "tomatoes" (the audience one is "popcorn").
        val tomatoes = value("tomatoes") ?: value("rottentomatoes")
        val letterboxdRow = row("letterboxd")
        val parental = data.objectOrNull("parental")?.let { raw ->
            val categories = raw.objects("categories").mapNotNull { entry ->
                val key = entry.text("key") ?: return@mapNotNull null
                ParentalCategory(
                    key = key,
                    label = entry.text("label") ?: key.replaceFirstChar { it.uppercase() },
                    score = entry.number("score")?.toInt()?.takeIf { it in 0..5 } ?: 0,
                    level = entry.text("level").orEmpty(),
                    summary = entry.text("summary")?.takeIf { it.isNotBlank() }
                )
            }
            ParentalGuide(
                age = raw.number("age")?.toInt()?.takeIf { it in 1..21 },
                source = raw.text("source")?.takeIf { it.isNotBlank() },
                categories = categories
            )
        }?.takeIf { it.categories.isNotEmpty() }
        return ExternalRatings(
            tomatoes = tomatoes,
            tomatoesReviews = count("tomatoes") ?: count("rottentomatoes"),
            metacritic = value("metacritic"),
            metacriticReviews = count("metacritic"),
            imdb = row("imdb")?.number("value")?.takeIf { it > 0 && it <= 10 },
            imdbVotes = count("imdb"),
            letterboxd = letterboxdRow?.number("value")?.takeIf { it > 0 && it <= 5 },
            letterboxdVotes = count("letterboxd"),
            awards = data.text("awards")?.takeIf { it.isNotBlank() },
            parental = parental
        )
    }
}
