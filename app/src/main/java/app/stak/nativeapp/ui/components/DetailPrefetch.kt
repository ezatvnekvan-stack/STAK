package app.stak.nativeapp.ui.components

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.catalog.MediaRepository
import coil.imageLoader
import coil.request.ImageRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.ConcurrentHashMap

/**
 * Warms the Details screen for a card the user is about to open: the metadata response
 * (through the shared ten-minute cache), the logo and the cinematic artwork.
 *
 * Bounded to three parallel requests with a per-title TTL, so scrolling a long list
 * never floods the network and a returning screen does not re-fetch what it already has.
 */
object DetailPrefetch {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val gate = Semaphore(3)
    private val warmed = ConcurrentHashMap<String, Long>()
    private const val TTL_MS = 10 * 60 * 1000L
    private val repository = MediaRepository()

    fun warm(media: MediaItem, context: Context) {
        val key = media.mediaKey
        val now = System.currentTimeMillis()
        val last = warmed[key]
        if (last != null && now - last < TTL_MS) return
        warmed[key] = now
        scope.launch {
            gate.withPermit {
                runCatching { repository.fastDetails(media.type, key) }
            }
        }
        listOfNotNull(media.cinematicArtwork, media.logo, media.poster).forEach { url ->
            context.imageLoader.enqueue(ImageRequest.Builder(context).data(url).build())
        }
    }
}

/** Prefetches once the card has actually been on screen for a moment. */
@Composable fun PrefetchOnReach(media: MediaItem, delayMs: Long = 350) {
    val context = LocalContext.current
    LaunchedEffect(media.mediaKey) {
        delay(delayMs)
        DetailPrefetch.warm(media, context)
    }
}
