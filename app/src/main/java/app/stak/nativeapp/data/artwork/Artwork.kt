package app.stak.nativeapp.data.artwork

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.net.number
import app.stak.nativeapp.data.net.objects
import app.stak.nativeapp.data.net.providerJson
import app.stak.nativeapp.data.net.text
import app.stak.nativeapp.data.settings.SettingsStore

/** The five images a title page can offer, each with the shape its tile needs. */
enum class ArtworkKind(val label: String, val aspect: Float) {
    Poster("POSTER", 2f / 3f),
    Backdrop("BACKDROP", 16f / 9f),
    Logo("LOGO", 3f),
    SeasonPoster("SEASON POSTER", 2f / 3f),
    Still("STILL", 16f / 9f)
}

/** One image TMDb offers. A null language is a textless upload. */
data class ArtworkOption(
    val url: String,
    val thumb: String,
    val language: String?,
    val votes: Double,
    val width: Int,
    val height: Int
) {
    val textless: Boolean get() = language.isNullOrBlank()
}

/**
 * TMDb's image lists, read on demand. The key comes from the existing metadata setting; without
 * one there is nothing to browse, so callers hide the picker instead of showing an empty sheet.
 */
object ArtworkImages {
    private val key: () -> String = { NativeRuntime.settings.tmdbKey.orEmpty() }
    private val request: (String, Map<String, String>, String?) -> JsonObject = ::providerJson

    fun available(): Boolean = key().isNotBlank()

    private fun get(path: String): JsonObject {
        val token = key().trim()
        require(token.isNotEmpty()) { "Add a TMDb key in Settings to browse artwork." }
        val params = mapOf("include_image_language" to "en,null")
        return request(
            "https://api.themoviedb.org/3$path",
            if (token.contains('.')) params else params + ("api_key" to token),
            if (token.contains('.')) token else null
        )
    }

    private fun option(row: JsonObject): ArtworkOption? {
        val file = row.text("file_path")?.takeIf { it.startsWith("/") && !it.startsWith("//") } ?: return null
        return ArtworkOption(
            url = "https://image.tmdb.org/t/p/original$file",
            thumb = "https://image.tmdb.org/t/p/w342$file",
            language = row.text("iso_639_1")?.takeIf { it.isNotBlank() },
            votes = row.number("vote_average") ?: 0.0,
            width = row.number("width")?.toInt() ?: 0,
            height = row.number("height")?.toInt() ?: 0
        )
    }

    /** Textless first, then the best voted, then the largest: the rail wants no baked-in title. */
    internal fun ranked(options: List<ArtworkOption>): List<ArtworkOption> = options.sortedWith(
        compareByDescending<ArtworkOption> { it.textless }
            .thenByDescending { it.votes }
            .thenByDescending { it.width }
    )

    suspend fun load(
        kind: ArtworkKind,
        tmdbId: String,
        isSeries: Boolean,
        season: Int? = null,
        episode: Int? = null
    ): List<ArtworkOption> = withContext(Dispatchers.IO) {
        val rows = when (kind) {
            ArtworkKind.Poster -> get("/${if (isSeries) "tv" else "movie"}/$tmdbId/images").objects("posters")
            ArtworkKind.Backdrop -> get("/${if (isSeries) "tv" else "movie"}/$tmdbId/images").objects("backdrops")
            ArtworkKind.Logo -> get("/${if (isSeries) "tv" else "movie"}/$tmdbId/images").objects("logos")
            ArtworkKind.SeasonPoster -> get("/tv/$tmdbId/season/${season ?: 1}/images").objects("posters")
            ArtworkKind.Still -> get("/tv/$tmdbId/season/${season ?: 1}/episode/${episode ?: 1}/images").objects("stills")
        }
        ranked(rows.mapNotNull { option(it) }).distinctBy { it.url }
    }

    /**
     * The best textless poster TMDb has for one season, or null when the season only has titled
     * artwork. This is what keeps "SEASON ONE" out of the rail.
     */
    suspend fun textlessSeasonPoster(tmdbId: String, season: Int): String? = withContext(Dispatchers.IO) {
        runCatching {
            get("/tv/$tmdbId/season/$season/images").objects("posters")
                .mapNotNull { option(it) }
                .filter { it.textless }
                .maxWithOrNull(compareBy({ it.votes }, { it.width }))
                ?.url
        }.getOrNull()
    }
}

/**
 * Resolved textless season posters, cached for a week: a season's art changes about once. A miss is
 * remembered too, so a season with titled artwork is not asked again on every open.
 */
