package app.stak.nativeapp.data.catalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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
}
