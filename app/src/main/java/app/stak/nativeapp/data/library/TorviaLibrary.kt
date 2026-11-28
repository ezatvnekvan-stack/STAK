package app.stak.nativeapp.data.library
import com.google.gson.JsonParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import app.stak.nativeapp.data.acquisition.DirectTorBoxMutations
import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.net.DirectJellyfin

/**
 * STAK library automation through the Torvia Jellyfin plugin.
 *
 * A TorBox download only reaches Jellyfin when it carries the library tag: the plugin writes
 * tagged downloads as .strm entries and scans the two STAK libraries. The app tags its own
 * additions and immediately starts one shared chain - sync, wait for the plugin, scan - so a
 * Find Sources add appears in seconds instead of at the next scheduled sync. The STAK Server
 * does the same after its Auto-add, and the 5 minute plugin interval is only a safety net.
 */
internal object TorviaLibrary {
    const val MovieTag = "stak-movies"
    const val SeriesTag = "stak-shows"
    private const val StatusPath = "/TorviaSearch/Status"
    private const val SyncPath = "/PhoenicxTorBox/Sync"

    /** How often the chain asks the plugin whether the sync it started has finished. */
    private const val PollMillis = 1_500L

    /** Upper bound for the wait; the plugin syncs a handful of seconds, a huge one a minute. */
    private const val ChainTimeoutMillis = 40_000L

    /** How long the done/failed mark stays on the library header. */
    private const val MarkMillis = 1_600L

    enum class SyncState { Idle, Syncing, Done, Failed }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private var running: Job? = null
    private var lastOk = false

    /**
     * Shared with the Library header, so an add and a manual tap show the same spinner, and a
     * failed chain is visible in one place.
     */
    val state = MutableStateFlow(SyncState.Idle)

    /** Bumped after every finished sync + scan; an open Library screen reloads on it. */
    val revision = MutableStateFlow(0L)

    data class Status(val version: String, val movieTag: String, val tvTag: String, val tags: List<String>, val lastFinished: String? = null)

    /**
     * Tags a confirmed add, then starts the library chain in the background. The add itself
     * never waits for Jellyfin; the caller stays on the title screen and the Library reloads
     * when the new entry is indexed.
     */
    suspend fun afterAdd(torrentId: String, series: Boolean) {
        if (torrentId.isBlank()) return
        val key = NativeRuntime.settings.torboxKey.orEmpty()
        if (key.isNotBlank()) {
            runCatching { DirectTorBoxMutations().setTags(key, torrentId, listOf(if (series) SeriesTag else MovieTag)) }
        }
        startSync()
    }

    /** Starts the shared chain, or joins the one already running. Does not wait. */
    fun startSync() {
        start()
    }

    /**
     * Manual path (Library header, Settings): hands the chain to the background and waits for
     * it. Returns false when Jellyfin is not configured or the sync was refused.
     */
    suspend fun syncAndScan(): Boolean {
        val job = start()
        job.join()
        return lastOk
    }

    private fun start(): Job = synchronized(lock) {
        val active = running
        if (active != null && active.isActive) return active
        val job = scope.launch {
            state.value = SyncState.Syncing
            val ok = runCatching { chain() }.getOrDefault(false)
            lastOk = ok
            state.value = if (ok) SyncState.Done else SyncState.Failed
            if (ok) revision.value = revision.value + 1
            delay(MarkMillis)
            if (state.value != SyncState.Syncing) state.value = SyncState.Idle
        }
        running = job
        job
    }

    /** Sync now, wait until the plugin reports the sync it started, then ask Jellyfin to scan. */
    private suspend fun chain(): Boolean {
        val before = status()?.lastFinished
        if (!sync()) return false
        val deadline = System.currentTimeMillis() + ChainTimeoutMillis
        while (System.currentTimeMillis() < deadline) {
            delay(PollMillis)
            val recent = status() ?: break
            if (recent.lastFinished != null && recent.lastFinished != before) break
        }
        runCatching { JellyfinIntelligence.scanLibraries() }
        return true
    }

    /** POST /PhoenicxTorBox/Sync — needs an admin Jellyfin token; a refusal is not an error here. */
    suspend fun sync(): Boolean {
        val server = NativeRuntime.settings.jellyfinUrl.orEmpty().trimEnd('/')
        val token = NativeRuntime.settings.jellyfinToken.orEmpty()
        if (server.isBlank() || token.isBlank()) return false
        return withContext(Dispatchers.IO) {
            runCatching {
                val builder = Request.Builder().url(server + SyncPath).post("".toRequestBody(null))
                DirectJellyfin.authorizationHeaders(token).forEach { (name, value) -> builder.header(name, value) }
                DirectJellyfin.client.newCall(builder.build()).execute().use { response -> response.isSuccessful }
            }.getOrDefault(false)
        }
    }

    /** Status of the Torvia plugin; null when Jellyfin is not configured or the plugin is absent. */
    suspend fun status(): Status? {
        val server = NativeRuntime.settings.jellyfinUrl.orEmpty().trimEnd('/')
        val token = NativeRuntime.settings.jellyfinToken.orEmpty()
        if (server.isBlank() || token.isBlank()) return null
        return withContext(Dispatchers.IO) {
            runCatching {
                val builder = Request.Builder().url(server + StatusPath).get()
                DirectJellyfin.authorizationHeaders(token).forEach { (name, value) -> builder.header(name, value) }
                DirectJellyfin.client.newCall(builder.build()).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val json = JsonParser.parseString(response.body?.string().orEmpty()).asJsonObject
                    if (json.get("installed")?.takeIf { it.isJsonPrimitive }?.asBoolean != true) return@use null
                    Status(
                        version = json.get("version")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty(),
                        movieTag = json.get("movieTag")?.takeIf { it.isJsonPrimitive }?.asString ?: MovieTag,
                        tvTag = json.get("tvTag")?.takeIf { it.isJsonPrimitive }?.asString ?: SeriesTag,
                        tags = json.getAsJsonArray("tags")?.mapNotNull { it.takeIf { e -> e.isJsonPrimitive }?.asString }.orEmpty(),
                        lastFinished = json.getAsJsonObject("last")?.get("finishedUtc")?.takeIf { it.isJsonPrimitive }?.asString
                    )
                }
            }.getOrNull()
        }
    }
}
