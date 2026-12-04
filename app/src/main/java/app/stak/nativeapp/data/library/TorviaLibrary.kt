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

    /**
     * The library sync reports through the plugin's own status endpoint. Its `last` block
     * carries the PascalCase `FinishedUtc`; the search status has no such field, which is why
     * the chain used to sit through its whole timeout before refreshing.
     */
    private const val SyncStatusPath = "/PhoenicxTorBox/Status"
    private const val SyncPath = "/PhoenicxTorBox/Sync"

    /** How often the chain asks the plugin whether the sync it started has finished. */
    private const val PollMillis = 800L

    /** The plugin answers in about two seconds, so poll quickly at first and then back off. */
    private const val FastPollMillis = 300L
    private const val FastPollWindowMillis = 3_000L

    /** Set by an add, consumed by the next chain, so it refreshes the library afterwards. */
    @Volatile private var pendingAdd = false

    /** Upper bound for the wait; a normal sync answers in about two seconds. */
    private const val ChainTimeoutMillis = 20_000L

    /** How long the done/failed mark stays on the library header. */
    private const val MarkMillis = 1_600L

    /** How long the Library list waits for the new title to become queryable in Jellyfin. */
    private const val VisibilityPollMillis = 2_000L
    private const val VisibilityTimeoutMillis = 90_000L

    enum class SyncState { Idle, Syncing, Done, Failed }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private var running: Job? = null
    private var lastOk = false

    /** When the last chain finished successfully; the worker uses it to skip a completed add. */
    @Volatile var lastSuccessAt: Long = 0L
        private set

    /** Set when an add arrives while a chain runs, so that chain repeats once for it. */
    @Volatile private var queued = false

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
        // The worker survives an app death; the in-app chain below is the fast path.
        runCatching { LibrarySyncWorker.enqueue(NativeRuntime.context, torrentId, series) }
        tag(torrentId, series)
        pendingAdd = true
        startSync()
    }

    private suspend fun tag(torrentId: String, series: Boolean) {
        val key = NativeRuntime.settings.torboxKey.orEmpty()
        if (key.isNotBlank()) {
            runCatching { DirectTorBoxMutations().setTags(key, torrentId, listOf(if (series) SeriesTag else MovieTag)) }
        }
    }

    /** Worker path: tags again (idempotent) and runs the chain to completion. */
    suspend fun completeAdd(torrentId: String, series: Boolean) {
        if (torrentId.isBlank()) return
        tag(torrentId, series)
        pendingAdd = true
        start().join()
        // The title may already be indexed (the in-app chain got that far before the process
        // died), so the worker warms the newest entry unconditionally.
        runCatching { JellyfinIntelligence.warmNewest() }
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
        if (active != null && active.isActive) {
            // A tag added while the running sync was already under way would be missed;
            // repeat the chain once the current pass ends.
            queued = true
            return active
        }
        val job = scope.launch {
            state.value = SyncState.Syncing
            var ok = false
            while (true) {
                queued = false
                ok = runCatching { chain() }.getOrDefault(false)
                lastOk = ok
                if (ok) {
                    revision.value = revision.value + 1
                    lastSuccessAt = System.currentTimeMillis()
                }
                if (!queued) break
            }
            state.value = if (ok) SyncState.Done else SyncState.Failed
        }
        // The done/failed mark lives outside the job so a new add can start immediately.
        job.invokeOnCompletion {
            scope.launch {
                delay(MarkMillis)
                if (state.value != SyncState.Syncing) state.value = SyncState.Idle
            }
        }
        running = job
        job
    }

    /**
     * Sync now, wait until the plugin reports the sync it started, then refresh only the folder
     * the add went into. A manual sync (no pending path) keeps the full library refresh.
     */
    private suspend fun chain(): Boolean {
        val isAdd = pendingAdd
        pendingAdd = false
        val before = syncStatus()?.finishedUtc
        val beforeMark = runCatching { JellyfinIntelligence.libraryMark() }.getOrNull()
        val startedAt = java.time.Instant.now().minusSeconds(2)
        if (!sync()) return false
        val started = System.currentTimeMillis()
        val deadline = started + ChainTimeoutMillis
        while (System.currentTimeMillis() < deadline) {
            val elapsed = System.currentTimeMillis() - started
            delay(if (elapsed < FastPollWindowMillis) FastPollMillis else PollMillis)
            val recent = syncStatus() ?: continue
            val stamp = recent.finishedUtc ?: continue
            if (stamp == before) continue
            // Without a previous stamp, accept only a finish that happened after this chain started.
            val fresh = before != null || runCatching {
                java.time.Instant.parse(stamp).isAfter(startedAt)
            }.getOrDefault(true)
            if (fresh) break
        }
        // A full library refresh is the only reliable way to make Jellyfin pick up a folder that
        // was written during the plugin's own scan: Media/Updated on the library root is ignored,
        // and the plugin scan misses that folder. The refresh takes about two seconds here; the
        // new item's first stream probe runs in the same pass.
        if (isAdd) runCatching { JellyfinIntelligence.scanLibraries() }
        if (isAdd && beforeMark != null) scope.launch { awaitVisible(beforeMark) }
        return true
    }

    /**
     * Reloads the Library list when the added title is actually queryable as a Movie or Series.
     * The early revision bump only reloads the header; this one is what puts the new row on screen.
     */
    private suspend fun awaitVisible(before: JellyfinIntelligence.LibraryMark) {
        val deadline = System.currentTimeMillis() + VisibilityTimeoutMillis
        while (System.currentTimeMillis() < deadline) {
            delay(VisibilityPollMillis)
            val mark = runCatching { JellyfinIntelligence.libraryMark() }.getOrNull() ?: continue
            if (mark.total != before.total || mark.newest != before.newest) {
                revision.value = revision.value + 1
                // Resolve the new title's streams now, so the first play in any client is instant.
                runCatching { JellyfinIntelligence.warmNewest() }
                return
            }
        }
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

    /** Status of the library sync itself; null when Jellyfin or the plugin is unavailable. */
    suspend fun syncStatus(): SyncStatus? {
        val server = NativeRuntime.settings.jellyfinUrl.orEmpty().trimEnd('/')
        val token = NativeRuntime.settings.jellyfinToken.orEmpty()
        if (server.isBlank() || token.isBlank()) return null
        return withContext(Dispatchers.IO) {
            runCatching {
                val builder = Request.Builder().url(server + SyncStatusPath).get()
                DirectJellyfin.authorizationHeaders(token).forEach { (name, value) -> builder.header(name, value) }
                DirectJellyfin.client.newCall(builder.build()).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    parseSyncStatus(response.body?.string().orEmpty())
                }
            }.getOrNull()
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

internal data class SyncStatus(
    val finishedUtc: String?,
    val ok: Boolean,
    val added: Int,
    val librariesScanned: Int,
    val message: String?,
)

/**
 * Parses `GET /PhoenicxTorBox/Status`. The plugin serialises its `last` block in PascalCase
 * (`FinishedUtc`, `Ok`, `Added`, `LibrariesScanned`), unlike the search status endpoint.
 */
internal fun parseSyncStatus(body: String): SyncStatus? = runCatching {
    val root = JsonParser.parseString(body).asJsonObject
    val last = root.get("last")?.takeIf { it.isJsonObject }?.asJsonObject ?: return@runCatching null
    SyncStatus(
        finishedUtc = last.get("FinishedUtc")?.takeIf { it.isJsonPrimitive }?.asString,
        ok = last.get("Ok")?.takeIf { it.isJsonPrimitive }?.asBoolean == true,
        added = last.get("Added")?.takeIf { it.isJsonPrimitive }?.asInt ?: 0,
        librariesScanned = last.get("LibrariesScanned")?.takeIf { it.isJsonPrimitive }?.asInt ?: 0,
        message = last.get("Message")?.takeIf { it.isJsonPrimitive }?.asString,
    )
}.getOrNull()
