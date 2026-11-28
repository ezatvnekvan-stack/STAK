package app.stak.nativeapp.data.catalog
import java.text.Normalizer
import java.util.Locale
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.net.text

/** Local title dictionary for typo correction and ghost completion. */
object SearchIndex {
    @Volatile private var titles: List<MediaItem> = emptyList()
    @Volatile private var library: Set<String> = emptySet()
    @Volatile private var watchlist: Set<String> = emptySet()

    fun update(items: List<MediaItem>) {
        if (items.isEmpty()) return
        val seen = LinkedHashMap<String, MediaItem>(titles.size + items.size)
        (items + titles).forEach { seen.putIfAbsent(it.mediaKey, it) }
        titles = seen.values.take(4000)
    }

    fun updateLibrary(items: List<MediaItem>) {
        update(items)
        library = items.map { it.mediaKey }.toSet()
    }

    fun updateWatchlist(items: List<MediaItem>) {
        update(items)
        watchlist = items.map { it.mediaKey }.toSet()
    }

    fun all(): List<MediaItem> = titles
    fun inLibrary(item: MediaItem): Boolean = item.mediaKey in library
    fun inWatchlist(item: MediaItem): Boolean = item.mediaKey in watchlist
}

fun normalizedSearch(value: String): String =
    Normalizer.normalize(value, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
        .lowercase(Locale.ROOT).replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim().replace(Regex("\\s+"), " ")

fun providerSearchQuery(value: String): String {
    val raw = value.trim().take(160)
    return Regex("(?i)(?:^|/)(tt[0-9]{5,12})(?:[/ ?#]|$)").find(raw)?.groupValues?.get(1)
        ?.lowercase(Locale.ROOT) ?: raw
}

/** Optimal-string-alignment distance (Levenshtein with transpositions). */
fun editDistance(a: String, b: String, limit: Int = 3): Int {
    if (a == b) return 0
    if (kotlin.math.abs(a.length - b.length) > limit) return limit + 1
    val prev2 = IntArray(b.length + 1)
    var prev = IntArray(b.length + 1) { it }
    var current = IntArray(b.length + 1)
    for (i in 1..a.length) {
        current[0] = i
        var rowMin = current[0]
        for (j in 1..b.length) {
            val cost = if (a[i - 1] == b[j - 1]) 0 else 1
            var value = minOf(current[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost)
            if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                value = minOf(value, prev2[j - 2] + 1)
            }
            current[j] = value
            rowMin = minOf(rowMin, value)
        }
        if (rowMin > limit) return limit + 1
        System.arraycopy(prev, 0, prev2, 0, prev.size)
        val swap = prev
        prev = current
        current = swap
    }
    return prev[b.length]
}

private fun tokenMatches(token: String, word: String): Boolean {
    if (word.startsWith(token)) return true
    if (token.length < 3) return false
    val limit = when {
        token.length >= 7 -> 2
        token.length >= 4 -> 1
        else -> 0
    }
    if (limit == 0) return false
    return editDistance(token, word, limit) <= limit
}

fun searchScore(item: MediaItem, query: String): Int {
    val q = normalizedSearch(providerSearchQuery(query))
    if (q.isBlank()) return 0
    if (q == item.imdbId?.lowercase(Locale.ROOT) || q == item.id.lowercase(Locale.ROOT)) return 1000
    val names = listOf(item.name) + item.aliases.orEmpty()
    if (names.any { normalizedSearch(it) == q }) return 600
    val year = Regex("(?:^| )((?:19|20)[0-9]{2})$").find(q)?.groupValues?.get(1)
    if (year != null && item.year?.take(4) != year) return 0
    val titleQuery = if (year != null) q.removeSuffix(year).trim() else q
    if (titleQuery.isBlank()) return 0
    val compactQuery = titleQuery.replace(" ", "")
    return names.maxOfOrNull { alias ->
        val name = normalizedSearch(alias)
        val words = name.split(' ')
        val tokens = titleQuery.split(' ')
        val compact = name.replace(" ", "")
        when {
            name == titleQuery -> 500
            name.startsWith(titleQuery) -> 400
            compact.startsWith(compactQuery) -> 350
            name.contains(titleQuery) -> 300
            tokens.all { token -> words.any { it.startsWith(token) } } -> 220
            tokens.all { token -> words.any { word -> tokenMatches(token, word) } } -> 160
            else -> 0
        }
    } ?: 0
}

/** Text score plus the user's own signals; higher is earlier in the list. */
fun searchRankScore(item: MediaItem, query: String): Int {
    val base = searchScore(item, query)
    if (base <= 0) return 0
    val personal = (if (SearchIndex.inLibrary(item)) 60 else 0) + (if (SearchIndex.inWatchlist(item)) 30 else 0)
    val votes = ((item.rating ?: 0.0) * 4).toInt().coerceIn(0, 40)
    return base + personal + votes
}

fun rankedSearch(items: List<MediaItem>, query: String, includeProviderMatches: Boolean = false): List<MediaItem> =
    items.withIndex().map { Triple(it.value, searchRankScore(it.value, query), it.index) }
        .filter { includeProviderMatches || it.second > 0 }
        .sortedWith(compareByDescending<Triple<MediaItem, Int, Int>> { it.second }.thenBy { it.third })
        .map { it.first }

/**
 * The best spelling fix from the local dictionary. Returns null when the query
 * already matches something well enough, so a correct query is never rewritten.
 */
fun correctedQuery(query: String): String? {
    val q = normalizedSearch(query)
    if (q.length < 3) return null
    var best: Pair<String, Int>? = null
    SearchIndex.all().forEach { item ->
        val score = searchScore(item, query)
        if (score <= 0) return@forEach
        // Already a solid match: no correction needed.
        if (score >= 300) return null
        if (best == null || score > best!!.second) best = item.name to score
    }
    val candidate = best?.takeIf { it.second >= 120 }?.first ?: return null
    return candidate.takeIf { normalizedSearch(it) != q }
}

/** The most likely completion for the typed prefix, e.g. "sever" → "Severance". */
fun completionFor(query: String): String? {
    val q = normalizedSearch(query)
    if (q.length < 2) return null
    return SearchIndex.all()
        .mapNotNull { item ->
            val name = normalizedSearch(item.name)
            if (name.length > q.length && name.startsWith(q)) {
                val rest = item.name.drop(query.length.coerceAtMost(item.name.length))
                Triple(item.name, rest.length, item.rating ?: 0.0)
            } else null
        }
        .sortedWith(compareBy<Triple<String, Int, Double>> { it.second }.thenByDescending { it.third })
        .firstOrNull()?.first
}
