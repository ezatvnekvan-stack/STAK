package app.stak.nativeapp.data.catalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import app.stak.nativeapp.data.Episode
import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.settings.SettingsStore

/**
 * Keeps the "instant" paths off the UI thread and off the network: snapshot
 * first, then the locally stored dataset files. One extraction per series at a
 * time, and the result is merged into the snapshot so the next open is instant.
 */
object ImdbRatingsCoordinator {
    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlight = HashSet<String>()

    suspend fun titleScore(imdb: String?): ImdbScore? = mutex.withLock {
        ImdbLocalIndex.titleScore(imdb)
    }

    /** Returns true when the series now has episode scores. */
    suspend fun ensureSeries(seriesImdb: String?): Boolean {
        if (seriesImdb.isNullOrBlank()) return false
        if (ImdbLocalIndex.seriesKnown(seriesImdb)) return true
        return mutex.withLock {
            if (ImdbLocalIndex.seriesKnown(seriesImdb)) return@withLock true
            !ImdbLocalIndex.seriesEpisodes(seriesImdb).isNullOrEmpty()
        }
    }

    /** Starts the extraction in the background, so the grid is ready when tapped. */
    fun prefetchSeries(seriesImdb: String?) {
        val key = seriesImdb ?: return
        if (ImdbLocalIndex.seriesKnown(key)) return
        synchronized(inFlight) { if (!inFlight.add(key)) return }
        scope.launch {
            try {
                mutex.withLock { ImdbLocalIndex.seriesEpisodes(key) }
            } finally {
                synchronized(inFlight) { inFlight.remove(key) }
            }
        }
    }

    /** No manual refresh: a stale snapshot (or missing files) pulls a new daily copy on its own. */
    fun ensureFreshSync(settings: SettingsStore = NativeRuntime.settings) {
        if (!settings.imdbDailyRatingsEnabled) return
        if (settings.storageNamespace.isNotEmpty()) return
        val now = System.currentTimeMillis()
        val updated = ImdbRatingsCache.snapshot(now)?.updated
        val stale = updated == null || now - updated > 20L * 3600 * 1000
        val missingFiles = settings.imdbRatingsKeepFiles && !ImdbRatingsCache.hasFiles(now)
        if (!stale && !missingFiles) return
        ImdbRatingsScheduler.syncNow(settings.applicationContext, settings.imdbRatingsWifiOnly)
    }
}
