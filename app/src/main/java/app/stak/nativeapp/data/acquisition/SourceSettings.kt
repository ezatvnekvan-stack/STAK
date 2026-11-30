package app.stak.nativeapp.data.acquisition
import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.net.StreamAddon
import app.stak.nativeapp.data.net.StreamAddonStore
import app.stak.nativeapp.data.net.TorznabIndexer
import app.stak.nativeapp.data.net.TorznabStore
import app.stak.nativeapp.data.settings.SettingsStore
import com.google.gson.JsonObject
import com.google.gson.JsonParser

/** The built-in Zilean source: a self-hosted DMM indexer, off until the owner points it at a host. */
data class ZileanSource(val enabled: Boolean = false, val url: String = DEFAULT_ZILEAN_URL)

/** The owner's reference deployment; editable in Settings -> Search sources. */
const val DEFAULT_ZILEAN_URL = "http://192.168.0.5:8181"

/** The built-in Comet source: a self-hosted Torznab feed with broad, cached coverage. */
data class CometSource(val enabled: Boolean = false, val url: String = DEFAULT_COMET_URL)

const val DEFAULT_COMET_URL = "http://192.168.0.5:8000/torznab/api"

object CometSourceJson {
    fun decode(raw: String): CometSource = runCatching {
        val row = JsonParser.parseString(raw).asJsonObject
        CometSource(
            enabled = row.get("enabled")?.takeIf { it.isJsonPrimitive }?.asBoolean ?: false,
            url = row.get("url")?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() } ?: DEFAULT_COMET_URL
        )
    }.getOrElse { CometSource() }

    fun encode(source: CometSource): String = JsonObject().apply {
        addProperty("enabled", source.enabled)
        addProperty("url", source.url.trim())
    }.toString()
}

object ZileanSourceJson {
    fun decode(raw: String): ZileanSource = runCatching {
        val row = JsonParser.parseString(raw).asJsonObject
        ZileanSource(
            enabled = row.get("enabled")?.takeIf { it.isJsonPrimitive }?.asBoolean ?: false,
            url = row.get("url")?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() } ?: DEFAULT_ZILEAN_URL
        )
    }.getOrElse { ZileanSource() }

    fun encode(source: ZileanSource): String = JsonObject().apply {
        addProperty("enabled", source.enabled)
        addProperty("url", source.url.trim())
    }.toString()
}

/**
 * The sources a Find Sources run may use: the built-in Torrentio entry, the built-in Zilean
 * instance and the Torznab indexers.
 *
 * Feature code takes this interface instead of reading [SettingsStore] directly, so the rules that
 * decide what is searched can be exercised with a fake.
 */
interface SourceSettings {
    /** The built-in Torrentio entry, or null when the store could not be read. */
    fun torrentio(): StreamAddon?

    /** Switches the built-in Torrentio entry on or off. Missing entries are left untouched. */
    fun setTorrentioEnabled(enabled: Boolean)

    fun indexers(): List<TorznabIndexer>

    fun saveIndexers(items: List<TorznabIndexer>)

    /** The built-in Zilean source; null only when the stored value cannot be read. */
    fun zilean(): ZileanSource?

    fun saveZilean(source: ZileanSource)

    /** The built-in Comet source; null only when the stored value cannot be read. */
    fun comet(): CometSource?

    fun saveComet(source: CometSource)
}

class StoredSourceSettings(private val store: SettingsStore = NativeRuntime.settings) : SourceSettings {
    private val addons = StreamAddonStore(store)
    private val torznab = TorznabStore(store)

    override fun torrentio(): StreamAddon? = addons.all().firstOrNull()

    override fun setTorrentioEnabled(enabled: Boolean) {
        val current = torrentio() ?: return
        if (current.enabled == enabled) return
        addons.save(listOf(current.copy(enabled = enabled)))
    }

    override fun indexers(): List<TorznabIndexer> = torznab.all()

    override fun saveIndexers(items: List<TorznabIndexer>) = torznab.save(items)

    override fun zilean(): ZileanSource? = store.zileanSourceJson?.let(ZileanSourceJson::decode)

    override fun saveZilean(source: ZileanSource) {
        val json = ZileanSourceJson.encode(source)
        store.saveZileanSourceChecked(json)
        check(ZileanSourceJson.decode(json) == source) { "Zilean storage verification failed." }
    }

    override fun comet(): CometSource? = store.cometSourceJson?.let(CometSourceJson::decode)

    override fun saveComet(source: CometSource) {
        val json = CometSourceJson.encode(source)
        store.saveCometSourceChecked(json)
        check(CometSourceJson.decode(json) == source) { "Comet storage verification failed." }
    }
}

/** Enabled indexers only; the Find Sources run never asks a disabled one. */
fun enabledIndexers(items: List<TorznabIndexer>): List<TorznabIndexer> = items.filter { it.enabled }

/** The indexer count as it appears in the settings copy: `2 indexers`, `1 indexer`, `no indexers`. */
fun indexerCountLabel(count: Int): String = when (count) {
    0 -> "no indexers"
    1 -> "1 indexer"
    else -> "$count indexers"
}

/** One line for the Sources card: `Torrentio + Zilean + 2 indexers`. */
fun sourcesSummary(torrentio: StreamAddon?, indexers: List<TorznabIndexer>, zilean: ZileanSource? = null, comet: CometSource? = null): String {
    val parts = buildList {
        add(if (torrentio?.enabled == true) "Torrentio" else "Torrentio off")
        if (comet?.enabled == true) add("Comet")
        if (zilean?.enabled == true) add("Zilean")
        add(indexerCountLabel(enabledIndexers(indexers).size))
    }
    return parts.joinToString(" + ")
}

/** True when at least one source would actually be searched. */
fun sourcesReady(torrentio: StreamAddon?, indexers: List<TorznabIndexer>, zilean: ZileanSource? = null, comet: CometSource? = null): Boolean =
    torrentio?.enabled == true || zilean?.enabled == true || comet?.enabled == true || enabledIndexers(indexers).isNotEmpty()

/** The message Find Sources shows when every source is switched off. */
const val NO_SOURCE_ENABLED = "Torrentio, Comet, Zilean and every Torznab indexer are switched off."
