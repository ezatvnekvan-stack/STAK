package app.stak.nativeapp.data.acquisition
import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.net.StreamAddon
import app.stak.nativeapp.data.net.StreamAddonStore
import app.stak.nativeapp.data.net.TorznabIndexer
import app.stak.nativeapp.data.net.TorznabStore
import app.stak.nativeapp.data.settings.SettingsStore
/**
 * The sources a Find Sources run may use: the built-in Torrentio entry and the Torznab indexers.
 *
 * Feature code takes this interface instead of reading [SettingsStore] directly, so the rules that
 * decide what is searched can be exercised with a fake. The stored implementation is the only place
 * that knows about the encrypted preference keys.
 */
interface SourceSettings {
    /** The built-in Torrentio entry, or null when the store could not be read. */
    fun torrentio(): StreamAddon?

    /** Switches the built-in Torrentio entry on or off. Missing entries are left untouched. */
    fun setTorrentioEnabled(enabled: Boolean)

    fun indexers(): List<TorznabIndexer>

    fun saveIndexers(items: List<TorznabIndexer>)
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
}

/** Enabled indexers only; the Find Sources run never asks a disabled one. */
fun enabledIndexers(items: List<TorznabIndexer>): List<TorznabIndexer> = items.filter { it.enabled }

/** The indexer count as it appears in the settings copy: `2 indexers`, `1 indexer`, `no indexers`. */
fun indexerCountLabel(count: Int): String = when (count) {
    0 -> "no indexers"
    1 -> "1 indexer"
    else -> "$count indexers"
}

/** One line for the Sources card: `Torrentio + 2 indexers`, `Torrentio off + no indexers`. */
fun sourcesSummary(torrentio: StreamAddon?, indexers: List<TorznabIndexer>): String {
    val addon = if (torrentio?.enabled == true) "Torrentio" else "Torrentio off"
    return "$addon + ${indexerCountLabel(enabledIndexers(indexers).size)}"
}

/** True when at least one source would actually be searched. */
fun sourcesReady(torrentio: StreamAddon?, indexers: List<TorznabIndexer>): Boolean =
    torrentio?.enabled == true || enabledIndexers(indexers).isNotEmpty()

/** The message Find Sources shows when every source is switched off. */
const val NO_SOURCE_ENABLED = "Torrentio is disabled and no Torznab indexer is enabled."