class SeasonPosterCache(
    private val settings: SettingsStore,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private data class Entry(val url: String, val at: Long)

    private var parsed: Map<String, Entry>? = null

    private fun map(): Map<String, Entry> {
        parsed?.let { return it }
        val raw = settings.seasonPostersJson ?: return emptyMap<String, Entry>().also { parsed = it }
        val type = object : TypeToken<Map<String, Entry>>() {}.type
        val loaded: Map<String, Entry> = runCatching { Gson().fromJson<Map<String, Entry>>(raw, type) }.getOrNull().orEmpty()
        parsed = loaded
        return loaded
    }

    fun get(tmdbId: String, season: Int): String? {
        val entry = map()["$tmdbId|$season"] ?: return null
        if (clock() - entry.at > TTL_MS) return null
        return entry.url.takeIf { it.isNotBlank() }
    }

    /** True when the answer (including "there is none") is still fresh, so no request is needed. */
    fun fresh(tmdbId: String, season: Int): Boolean {
        val entry = map()["$tmdbId|$season"] ?: return false
        return clock() - entry.at <= TTL_MS
    }

    fun remember(tmdbId: String, season: Int, url: String?) {
        val next = map().toMutableMap()
        next["$tmdbId|$season"] = Entry(url.orEmpty(), clock())
        settings.seasonPostersJson = Gson().toJson(next)
        parsed = next
    }

    private companion object {
        const val TTL_MS = 7L * 24 * 60 * 60 * 1000
    }
}

/**
 * The owner's own artwork choices, kept on this device only. Keys are stable strings
 * (`poster|tt123`, `season|tt123|2`, `still|tt123|2|5`) so a restored backup keeps them.
 * One cached map backs every read, because a grid of forty posters must not parse JSON forty times.
 */
object ArtworkStore {
    @Volatile private var cached: Map<String, String>? = null

    private fun settings(): SettingsStore? = runCatching { NativeRuntime.settings }.getOrNull()

    /** Every saved choice; empty when nothing was picked yet. */
    fun snapshot(): Map<String, String> {
        cached?.let { return it }
        val raw = runCatching { settings()?.artworkOverridesJson }.getOrNull()
        val loaded: Map<String, String> = if (raw.isNullOrBlank()) emptyMap() else {
            val type = object : TypeToken<Map<String, String>>() {}.type
            runCatching { Gson().fromJson<Map<String, String>>(raw, type) }.getOrNull().orEmpty()
        }
        cached = loaded
        return loaded
    }

    fun get(key: String): String? = snapshot()[key]?.takeIf { it.isNotBlank() }

    /** A null url clears the choice and hands the slot back to the provider. */
    fun put(key: String, url: String?) {
        val next = snapshot().toMutableMap()
        if (url.isNullOrBlank()) next.remove(key) else next[key] = url
        runCatching { settings()?.artworkOverridesJson = if (next.isEmpty()) null else Gson().toJson(next) }
        cached = next
        revision.value = revision.value + 1
    }

    /** Bumped on every change so an open screen can re-read the overrides. */
    val revision = MutableStateFlow(0)
}

/**
 * A card of this title, showing the owner's chosen poster, backdrop and logo when they exist.
 * This is the only place a list has to know about overrides.
 */
fun app.stak.nativeapp.data.MediaItem.withArtworkOverrides(): app.stak.nativeapp.data.MediaItem {
    val saved = ArtworkStore.snapshot()
    if (saved.isEmpty()) return this
    val key = mediaKey
    val pickedPoster = saved[artworkKey(ArtworkKind.Poster, key)]
    val pickedBackdrop = saved[artworkKey(ArtworkKind.Backdrop, key)]
    val pickedLogo = saved[artworkKey(ArtworkKind.Logo, key)]
    if (pickedPoster == null && pickedBackdrop == null && pickedLogo == null) return this
    return copy(
        // The poster slot is the big hero artwork on Home and Details; the card poster keeps the
        // provider's image, because a 2:3 card and a cinematic hero are not the same picture.
        cinematicArtwork = pickedPoster ?: cinematicArtwork,
        background = pickedBackdrop ?: background,
        logo = pickedLogo ?: logo
    )
}

/** The owner's logo for this title, wherever a logo is drawn (hero, continue cards, calendar). */
fun artworkLogo(mediaKey: String, fallback: String?): String? =
    ArtworkStore.get(artworkKey(ArtworkKind.Logo, mediaKey)) ?: fallback

/** `poster|tt123`, `season|tt123|2`, `still|tt123|2|5`. */
internal fun artworkKey(
    kind: ArtworkKind,
    mediaKey: String,
    season: Int? = null,
    episode: Int? = null
): String = when (kind) {
    ArtworkKind.SeasonPoster -> "season|$mediaKey|${season ?: 0}"
    ArtworkKind.Still -> "still|$mediaKey|${season ?: 0}|${episode ?: 0}"
    ArtworkKind.Poster -> "poster|$mediaKey"
    ArtworkKind.Backdrop -> "backdrop|$mediaKey"
    ArtworkKind.Logo -> "logo|$mediaKey"
}
