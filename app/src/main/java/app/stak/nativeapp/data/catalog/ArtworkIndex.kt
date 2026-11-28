package app.stak.nativeapp.data.catalog
import java.util.concurrent.ConcurrentHashMap
import app.stak.nativeapp.data.HomeFeed
import app.stak.nativeapp.data.MediaItem

/**
 * Background artwork enrichment for visible cards.
 *
 * TMDb list responses carry no `images`, so a card's textless artwork and logo are
 * only known after the details call. Prefetching them while the feed is on screen
 * means the Details screen draws the right picture on its first frame instead of
 * flashing the card's artwork first. The responses are already persisted by
 * [MetadataResponseCache], so this costs one parse per item per session, not a
 * network round trip each time.
 */
internal object ArtworkIndex {
    private val memory = ConcurrentHashMap<String, MediaItem>()

    fun cached(mediaKey: String): MediaItem? = memory[mediaKey]

    fun remember(item: MediaItem) {
        if (!item.cinematicArtwork.isNullOrBlank()) memory[item.mediaKey] = item
    }

    /** TMDb-identified items that still lack textless artwork, in display order. */
    fun targets(items: List<MediaItem>, limit: Int = 14): List<MediaItem> =
        items.asSequence()
            .filter { it.id.startsWith("tmdb:") && it.cinematicArtwork.isNullOrBlank() }
            .distinctBy { it.mediaKey }
            .take(limit)
            .toList()

    /** Swap in cached enrichments; returns the same list when nothing is cached. */
    fun apply(items: List<MediaItem>): List<MediaItem> =
        if (items.none { cached(it.mediaKey) != null }) items
        else items.map { cached(it.mediaKey) ?: it }

    fun apply(feed: HomeFeed): HomeFeed =
        feed.copy(hero = apply(feed.hero), rows = feed.rows.map { row -> row.copy(items = apply(row.items)) })
}
