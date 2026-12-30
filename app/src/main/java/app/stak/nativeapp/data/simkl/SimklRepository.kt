package app.stak.nativeapp.data.simkl

import android.content.Context
import app.stak.nativeapp.data.DatabaseProvider
import app.stak.nativeapp.data.Episode
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.db.SimklDao
import app.stak.nativeapp.data.db.SimklEpisodeEntity
import app.stak.nativeapp.data.db.SimklOutboxEntity
import app.stak.nativeapp.data.db.SimklPlaybackEntity
import app.stak.nativeapp.data.db.SimklSnapshotEntity
import app.stak.nativeapp.data.library.JellyfinJournal
import app.stak.nativeapp.data.net.SimklClient
import app.stak.nativeapp.data.rules.toMedia
import app.stak.nativeapp.data.tracking.JournalEntry
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class SimklConnectUi(val code: String, val completeUri: String, val expiresAt: Long, val intervalSeconds: Long)

data class SimklState(
    val configured: Boolean = false,
    val connected: Boolean = false,
    val profile: SimklProfile? = null,
    val connecting: SimklConnectUi? = null,
    val syncing: Boolean = false,
    val syncError: String? = null,
    val needsReauth: Boolean = false,
    val lastSyncedAt: Long = 0,
    val pendingWrites: Int = 0,
    val statsLoading: Boolean = false,
    val rewatchEnabled: Boolean = false,
    val backfillBusy: Boolean = false,
    val backfillSummary: String? = null,
)

data class BackfillOutcome(val history: BackfillRunResult, val watchlist: WatchlistImportResult)

class SimklRepository(
    private val client: SimklClient,
    private val settings: SimklSettings,
    private val dao: SimklDao,
    private val clock: () -> Long = System::currentTimeMillis,
    private val historyLoader: suspend () -> List<JournalEntry> = { JellyfinJournal.load() },
    private val localWatchlistLoader: suspend () -> List<MediaItem> = { emptyList() },
    private val sleeper: suspend (Long) -> Unit = { delay(it) },
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val jellyfinRecentLoader: suspend (Long) -> List<JournalEntry> = { JellyfinJournal.loadRecent(it) },
    private val jellyfinConnected: () -> Boolean = { runCatching { NativeRuntime.settings.jellyfinConnected }.getOrDefault(false) },
) {
    private val auth = SimklAuth(client, settings, clock)
    private val gateway = SimklGateway(client, auth)
    private val mirrorMutex = Mutex()
    private var lastQuietSync = 0L
    private val syncMutex = Mutex()
    private val writeMutex = Mutex()
    private var connectJob: Job? = null
    private var syncJob: Job? = null

    private val _state = MutableStateFlow(
        SimklState(
            configured = client.configured,
            connected = auth.hasTokens(),
            rewatchEnabled = settings.rewatchEnabled,
        )
    )
    val state: StateFlow<SimklState> = _state.asStateFlow()

    val items: Flow<List<SimklItem>> = dao.observeItems().map { rows -> rows.map { it.toDomain() } }
    val episodes: Flow<List<SimklEpisodeEntity>> = dao.observeEpisodes()
    /** Watched-state bridge only; watchlist-only changes that carry no watched state do not emit. */
    val trackingEntities: Flow<List<app.stak.nativeapp.data.db.TrackingEntity>> = combine(dao.observeItems(), dao.observeEpisodes()) { itemRows, episodeRows ->
        simklTrackingEntities(itemRows.map { it.toDomain() }, episodeRows, "simkl")
    }.distinctUntilChanged()
    val playback: Flow<List<SimklPlayback>> = dao.observePlayback().map { rows -> rows.map { it.toDomain() } }
    val profile: Flow<SimklProfile?> = dao.observeProfile().map { it?.toDomain() }
    val stats: Flow<SimklStats?> = dao.observeStats().map { it?.toDomain() }
    val lists: Flow<List<SimklListSummary>> = dao.observeLists().map { rows -> rows.map { it.toDomain() } }
    val outbox: Flow<List<SimklOutboxEntity>> = dao.observeOutbox()
    fun listItems(listId: Long): Flow<List<SimklListItem>> = dao.observeListItems(listId).map { rows -> rows.map { it.toDomain() } }

    init {
        scope.launch {
            runCatching {
                dao.observeProfile().collect { row ->
                    _state.update { it.copy(profile = row?.toDomain(), connected = auth.hasTokens() && !it.needsReauth) }
                }
            }
        }
        scope.launch {
            runCatching {
                dao.observeOutbox().collect { rows ->
                    _state.update { it.copy(pendingWrites = rows.count { row -> row.state != "done" }) }
                }
            }
        }
        scope.launch {
            runCatching {
                dao.snapshot()?.let { snapshot -> _state.update { it.copy(lastSyncedAt = snapshot.savedAt) } }
            }
        }
    }

    // ---------------------------------------------------------------- Connection lifecycle

    fun connect() {
        if (!client.configured) {
            _state.update { it.copy(syncError = "Simkl is not configured in this build (missing SIMKL_CLIENT_ID).") }
            return
        }
        if (_state.value.connecting != null) return
        connectJob?.cancel()
        connectJob = scope.launch {
            try {
                val device = auth.startDeviceFlow()
                var interval = device.interval.coerceAtLeast(1)
                val expiresAt = clock() + device.expiresIn * 1000L
                _state.update {
                    it.copy(
                        connecting = SimklConnectUi(device.userCode, device.verificationUriComplete, expiresAt, interval),
                        syncError = null, needsReauth = false,
                    )
                }
                while (isActive && clock() < expiresAt + 5000L) {
                    sleeper(interval * 1000L)
                    when (val poll = auth.pollDevice(device.deviceCode)) {
                        SimklPollResult.Pending -> Unit
                        SimklPollResult.SlowDown -> {
                            interval += 5
                            _state.update { s -> s.copy(connecting = s.connecting?.copy(intervalSeconds = interval)) }
                        }
                        SimklPollResult.Expired -> {
                            _state.update { it.copy(connecting = null, syncError = "The Simkl sign-in code expired. Start again.") }
                            return@launch
                        }
                        SimklPollResult.InvalidClient -> {
                            _state.update { it.copy(connecting = null, syncError = "Simkl rejected this app's client ID.") }
                            return@launch
                        }
                        is SimklPollResult.Tokens -> {
                            _state.update { it.copy(connecting = null, connected = true, needsReauth = false, syncError = null) }
                            performSyncInternal(force = true)
                            return@launch
                        }
                    }
                }
                _state.update { it.copy(connecting = null, syncError = "The Simkl sign-in code expired. Start again.") }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _state.update { it.copy(connecting = null, syncError = simklMessage(error)) }
            }
        }
    }

    fun cancelConnect() {
        connectJob?.cancel()
        connectJob = null
        _state.update { it.copy(connecting = null) }
    }

    fun disconnect() {
        connectJob?.cancel()
        connectJob = null
        scope.launch {
            runCatching { auth.revokeAndClear() }
            clearLocalData()
            _state.value = SimklState(
                configured = client.configured,
                connected = false,
                rewatchEnabled = settings.rewatchEnabled,
            )
        }
    }

    private suspend fun clearLocalData() {
        dao.clearOutbox()
        dao.clearPlayback()
        dao.clearListItems()
        dao.clearLists()
        dao.clearEpisodes()
        dao.clearItems()
        dao.clearProfile()
        dao.clearStats()
        dao.clearSnapshot()
    }

    fun clearMessage() = _state.update { it.copy(syncError = null) }

    fun setRewatchEnabled(enabled: Boolean) {
        val plan = _state.value.profile?.plan ?: SimklPlan.FREE
        if (enabled && !plan.supportsRewatch) {
            _state.update { it.copy(syncError = "Rewatch tracking requires Simkl PRO or VIP.") }
            return
        }
        settings.rewatchEnabled = enabled
        _state.update { it.copy(rewatchEnabled = enabled) }
    }

    // ---------------------------------------------------------------- Sync

    fun syncIfStale() {
        if (!auth.hasTokens() || !client.configured) return
        if (clock() - settings.lastSyncAttempt < SYNC_THROTTLE_MS) return
        launchSync(force = false)
    }

    fun syncNow() {
        if (!auth.hasTokens()) return
        launchSync(force = true)
    }

    private fun launchSync(force: Boolean, quiet: Boolean = false) {
        if (syncJob?.isActive == true) return
        syncJob = scope.launch { performSyncInternal(force, quiet) }
    }

    /** Delta sync triggered by playback/session events: no spinner, no error banner flicker. */
    fun syncQuietly() {
        if (!auth.hasTokens() || !client.configured) return
        if (syncJob?.isActive == true) return
        val now = clock()
        if (now - lastQuietSync < 3_000L) return
        lastQuietSync = now
        syncJob = scope.launch { performSyncInternal(force = true, quiet = true) }
    }

    internal suspend fun performSyncInternal(force: Boolean, quiet: Boolean = false) {
        if (!auth.hasTokens()) return
        if (!force && clock() - settings.lastSyncAttempt < SYNC_THROTTLE_MS) return
        syncMutex.withLock {
            if (!quiet) _state.update { it.copy(syncing = true, syncError = null) }
            try {
                settings.lastSyncAttempt = clock()
                doSync()
                _state.update {
                    if (quiet) it.copy(syncError = null, needsReauth = false, lastSyncedAt = clock())
                    else it.copy(syncing = false, syncError = null, needsReauth = false, lastSyncedAt = clock())
                }
            } catch (cancelled: CancellationException) {
                _state.update { it.copy(syncing = false) }
                throw cancelled
            } catch (error: Exception) {
                val reauth = error is SimklError.NeedsReauth || error is SimklError.InsufficientScope
                _state.update {
                    it.copy(
                        syncing = false,
                        needsReauth = it.needsReauth || reauth,
                        syncError = if (quiet) it.syncError else simklMessage(error),
                    )
                }
            }
        }
    }

    private suspend fun doSync() {
        val newActivities = gateway.read { token -> client.activities(token) }
        val newRaw = newActivities.toString()
        val snapshot = dao.snapshot()
        val initial = snapshot == null || !snapshot.phase1Done || snapshot.activitiesJson == null
        val changes = if (initial) SimklActivityChanges(true, true, true, true, true, true, true)
        else simklActivityChanges(snapshot!!.activitiesJson, newActivities)

        if (initial || changes.settings || dao.profile() == null) {
            val obj = gateway.read { token -> client.settings(token) }
            val profile = SimklParser.parseSettings(obj, clock())
            dao.upsertProfile(profile.toEntity())
            _state.update { it.copy(profile = profile) }
            if (!profile.plan.supportsCustomLists) {
                dao.clearListItems()
                dao.clearLists()
            }
        }

        if (initial) {
            for ((type, kind) in listOf("shows" to SimklKind.TV, "movies" to SimklKind.MOVIE, "anime" to SimklKind.ANIME)) {
                val items = gateway.read { token -> fetchItemsResilient(token, type, dateFrom = null, initial = true, kindHint = kind) }
                replaceTypeItems(kind, items)
            }
            val playback = gateway.read { token -> client.playback(token) }
            replacePlayback(SimklParser.parsePlayback(playback, clock()))
            dao.upsertSnapshot(SimklSnapshotEntity(activitiesJson = newRaw, savedAt = clock(), phase1Done = true))
            if ((_state.value.profile ?: dao.profile()?.toDomain())?.plan?.supportsCustomLists == true) {
                runCatching { refreshListsInternal() }
            }
            return
        }

        val oldAll = snapshot!!.activitiesJson?.let { raw ->
            runCatching { JsonParser.parseString(raw).asJsonObject.get("all")?.asString }.getOrNull()
        }
        if (changes.watchlist && oldAll != null) {
            val obj = gateway.read { token ->
                client.allItems(
                    token, dateFrom = oldAll, extended = "full", includeAllEpisodes = true,
                    episodeWatchedAt = true, nextWatchInfo = true, memos = true,
                )
            }
            mergeItems(SimklParser.parseItems(obj, firstSeenAt = clock()))
        }
        if (changes.removedFromList) {
            val obj = gateway.read { token -> client.idsOnly(token) }
            val present = SimklParser.parseItems(obj, firstSeenAt = clock(), idsOnly = true).map { it.simklId }.toSet()
            val missing = dao.items().map { it.simklId }.filter { it !in present }
            if (missing.isNotEmpty()) {
                dao.deleteEpisodesForItems(missing)
                dao.deleteItems(missing)
            }
        }
        if (changes.ratings && oldAll != null) {
            val obj = gateway.read { token -> client.ratingsDelta(token, oldAll) }
            val rows = SimklParser.parseRatings(obj)
            val local = dao.items().map { it.toDomain() }
            for ((ids, rating) in rows) {
                val match = local.firstOrNull { it.matches(ids) } ?: continue
                dao.updateRating(match.simklId, rating, if (rating == null) null else clock())
            }
        }
        if (changes.playback) {
            val playback = gateway.read { token -> client.playback(token) }
            replacePlayback(SimklParser.parsePlayback(playback, clock()))
        }
        if (changes.customLists) {
            runCatching { refreshListsInternal() }
        }
        dao.upsertSnapshot(SimklSnapshotEntity(activitiesJson = newRaw, savedAt = clock(), phase1Done = true))
    }

    private suspend fun fetchItemsResilient(token: String, type: String, dateFrom: String?, initial: Boolean, kindHint: SimklKind): List<SimklItem> {
        val parse = { obj: JsonObject -> SimklParser.parseItems(obj, kindHint = kindHint, firstSeenAt = clock()) }
        return try {
            val obj = client.allItems(
                token, type = type, dateFrom = dateFrom, extended = "full",
                includeAllEpisodes = initial, episodeWatchedAt = true, nextWatchInfo = true, memos = true,
            )
            parse(obj)
        } catch (error: SimklError.Api) {
            if (!error.message.orEmpty().contains("Too many", ignoreCase = true) && error.error != "max_items") throw error
            val statuses = if (type == "movies") listOf("plantowatch", "completed", "dropped")
            else listOf("watching", "plantowatch", "hold", "completed", "dropped")
            statuses.flatMap { status ->
                val obj = client.allItems(
                    token, type = type, status = status, dateFrom = dateFrom, extended = "full",
                    includeAllEpisodes = initial, episodeWatchedAt = true, nextWatchInfo = true, memos = true,
                )
                parse(obj)
            }.distinctBy { it.simklId }
        }
    }

    private suspend fun replaceTypeItems(kind: SimklKind, items: List<SimklItem>) {
        val existing = dao.items().filter { it.kind == kind.name }.map { it.simklId }
        val incoming = items.map { it.simklId }.toSet()
        val gone = existing.filter { it !in incoming }
        if (gone.isNotEmpty()) {
            dao.deleteEpisodesForItems(gone)
            dao.deleteItems(gone)
        }
        for (item in items) {
            dao.upsertItem(item.toEntity())
            dao.deleteEpisodesFor(item.simklId)
            if (item.episodes.isNotEmpty()) dao.upsertEpisodes(item.episodes.map { it.toEntity(item.simklId) })
        }
    }

    private suspend fun mergeItems(items: List<SimklItem>) {
        val placeholders = dao.items().filter { it.simklId < 0 }.map { it.toDomain() }
        for (item in items) {
            val matchedPlaceholders = placeholders.filter { ph ->
                item.matches(ph.ids) || (ph.title.equals(item.title, ignoreCase = true) &&
                    (ph.year == null || item.year == null || ph.year == item.year))
            }
            matchedPlaceholders.forEach {
                dao.deleteEpisodesFor(it.simklId)
                dao.deleteItem(it.simklId)
            }
            dao.upsertItem(item.toEntity())
            dao.deleteEpisodesFor(item.simklId)
            if (item.episodes.isNotEmpty()) dao.upsertEpisodes(item.episodes.map { it.toEntity(item.simklId) })
        }
    }

    private suspend fun replacePlayback(rows: List<SimklPlayback>) {
        dao.clearPlayback()
        if (rows.isNotEmpty()) dao.upsertPlayback(rows.map { it.toEntity() })
    }

    // ---------------------------------------------------------------- Writes

    private fun JsonObject.putMedia(media: MediaItem, item: SimklItem? = null) {
        add("ids", buildIds(media, item))
        if (media.name.isNotBlank()) addProperty("title", media.name)
        media.year?.toIntOrNull()?.let { addProperty("year", it) }
    }

    private fun mediaObject(media: MediaItem, item: SimklItem? = null): JsonObject = JsonObject().apply { putMedia(media, item) }

    private fun listKey(item: SimklItem?, media: MediaItem): String = when {
        item?.kind == SimklKind.MOVIE -> "movies"
        item?.kind == SimklKind.ANIME -> "anime"
        media.isSeries -> "shows"
        else -> "movies"
    }

    private fun historyKey(item: SimklItem?, media: MediaItem): String = if (item?.kind == SimklKind.MOVIE || !media.isSeries) "movies" else "shows"

    private suspend fun resolveItem(media: MediaItem): SimklItem? = dao.items().map { it.toDomain() }.matchFor(media)

    /** Look up the cached Simkl item for a title without collecting any repository flow. */
    suspend fun cachedItemFor(media: MediaItem): SimklItem? = resolveItem(media)

    /** Snapshot of every cached Simkl item for batch identity matching (Jellyfin mirror). */
    suspend fun cachedItemsSnapshot(): List<SimklItem> = dao.items().map { it.toDomain() }

    /** Whether one episode is watched in the local Simkl cache (used by the Jellyfin mirror). */
    suspend fun cachedEpisodeWatched(simklId: Long, season: Int, episode: Int): Boolean =
        dao.episodesFor(simklId).any { it.season == season && it.episode == episode && it.watchedAt != null }

    /** Watched (season, episode) pairs for every show in the local Simkl cache. */
    suspend fun cachedWatchedEpisodesSnapshot(): Map<Long, Set<Pair<Int, Int>>> =
        dao.allEpisodes().filter { it.watchedAt != null }.groupBy { it.simklId }
            .mapValues { (_, rows) -> rows.map { it.season to it.episode }.toSet() }

    private fun nextCode(season: Int, episode: Int): String = "S%02dE%02d".format(season, episode)

    private fun tombstones(): Map<String, Long> = parseUnwatchTombstones(settings.unwatchTombstones)

    /** Record an app-initiated unwatch/remove so the Jellyfin catch-up does not undo it. */
    private fun recordUnwatch(media: MediaItem, season: Int? = null, episode: Int? = null) {
        val now = clock()
        val base = unwatchTombstoneBase(media)
        val keys = when {
            season == null -> listOf(base)
            episode == null -> listOf("$base:s$season")
            else -> listOf("$base:s$season", "$base:$season:$episode")
        }
        val map = HashMap(tombstones())
        var changed = false
        for (key in keys) {
            if ((map[key] ?: 0L) < now) {
                map[key] = now
                changed = true
            }
        }
        if (changed) settings.unwatchTombstones = encodeUnwatchTombstones(map)
    }

    /**
     * Catch up Jellyfin played items missed while the app was closed/backgrounded. Only recent
     * plays (from the saved checkpoint, or the last 7 days on first run) are imported; app-initiated
     * unwatch tombstones win until Jellyfin records a newer play. The checkpoint advances only past
     * entries that were processed (or already matched), so a failure is retried next time.
     */
    suspend fun reconcileRecentJellyfinWatched(now: Long = clock()): Int = mirrorMutex.withLock {
        if (!auth.hasTokens() || !client.configured) return@withLock 0
        if (!jellyfinConnected()) return@withLock 0
        val checkpoint = settings.jellyfinMirrorCheckpoint
        val cutoff = if (checkpoint > 0L) checkpoint else now - RECENT_JELLYFIN_WINDOW_MS
        val entries = runCatching { jellyfinRecentLoader(cutoff) }.getOrNull() ?: return@withLock 0
        val played = entries.filter { it.played && it.watchedAt != null && it.watchedAt > cutoff }.sortedBy { it.watchedAt }
        if (played.isEmpty()) {
            settings.jellyfinMirrorCheckpoint = maxOf(checkpoint, now)
            return@withLock 0
        }
        val items = cachedItemsSnapshot()
        val watchedEpisodes = cachedWatchedEpisodesSnapshot()
        val tombstones = tombstones()
        var imported = 0
        var lastProcessed = cutoff
        var failed = false
        for (entry in played) {
            val media = entry.media
            val watchedAt = entry.watchedAt ?: continue
            if (media.isSeries) {
                val season = media.season ?: continue
                val episode = media.episode ?: continue
                if (isUnwatchSuppressed(tombstones, media, season, episode, watchedAt)) {
                    lastProcessed = maxOf(lastProcessed, watchedAt)
                    continue
                }
                val item = items.matchFor(media)
                if (item != null && (season to episode) in watchedEpisodes[item.simklId].orEmpty()) {
                    lastProcessed = maxOf(lastProcessed, watchedAt)
                    continue
                }
                if (!setEpisodeWatched(media, season, episode, true, watchedAt)) {
                    failed = true
                    break
                }
                imported++
                lastProcessed = maxOf(lastProcessed, watchedAt)
            } else {
                if (isUnwatchSuppressed(tombstones, media, null, null, watchedAt)) {
                    lastProcessed = maxOf(lastProcessed, watchedAt)
                    continue
                }
                val item = items.matchFor(media)
                if (item?.status == "completed") {
                    lastProcessed = maxOf(lastProcessed, watchedAt)
                    continue
                }
                if (!setMovieWatched(media, true, watchedAt = watchedAt)) {
                    failed = true
                    break
                }
                imported++
                lastProcessed = maxOf(lastProcessed, watchedAt)
            }
        }
        if (!failed) {
            val next = maxOf(lastProcessed, now - 60_000L)
            settings.jellyfinMirrorCheckpoint = maxOf(checkpoint, minOf(next, now))
        } else if (lastProcessed > checkpoint) {
            settings.jellyfinMirrorCheckpoint = lastProcessed
        }
        imported
    }

    private fun advanceNext(current: String?, season: Int, episode: Int, watchedCount: Int, totalEpisodes: Int): String? {
        if (totalEpisodes > 0 && watchedCount >= totalEpisodes) return null
        val cur = parseNextEpisode(current)
        if (cur == null) return nextCode(season, episode + 1)
        return if (season > cur.season || (season == cur.season && episode >= cur.episode)) nextCode(season, episode + 1) else current
    }

    private fun retreatNext(current: String?, season: Int, episode: Int): String {
        val cur = parseNextEpisode(current) ?: return nextCode(season, episode)
        return if (season < cur.season || (season == cur.season && episode < cur.episode)) nextCode(season, episode) else current ?: nextCode(season, episode)
    }

    private suspend fun playbackRowsFor(item: SimklItem?, media: MediaItem, season: Int? = null, episode: Int? = null): List<SimklPlaybackEntity> {
        val ids = simklIdsOf(media)
        return dao.playback().filter { row ->
            val sameTitle = (item != null && row.simklId == item.simklId) || playbackMatchesMedia(row.idsJson, ids)
            if (!sameTitle) return@filter false
            if (season != null && episode != null) row.season == season && row.episode == episode else true
        }
    }

    private suspend fun clearPlaybackFor(item: SimklItem?, media: MediaItem, season: Int? = null, episode: Int? = null) {
        val stale = playbackRowsFor(item, media, season, episode)
        stale.forEach { deletePlayback(it.playbackId) }
    }

    private fun optimisticItem(media: MediaItem, status: String, now: Long): SimklItem {
        val ids = simklIdsOf(media)
        val key = ids.imdb ?: ids.tmdb ?: media.mediaKey
        val negativeId = -(kotlin.math.abs(key.hashCode().toLong()).coerceAtLeast(1L))
        return SimklItem(
            simklId = negativeId,
            kind = if (media.isSeries) SimklKind.TV else SimklKind.MOVIE,
            title = media.name,
            year = media.year?.toIntOrNull(),
            poster = media.poster,
            ids = ids.copy(simkl = null),
            status = status,
            addedToWatchlistAt = now,
            updatedAt = now,
        )
    }

    private suspend fun enqueueAndFlush(
        kind: String, method: String, path: String,
        query: Map<String, String?> = emptyMap(),
        body: JsonObject? = null, coalesceKey: String? = null, label: String? = null,
    ): Boolean {
        val queryJson = query.takeIf { it.isNotEmpty() }?.let { q ->
            JsonObject().apply { q.forEach { (key, value) -> if (value != null) addProperty(key, value) } }.toString()
        }
        if (coalesceKey != null) dao.deleteOutboxByKey(coalesceKey)
        dao.insertOutbox(
            SimklOutboxEntity(
                kind = kind, method = method, path = path, queryJson = queryJson,
                bodyJson = body?.toString(), coalesceKey = coalesceKey, createdAt = clock(), label = label,
            )
        )
        return flushOutbox()
    }

    private suspend fun executeRow(row: SimklOutboxEntity): JsonElement {
        val query: Map<String, String> = row.queryJson?.let { raw ->
            val parsed = runCatching { JsonParser.parseString(raw).asJsonObject }.getOrNull()
            parsed?.entrySet()?.associate { entry -> entry.key to entry.value.asString } ?: emptyMap()
        } ?: emptyMap()
        val body = row.bodyJson?.let { raw -> runCatching { JsonParser.parseString(raw).asJsonObject }.getOrNull() }
        return gateway.write { token -> client.call(row.method, row.path, query, body, token) }
    }

    private suspend fun flushOutbox(): Boolean = writeMutex.withLock {
        val rows = dao.outbox().filter { it.state == "pending" }
        if (rows.isEmpty()) return@withLock true
        var allOk = true
        var processedAny = false
        for (row in rows) {
            try {
                val result = executeRow(row)
                applyWriteResult(row, result)
                dao.deleteOutbox(row.id)
                processedAny = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (first: Exception) {
                var error: Exception = first
                val api = first as? SimklError.Api
                if (api != null && api.code == 404 && row.kind == "delete_playback") {
                    dao.deleteOutbox(row.id)
                    processedAny = true
                    continue
                }
                if (api != null && api.code == 400 && api.error == "rate_limit") {
                    sleeper(2000)
                    try {
                        val result = executeRow(row)
                        applyWriteResult(row, result)
                        dao.deleteOutbox(row.id)
                        processedAny = true
                        continue
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (second: Exception) {
                        error = second
                    }
                }
                val message = simklMessage(error)
                dao.updateOutbox(row.copy(attempts = row.attempts + 1, state = "failed", lastError = message))
                _state.update {
                    it.copy(
                        syncError = message,
                        needsReauth = it.needsReauth || error is SimklError.NeedsReauth || error is SimklError.InsufficientScope,
                    )
                }
                allOk = false
                break
            }
        }
        if (processedAny) {
            runCatching { performSyncInternal(force = true, quiet = true) }
        }
        allOk
    }

    /** Apply what the write response already tells us; the follow-up delta sync reconciles the rest. */
    private suspend fun applyWriteResult(row: SimklOutboxEntity, result: JsonElement) {
        if (!result.isJsonObject) return
        val obj = result.asJsonObject
        val body = row.bodyJson?.let { runCatching { JsonParser.parseString(it).asJsonObject }.getOrNull() } ?: return
        when (row.kind) {
            "rating" -> {
                for (key in listOf("movies", "shows", "anime")) {
                    val array = body.get(key)?.takeIf { it.isJsonArray }?.asJsonArray ?: continue
                    for (el in array) {
                        val rowObj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                        val ids = SimklParser.parseIds(rowObj.getAsJsonObject("ids"))
                        val match = dao.items().map { it.toDomain() }.firstOrNull { it.matches(ids) } ?: continue
                        val rating = if (row.path.endsWith("/remove")) null else runCatching { rowObj.get("rating")?.asInt }.getOrNull()
                        dao.updateRating(match.simklId, rating, if (rating == null) null else clock())
                    }
                }
            }
            "status" -> {
                for (key in listOf("movies", "shows")) {
                    val array = body.get(key)?.takeIf { it.isJsonArray }?.asJsonArray ?: continue
                    for (el in array) {
                        val rowObj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                        val ids = SimklParser.parseIds(rowObj.getAsJsonObject("ids"))
                        val to = rowObj.get("to")?.takeIf { it.isJsonPrimitive }?.asString
                        val match = dao.items().map { it.toDomain() }.firstOrNull { it.matches(ids) } ?: continue
                        if (to != null) dao.updateStatus(match.simklId, to)
                    }
                }
            }
            "memo" -> {
                for (key in listOf("movies", "shows")) {
                    val array = body.get(key)?.takeIf { it.isJsonArray }?.asJsonArray ?: continue
                    for (el in array) {
                        val rowObj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                        val ids = SimklParser.parseIds(rowObj.getAsJsonObject("ids"))
                        val match = dao.items().map { it.toDomain() }.firstOrNull { it.matches(ids) } ?: continue
                        val memo = rowObj.getAsJsonObject("memo")
                        dao.updateMemo(match.simklId, memo?.get("text")?.takeIf { it.isJsonPrimitive }?.asString, memo?.get("is_private")?.takeIf { it.isJsonPrimitive }?.asBoolean ?: false)
                    }
                }
            }
            "delete_playback" -> Unit
            "list_create", "list_update", "list_delete", "list_add", "list_remove", "favorite", "unfavorite" -> Unit
        }
    }

    private suspend fun postItemStatus(media: MediaItem, item: SimklItem?, status: String): Boolean {
        val key = listKey(item, media)
        val body = JsonObject().apply {
            add(key, JsonArray().apply {
                add(JsonObject().apply { addProperty("to", status); putMedia(media, item) })
            })
        }
        return enqueueAndFlush(kind = "status", method = "POST", path = "/sync/add-to-list", body = body, coalesceKey = "status:${item?.simklId ?: media.mediaKey}")
    }

    suspend fun setMovieWatched(media: MediaItem, watched: Boolean, keepOnWatchlist: Boolean = true, watchedAt: Long? = null): Boolean {
        val item = resolveItem(media)
        val oldItem = item
        if (item != null) {
            dao.updateStatus(item.simklId, if (watched) "completed" else if (keepOnWatchlist) "plantowatch" else null)
            dao.updateLastWatched(item.simklId, if (watched) (watchedAt ?: clock()) else item.lastWatchedAt)
        }
        val body = JsonObject().apply {
            add("movies", JsonArray().apply {
                add(mediaObject(media, item).apply { watchedAt?.let { addProperty("watched_at", SimklTime.iso(it)) } })
            })
        }
        var ok = enqueueAndFlush(
            kind = "history", method = "POST",
            path = if (watched) "/sync/history" else "/sync/history/remove",
            query = if (watched) mapOf("skip_auto_watching" to "yes") else emptyMap(),
            body = body, coalesceKey = "movie_watch:${item?.simklId ?: media.mediaKey}",
        )
        if (ok && !watched && keepOnWatchlist) {
            val addBody = JsonObject().apply {
                add("movies", JsonArray().apply { add(JsonObject().apply { addProperty("to", "plantowatch"); putMedia(media, item) }) })
            }
            ok = enqueueAndFlush(kind = "status", method = "POST", path = "/sync/add-to-list", body = addBody, coalesceKey = "status:${item?.simklId ?: media.mediaKey}")
        }
        if (!ok && oldItem != null) {
            dao.upsertItem(oldItem.toEntity())
        }
        if (ok && watched && oldItem?.status == "plantowatch") {
            // Skip-auto-watching must never leave a watched title on Plan to Watch.
            ok = postItemStatus(media, oldItem, "completed")
        }
        if (ok && watched) clearPlaybackFor(item, media)
        if (ok && !watched) recordUnwatch(media)
        return ok
    }

    suspend fun setEpisodeWatched(media: MediaItem, season: Int, episode: Int, watched: Boolean, watchedAt: Long? = null): Boolean {
        val item = resolveItem(media)
        val oldItem = item
        val now = clock()
        val stamp = if (watched) (watchedAt ?: now) else null
        val oldEpisode = item?.let { runCatching { dao.episodesFor(it.simklId).firstOrNull { ep -> ep.season == season && ep.episode == episode } }.getOrNull() }
        val placeholder = if (item == null && watched) {
            optimisticItem(media, "watching", now).copy(
                watchedEpisodes = 1,
                nextToWatch = nextCode(season, episode + 1),
                lastWatchedAt = now,
            )
        } else null
        val targetId = item?.simklId ?: placeholder?.simklId
        var optimisticStatus: String? = null
        if (item != null) {
            dao.upsertEpisodes(listOf(SimklEpisodeEntity(item.simklId, season, episode, stamp, oldEpisode?.title)))
            val watchedCount = dao.episodesFor(item.simklId).count { it.watchedAt != null }
            val newStatus = when {
                watched && item.totalEpisodes > 0 && watchedCount >= item.totalEpisodes -> "completed"
                watched && (item.status == null || item.status == "plantowatch") -> "watching"
                !watched && item.status == "completed" -> if (watchedCount > 0) "watching" else item.status
                else -> item.status
            }
            optimisticStatus = newStatus
            val newNext = when {
                newStatus == "completed" -> null
                watched -> advanceNext(item.nextToWatch, season, episode, watchedCount, item.totalEpisodes)
                else -> retreatNext(item.nextToWatch, season, episode)
            }
            dao.updateWatchState(item.simklId, newStatus, watchedCount, newNext, if (watched) stamp else item.lastWatchedAt)
        } else if (placeholder != null && targetId != null) {
            dao.upsertItem(placeholder.toEntity())
            dao.upsertEpisodes(listOf(SimklEpisodeEntity(targetId, season, episode, stamp, null)))
        }
        val body = JsonObject().apply {
            add("shows", JsonArray().apply {
                add(mediaObject(media, item).apply {
                    addProperty("use_tmdb_seasons", true)
                    add("seasons", JsonArray().apply {
                        add(JsonObject().apply {
                            addProperty("number", season)
                            add("episodes", JsonArray().apply {
                                add(JsonObject().apply {
                                    addProperty("number", episode)
                                    watchedAt?.let { addProperty("watched_at", SimklTime.iso(it)) }
                                })
                            })
                        })
                    })
                })
            })
        }
        var ok = enqueueAndFlush(
            kind = "history", method = "POST",
            path = if (watched) "/sync/history" else "/sync/history/remove",
            query = if (watched) mapOf("skip_auto_watching" to "yes") else emptyMap(),
            body = body, coalesceKey = "episode:${item?.simklId ?: media.mediaKey}:$season:$episode",
        )
        if (!ok) {
            if (item != null) {
                dao.upsertItem(item.toEntity())
                if (oldEpisode != null) dao.upsertEpisodes(listOf(oldEpisode)) else dao.deleteEpisode(item.simklId, season, episode)
            } else if (placeholder != null) {
                dao.deleteEpisodesFor(placeholder.simklId)
                dao.deleteItem(placeholder.simklId)
            }
        } else {
            if (watched && oldItem?.status == "plantowatch" && optimisticStatus != null) {
                ok = postItemStatus(media, oldItem, optimisticStatus)
            }
            if (watched) clearPlaybackFor(item, media, season, episode) else recordUnwatch(media, season, episode)
        }
        return ok
    }

    suspend fun setSeasonWatched(media: MediaItem, season: Int, watched: Boolean, episodes: List<Episode> = emptyList(), watchedAt: Long? = null): Boolean {
        val item = resolveItem(media)
        val oldItem = item
        val now = clock()
        val stamp = if (watched) (watchedAt ?: now) else null
        val oldEpisodes = item?.let { dao.episodesFor(it.simklId) }.orEmpty()
        val placeholder = if (item == null && watched) optimisticItem(media, "watching", now) else null
        val targetId = item?.simklId ?: placeholder?.simklId
        var seasonStatus: String? = null
        if (targetId != null) {
            val currentRows = dao.episodesFor(targetId)
            val existing = currentRows.associateBy { it.season to it.episode }
            val numbers = (episodes.filter { it.season == season }.map { it.episode } + currentRows.filter { it.season == season }.map { it.episode }).distinct().sorted()
            if (numbers.isNotEmpty()) {
                dao.upsertEpisodes(numbers.map { number ->
                    val old = existing[season to number]
                    SimklEpisodeEntity(targetId, season, number, if (watched) stamp else null, old?.title)
                })
            }
            val rows = dao.episodesFor(targetId)
            val watchedCount = rows.count { it.watchedAt != null }
            val watchedPairs = rows.filter { it.watchedAt != null }.map { it.season to it.episode }.toSet()
            val derivedNext = if (episodes.isNotEmpty()) {
                nextEpisodeFor(episodes.map { ep -> ep.copy(watched = (ep.season to ep.episode) in watchedPairs) }, fallback = null)?.code
            } else if (watched) {
                val total = oldItem?.totalEpisodes ?: 0
                if (total > 0 && watchedCount >= total) null else nextCode(season + 1, 1)
            } else {
                nextCode(season, 1)
            }
            val total = oldItem?.totalEpisodes ?: 0
            val status = when {
                watched && total > 0 && watchedCount >= total -> "completed"
                watched && (oldItem?.status == null || oldItem?.status == "plantowatch") -> "watching"
                !watched && oldItem?.status == "completed" -> if (watchedCount > 0) "watching" else oldItem?.status
                else -> oldItem?.status ?: if (watched) "watching" else null
            }
            val next = if (status == "completed") null else derivedNext
            seasonStatus = status
            if (item != null) {
                dao.updateWatchState(item.simklId, status, watchedCount, next, if (watched) stamp else oldItem?.lastWatchedAt)
            } else if (placeholder != null) {
                dao.upsertItem(placeholder.copy(status = status, watchedEpisodes = watchedCount, nextToWatch = next, lastWatchedAt = if (watched) stamp else null).toEntity())
            }
        }
        val body = JsonObject().apply {
            add("shows", JsonArray().apply {
                add(mediaObject(media, item).apply {
                    addProperty("use_tmdb_seasons", true)
                    add("seasons", JsonArray().apply {
                        add(JsonObject().apply {
                            addProperty("number", season)
                            if (watched && watchedAt != null) addProperty("watched_at", SimklTime.iso(watchedAt))
                        })
                    })
                })
            })
        }
        var ok = enqueueAndFlush(
            kind = "history", method = "POST",
            path = if (watched) "/sync/history" else "/sync/history/remove",
            query = if (watched) mapOf("skip_auto_watching" to "yes") else emptyMap(),
            body = body, coalesceKey = "season:${item?.simklId ?: media.mediaKey}:$season",
        )
        if (!ok) {
            if (item != null) {
                dao.upsertItem(item.toEntity())
                dao.deleteEpisodesFor(item.simklId)
                if (oldEpisodes.isNotEmpty()) dao.upsertEpisodes(oldEpisodes)
            } else if (placeholder != null) {
                dao.deleteEpisodesFor(placeholder.simklId)
                dao.deleteItem(placeholder.simklId)
            }
        } else {
            if (watched && oldItem?.status == "plantowatch" && seasonStatus != null) {
                ok = postItemStatus(media, oldItem, seasonStatus)
            }
            if (watched) {
                val stale = playbackRowsFor(item, media).filter { it.season == season }
                stale.forEach { deletePlayback(it.playbackId) }
            } else {
                recordUnwatch(media, season)
            }
        }
        return ok
    }

    suspend fun setShowWatched(media: MediaItem, watched: Boolean, watchedAt: Long? = null): Boolean {
        val item = resolveItem(media)
        val oldItem = item
        val now = clock()
        val stamp = if (watched) (watchedAt ?: now) else null
        val oldEpisodesForShow = if (watched) item?.let { dao.episodesFor(it.simklId) }.orEmpty() else emptyList()
        if (watched) {
            val placeholder = if (item == null) optimisticItem(media, "completed", now).copy(nextToWatch = null, lastWatchedAt = stamp) else null
            if (item != null) {
                val total = if (item.totalEpisodes > 0) item.totalEpisodes else item.watchedEpisodes
                dao.updateWatchState(item.simklId, "completed", total, null, stamp)
                val rows = dao.episodesFor(item.simklId)
                if (rows.isNotEmpty()) dao.upsertEpisodes(rows.map { it.copy(watchedAt = stamp) })
            } else if (placeholder != null) dao.upsertItem(placeholder.toEntity())
            val body = JsonObject().apply {
                add("shows", JsonArray().apply {
                    add(mediaObject(media, item).apply {
                        addProperty("status", "completed")
                        if (watchedAt != null) addProperty("watched_at", SimklTime.iso(watchedAt))
                    })
                })
            }
            val ok = enqueueAndFlush(kind = "history", method = "POST", path = "/sync/history", body = body, coalesceKey = "show:${item?.simklId ?: media.mediaKey}")
            if (!ok) {
                if (oldItem != null) {
                    dao.upsertItem(oldItem.toEntity())
                    dao.deleteEpisodesFor(oldItem.simklId)
                    if (oldEpisodesForShow.isNotEmpty()) dao.upsertEpisodes(oldEpisodesForShow)
                } else placeholder?.let { dao.deleteItem(it.simklId) }
            } else {
                clearPlaybackFor(item, media)
            }
            return ok
        }
        val oldEpisodes = item?.let { dao.episodesFor(it.simklId) }.orEmpty()
        val watchedRows = oldEpisodes.filter { it.watchedAt != null }
        val seasons = watchedRows.map { it.season }.distinct().sorted()
        if (item == null || seasons.isEmpty()) {
            _state.update { it.copy(syncError = "No watched episodes were found for this show.") }
            return false
        }
        val earliest = watchedRows.minWithOrNull(compareBy({ it.season }, { it.episode }))
        val oldNext = parseNextEpisode(item.nextToWatch)
        val newNext = if (earliest != null && (oldNext == null || earliest.season < oldNext.season || (earliest.season == oldNext.season && earliest.episode < oldNext.episode))) {
            nextCode(earliest.season, earliest.episode)
        } else item.nextToWatch
        val newStatus = if (item.status == "completed") "watching" else item.status
        dao.updateWatchState(item.simklId, newStatus, 0, newNext, null)
        dao.upsertEpisodes(watchedRows.map { it.copy(watchedAt = null) })
        val body = JsonObject().apply {
            add("shows", JsonArray().apply {
                add(mediaObject(media, item).apply {
                    addProperty("use_tmdb_seasons", true)
                    add("seasons", JsonArray().apply { seasons.forEach { s -> add(JsonObject().apply { addProperty("number", s) }) } })
                })
            })
        }
        val ok = enqueueAndFlush(kind = "history", method = "POST", path = "/sync/history/remove", body = body, coalesceKey = "show:${item.simklId}")
        if (!ok) {
            dao.upsertItem(item.toEntity())
            dao.deleteEpisodesFor(item.simklId)
            if (oldEpisodes.isNotEmpty()) dao.upsertEpisodes(oldEpisodes)
        } else recordUnwatch(media)
        return ok
    }

    suspend fun removeFromLibrary(media: MediaItem): Boolean {
        val item = resolveItem(media)
        val key = historyKey(item, media)
        val body = JsonObject().apply { add(key, JsonArray().apply { add(mediaObject(media, item)) }) }
        val ok = enqueueAndFlush(kind = "history", method = "POST", path = "/sync/history/remove", body = body, coalesceKey = "library:${item?.simklId ?: media.mediaKey}")
        if (ok && item != null) {
            dao.deleteEpisodesFor(item.simklId)
            dao.deleteItem(item.simklId)
        }
        if (ok) {
            // Simkl keeps paused playback rows separate from watch history, so clear any matching
            // resume entry too; otherwise the removed title stays in Continue Watching.
            clearPlaybackFor(item, media)
            recordUnwatch(media)
        }
        return ok
    }

    private fun playbackMatchesMedia(idsJson: String, ids: SimklIds): Boolean = runCatching {
        val obj = JsonParser.parseString(idsJson).asJsonObject
        fun field(key: String): String? = obj.get(key)?.takeIf { it.isJsonPrimitive }?.asString
        (ids.imdb != null && field("imdb") == ids.imdb) || (ids.tmdb != null && field("tmdb") == ids.tmdb)
    }.getOrDefault(false)

    suspend fun rate(media: MediaItem, rating: Int?): Boolean {
        require(rating == null || rating in 1..10)
        val item = resolveItem(media)
        val key = listKey(item, media)
        val oldRating = item?.userRating
        val oldRatedAt = item?.userRatedAt
        if (item != null) dao.updateRating(item.simklId, rating, if (rating == null) null else clock())
        val body = JsonObject().apply {
            add(key, JsonArray().apply {
                add(mediaObject(media, item).apply { if (rating != null) addProperty("rating", rating) })
            })
        }
        val ok = enqueueAndFlush(
            kind = "rating", method = "POST",
            path = if (rating == null) "/sync/ratings/remove" else "/sync/ratings",
            body = body, coalesceKey = "rating:${item?.simklId ?: media.mediaKey}",
        )
        if (!ok && item != null) dao.updateRating(item.simklId, oldRating, oldRatedAt)
        return ok
    }

    suspend fun setStatus(media: MediaItem, status: String): Boolean {
        val item = resolveItem(media)
        val oldItem = item
        val placeholder = if (item == null) optimisticItem(media, status, clock()).copy(nextToWatch = if (status == "completed") null else null) else null
        val key = historyKey(item, media)
        if (item != null) {
            if (status == "completed") dao.updateWatchState(item.simklId, status, item.watchedEpisodes, null, item.lastWatchedAt)
            else dao.updateStatus(item.simklId, status)
        } else if (placeholder != null) dao.upsertItem(placeholder.toEntity())
        val body = JsonObject().apply {
            add(key, JsonArray().apply {
                add(JsonObject().apply { addProperty("to", status); putMedia(media, item) })
            })
        }
        val ok = enqueueAndFlush(kind = "status", method = "POST", path = "/sync/add-to-list", body = body, coalesceKey = "status:${item?.simklId ?: media.mediaKey}")
        if (!ok) {
            if (oldItem != null) dao.upsertItem(oldItem.toEntity()) else placeholder?.let { dao.deleteItem(it.simklId) }
        }
        return ok
    }

    suspend fun setMemo(media: MediaItem, text: String, isPrivate: Boolean): Boolean {
        val trimmed = text.trim().take(140)
        val item = resolveItem(media)
        val key = historyKey(item, media)
        val oldText = item?.memoText
        val oldPrivate = item?.memoPrivate ?: false
        if (item != null) dao.updateMemo(item.simklId, trimmed.ifEmpty { null }, isPrivate)
        val status = item?.status ?: "plantowatch"
        val body = JsonObject().apply {
            add(key, JsonArray().apply {
                add(mediaObject(media, item).apply {
                    addProperty("status", status)
                    add("memo", JsonObject().apply { addProperty("text", trimmed); addProperty("is_private", isPrivate) })
                })
            })
        }
        val ok = enqueueAndFlush(
            kind = "memo", method = "POST", path = "/sync/history",
            query = mapOf("skip_auto_watching" to "yes"), body = body, coalesceKey = "memo:${item?.simklId ?: media.mediaKey}",
        )
        if (!ok && item != null) dao.updateMemo(item.simklId, oldText, oldPrivate)
        return ok
    }

    suspend fun editWatchedDate(media: MediaItem, episode: Episode?, dateMillis: Long?): Boolean {
        val item = resolveItem(media)
        val oldLastWatched = item?.lastWatchedAt
        val oldEpisode = if (episode != null && item != null) runCatching {
            dao.episodesFor(item.simklId).firstOrNull { it.season == episode.season && it.episode == episode.episode }
        }.getOrNull() else null
        val target = dateMillis ?: SIMKL_UNKNOWN_DATE_MS
        val stamp = SimklTime.iso(target) ?: SimklTime.iso(SIMKL_UNKNOWN_DATE_MS)
        if (item != null) {
            if (episode == null) dao.updateLastWatched(item.simklId, target)
            else dao.upsertEpisodes(listOf(SimklEpisodeEntity(item.simklId, episode.season, episode.episode, target, oldEpisode?.title)))
        }
        val body = if (episode == null) {
            val key = historyKey(item, media)
            JsonObject().apply {
                add(key, JsonArray().apply { add(mediaObject(media, item).apply { addProperty("watched_at", stamp) }) })
            }
        } else {
            JsonObject().apply {
                add("shows", JsonArray().apply {
                    add(mediaObject(media, item).apply {
                        addProperty("use_tmdb_seasons", true)
                        add("seasons", JsonArray().apply {
                            add(JsonObject().apply {
                                addProperty("number", episode.season)
                                add("episodes", JsonArray().apply {
                                    add(JsonObject().apply { addProperty("number", episode.episode); addProperty("watched_at", stamp) })
                                })
                            })
                        })
                    })
                })
            }
        }
        val coalesce = "date:${item?.simklId ?: media.mediaKey}:${episode?.season ?: 0}:${episode?.episode ?: 0}"
        val ok = enqueueAndFlush(kind = "date", method = "POST", path = "/sync/history/edit-dates", body = body, coalesceKey = coalesce)
        if (!ok && item != null) {
            if (episode == null) dao.updateLastWatched(item.simklId, oldLastWatched)
            else if (oldEpisode != null) dao.upsertEpisodes(listOf(oldEpisode))
            else dao.deleteEpisode(item.simklId, episode.season, episode.episode)
        }
        return ok
    }

    suspend fun deletePlayback(playbackId: Long): Boolean {
        dao.deletePlayback(playbackId)
        return enqueueAndFlush(kind = "delete_playback", method = "DELETE", path = "/sync/playback/$playbackId", coalesceKey = "playback:$playbackId")
    }

    fun retryFailedWrites() {
        scope.launch {
            dao.retryFailedOutbox()
            flushOutbox()
        }
    }

    suspend fun startRewatch(media: MediaItem): Boolean {
        val profile = _state.value.profile ?: dao.profile()?.toDomain()
        if (!settings.rewatchEnabled) {
            _state.update { it.copy(syncError = "Turn on rewatch tracking in Simkl settings first.") }
            return false
        }
        if (profile?.plan?.supportsRewatch != true) {
            _state.update { it.copy(syncError = "Rewatch tracking requires Simkl PRO or VIP.") }
            return false
        }
        val item = resolveItem(media)
        val key = historyKey(item, media)
        val body = JsonObject().apply {
            add(key, JsonArray().apply {
                add(mediaObject(media, item).apply {
                    addProperty("is_rewatch", true)
                    addProperty("rewatch_status", "active")
                })
            })
        }
        return enqueueAndFlush(
            kind = "rewatch", method = "POST", path = "/sync/history",
            query = mapOf("allow_rewatch" to "yes"), body = body,
            coalesceKey = "rewatch:${item?.simklId ?: media.mediaKey}",
        )
    }

    // ---------------------------------------------------------------- Stats

    fun refreshStats() {
        scope.launch {
            val profile = _state.value.profile ?: dao.profile()?.toDomain() ?: return@launch
            _state.update { it.copy(statsLoading = true) }
            try {
                val obj = gateway.read { token -> client.stats(profile.userId, token) }
                val stats = SimklParser.parseStats(obj, clock())
                dao.upsertStats(stats.toEntity())
                _state.update { it.copy(statsLoading = false) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _state.update { it.copy(statsLoading = false, syncError = simklMessage(error)) }
            }
        }
    }

    // ---------------------------------------------------------------- Backfill & migration

    suspend fun previewBackfill(): BackfillPlan {
        val history = historyLoader()
        val localWatchlist = localWatchlistLoader()
        val simklItems = dao.items().map { it.toDomain() }
        val simklEpisodes = dao.allEpisodes().map { SimklEpisodeWatchWithShow(it.simklId, it.season, it.episode, it.watchedAt) }
        return planBackfill(history, localWatchlist, simklItems, simklEpisodes)
    }

    suspend fun runBackfill(plan: BackfillPlan): BackfillOutcome {
        _state.update { it.copy(backfillBusy = true, syncError = null) }
        try {
            var moviesAdded = 0
            var episodesAdded = 0
            var failedBatches = 0
            var firstError: String? = null
            val notFound = mutableListOf<String>()
            for (batch in backfillHistoryBatches(plan)) {
                try {
                    val result = gateway.write { token -> client.postHistory(token, batch, skipAutoWatching = true) }
                    val (movies, episodes, missing) = historyResponseCounts(result)
                    moviesAdded += movies
                    episodesAdded += episodes
                    notFound += missing
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    failedBatches++
                    if (firstError == null) firstError = simklMessage(error)
                }
            }
            var watchlistAdded = 0
            val watchlistNotFound = mutableListOf<String>()
            var watchlistError: String? = null
            for (chunk in plan.localWatchlist.chunked(100)) {
                try {
                    val result = gateway.write { token -> client.addToList(token, watchlistImportBatch(chunk)) }
                    val (added, missing) = addToListResponseCounts(result)
                    watchlistAdded += added
                    watchlistNotFound += missing
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    if (watchlistError == null) watchlistError = simklMessage(error)
                }
            }
            if (moviesAdded + episodesAdded + watchlistAdded > 0 || failedBatches == 0) {
                runCatching { performSyncInternal(force = true) }
            }
            val outcome = BackfillOutcome(
                BackfillRunResult(moviesAdded, episodesAdded, notFound, failedBatches, firstError),
                WatchlistImportResult(watchlistAdded, watchlistNotFound, watchlistError),
            )
            val summary = "Imported ${moviesAdded} movies and ${episodesAdded} episodes from Jellyfin" +
                (if (watchlistAdded > 0) "; added $watchlistAdded titles to Plan to Watch" else "") +
                (if (notFound.isNotEmpty() || watchlistNotFound.isNotEmpty()) "; ${notFound.size + watchlistNotFound.size} could not be matched" else "") +
                (firstError?.let { "; $it" } ?: "")
            val stateJson = JsonObject().apply {
                addProperty("lastRunAt", clock())
                addProperty("movies", moviesAdded)
                addProperty("episodes", episodesAdded)
                addProperty("watchlist", watchlistAdded)
                addProperty("notFound", notFound.size + watchlistNotFound.size)
            }.toString()
            settings.backfillState = stateJson
            _state.update { it.copy(backfillBusy = false, backfillSummary = summary) }
            return outcome
        } catch (cancelled: CancellationException) {
            _state.update { it.copy(backfillBusy = false) }
            throw cancelled
        } catch (error: Exception) {
            _state.update { it.copy(backfillBusy = false, syncError = simklMessage(error)) }
            throw error
        }
    }

    // ---------------------------------------------------------------- Calendar (public v2 CDN files)

    private val calendarCache = mutableMapOf<String, Pair<Long, JsonObject>>()

    private suspend fun calendarFile(fileName: String): JsonObject {
        val cached = calendarCache[fileName]
        if (cached != null && clock() - cached.first < CALENDAR_TTL_MS) return cached.second
        val obj = gateway.read { token -> client.calendar(fileName) }
        calendarCache[fileName] = clock() to obj
        return obj
    }

    /** Upcoming episodes/releases within [days] from now, optionally limited to [ids]. */
    suspend fun upcomingCalendar(days: Int = 33, ids: Set<Long>? = null): List<SimklCalendarEntry> {
        if (ids != null && ids.isEmpty()) return emptyList()
        val tracked = dao.items().map { it.toDomain() }
        val universe = if (ids != null) tracked.filter { it.simklId in ids }
        else tracked.filter { it.status == "watching" || it.status == "plantowatch" || it.status == "hold" }
        val tvIds = universe.filter { it.kind == SimklKind.TV }.map { it.simklId }.toSet()
        val animeIds = universe.filter { it.kind == SimklKind.ANIME }.map { it.simklId }.toSet()
        val movieIds = if (ids != null) universe.filter { it.kind == SimklKind.MOVIE }.map { it.simklId }.toSet()
        else tracked.filter { it.kind == SimklKind.MOVIE && (it.status == "plantowatch" || it.status == "watching") }.map { it.simklId }.toSet()
        val now = clock()
        val end = now + days * 86_400_000L
        val entries = mutableListOf<SimklCalendarEntry>()
        if (tvIds.isNotEmpty()) entries += parseSimklCalendar(calendarFile("tv.json"), SimklKind.TV).filter { it.simklId in tvIds }
        if (animeIds.isNotEmpty()) entries += parseSimklCalendar(calendarFile("anime.json"), SimklKind.ANIME).filter { it.simklId in animeIds }
        if (movieIds.isNotEmpty()) entries += parseSimklCalendar(calendarFile("movie_release.json"), SimklKind.MOVIE).filter { it.simklId in movieIds }
        return entries.filter { it.dateMillis in (now - 12 * 3_600_000L)..end }.sortedBy { it.dateMillis }
    }

    // ---------------------------------------------------------------- Custom lists

    fun refreshLists() {
        scope.launch { runCatching { refreshListsInternal() } }
    }

    private suspend fun refreshListsInternal() {
        val profile = _state.value.profile ?: dao.profile()?.toDomain() ?: return
        if (!profile.plan.supportsCustomLists) return
        val all = mutableListOf<SimklListSummary>()
        var page = 1
        while (page <= 10) {
            val obj = gateway.read { token -> client.userLists(token, profile.userId, page = page, limit = 500) }
            val parsed = SimklParser.parseLists(obj)
            all += parsed
            val pages = runCatching { obj.getAsJsonObject("pagination")?.get("total_pages")?.asInt }.getOrNull() ?: page
            if (page >= pages || parsed.isEmpty()) break
            page++
        }
        dao.clearLists()
        if (all.isNotEmpty()) dao.upsertLists(all.map { it.toEntity() })
    }

    suspend fun loadListItems(listId: Long): Boolean {
        val all = mutableListOf<SimklListItem>()
        var page = 1
        while (page <= 20) {
            val obj = gateway.read { token -> client.list(token, listId, page = page, limit = 500) }
            val mediaType = runCatching { obj.get("media_type")?.asString }.getOrNull()
            val parsed = SimklParser.parseListItems(obj, listId, mediaType)
            all += parsed
            val pages = runCatching { obj.getAsJsonObject("pagination")?.get("total_pages")?.asInt }.getOrNull() ?: page
            if (page >= pages || parsed.isEmpty()) break
            page++
        }
        dao.clearListItemsFor(listId)
        if (all.isNotEmpty()) dao.upsertListItems(all.map { it.toEntity() })
        return true
    }

    suspend fun createList(name: String, mediaType: String, privacy: String = "public", description: String? = null): Boolean {
        val body = JsonObject().apply {
            addProperty("name", name.trim())
            addProperty("media_type", mediaType)
            addProperty("privacy", privacy)
            description?.takeIf { it.isNotBlank() }?.let { addProperty("description", it) }
        }
        return enqueueAndFlush(kind = "list_create", method = "POST", path = "/lists", body = body).also { if (it) runCatching { refreshListsInternal() } }
    }

    suspend fun updateList(listId: Long, patch: JsonObject): Boolean {
        val ok = enqueueAndFlush(kind = "list_update", method = "POST", path = "/lists/$listId", body = patch)
        if (ok) runCatching { refreshListsInternal() }
        return ok
    }

    suspend fun deleteList(listId: Long): Boolean {
        val ok = enqueueAndFlush(kind = "list_delete", method = "DELETE", path = "/lists/$listId")
        if (ok) {
            dao.clearListItemsFor(listId)
            runCatching { refreshListsInternal() }
        }
        return ok
    }

    suspend fun addToList(listId: Long, media: MediaItem, item: SimklItem? = null): Boolean {
        val list = dao.lists().firstOrNull { it.listId == listId }
        val key = when (list?.mediaType) {
            "movies" -> "movies"
            "tv" -> "shows"
            "anime" -> "anime"
            else -> if (media.isSeries) "shows" else "movies"
        }
        val body = JsonObject().apply {
            add(key, JsonArray().apply { add(JsonObject().apply { add("ids", buildIds(media, item ?: resolveItem(media))) }) })
        }
        val ok = enqueueAndFlush(kind = "list_add", method = "POST", path = "/lists/$listId/items", body = body)
        if (ok) runCatching { loadListItems(listId) }
        return ok
    }

    suspend fun removeFromList(listId: Long, simklId: Long, mediaType: String? = null): Boolean {
        val key = when (mediaType) {
            "movies" -> "movies"
            "tv" -> "shows"
            "anime" -> "anime"
            else -> "shows"
        }
        val body = JsonObject().apply {
            add(key, JsonArray().apply { add(JsonObject().apply { add("ids", JsonObject().apply { addProperty("simkl", simklId) }) }) })
        }
        val ok = enqueueAndFlush(kind = "list_remove", method = "POST", path = "/lists/$listId/items/remove", body = body)
        if (ok) runCatching { loadListItems(listId) }
        return ok
    }

    suspend fun setFavorite(media: MediaItem, favorite: Boolean): Boolean {
        val item = resolveItem(media)
        val key = historyKey(item, media)
        val body = JsonObject().apply {
            add(key, JsonArray().apply { add(JsonObject().apply { add("ids", buildIds(media, item)) }) })
        }
        return enqueueAndFlush(
            kind = if (favorite) "favorite" else "unfavorite", method = "POST",
            path = if (favorite) "/lists/favorites" else "/lists/favorites/remove", body = body,
            coalesceKey = "favorite:${item?.simklId ?: media.mediaKey}",
        )
    }

    companion object {
        const val SYNC_THROTTLE_MS = 15L * 60 * 1000
        private const val RECENT_JELLYFIN_WINDOW_MS = 7L * 24 * 60 * 60 * 1000
        private const val CALENDAR_TTL_MS = 6L * 60 * 60 * 1000
    }
}

private fun simklMessage(error: Throwable): String = when (error) {
    is SimklError.NeedsReauth -> error.message ?: "Simkl sign-in expired. Please reconnect your account."
    is SimklError.InsufficientScope -> error.message ?: "Simkl write permission is missing. Reconnect to grant it."
    is SimklError.PremiumOnly -> error.message ?: "This is a Simkl PRO/VIP feature."
    is SimklError.RateLimited -> if (error.daily) "Your daily Simkl request limit is used up. It resets at midnight ET." else "Simkl is rate limiting requests. Try again shortly."
    is SimklError.InvalidClient -> error.message ?: "Simkl client configuration is invalid."
    is SimklError.Network -> error.message ?: "Could not reach Simkl."
    is SimklError.Server -> "Simkl is temporarily unavailable (${error.code})."
    is SimklError.Api -> error.message ?: "Simkl request failed."
    is SimklError.Unauthorized -> "Simkl authorization failed. Reconnect your account."
    else -> error.message ?: "Simkl request failed."
}

/** App-wide composition root for the Simkl integration. */
object SimklRuntime {
    @Volatile
    private var instance: SimklRepository? = null

    fun get(context: Context): SimklRepository =
        instance ?: synchronized(this) {
            instance ?: run {
                NativeRuntime.ensureInitialized(context.applicationContext)
                val appContext = context.applicationContext
                val client = SimklClient.production()
                SimklRepository(
                    client = client,
                    settings = StoreSimklSettings(NativeRuntime.settings),
                    dao = DatabaseProvider.simkl(appContext).simklDao(),
                    historyLoader = { JellyfinJournal.load() },
                    localWatchlistLoader = {
                        runCatching {
                            DatabaseProvider.get(appContext).watchlistDao().getAll().map { it.toMedia() }
                        }.getOrDefault(emptyList())
                    },
                ).also { instance = it }
            }
        }
}
