package app.stak.nativeapp.data.catalog
import java.io.File
import app.stak.nativeapp.data.Episode

/**
 * Reads the already downloaded dataset files locally. A title opened between two
 * daily downloads gets its score in a fraction of a second and a series' whole
 * episode grid in a few seconds, without touching the network.
 */
object ImdbLocalIndex {

    fun titleScore(imdb: String?, now: Long = System.currentTimeMillis()): ImdbScore? {
        if (imdb.isNullOrBlank() || !ImdbRatingsFormat.isImdbId(imdb)) return null
        ImdbRatingsCache.title(imdb)?.let { return it }
        if (!ImdbRatingsCache.hasFiles(now)) return null
        val file = ImdbRatingsCache.ratingsFile()?.takeIf { it.exists() } ?: return null
        val score = try {
            readLines(file) { lines ->
                for (line in lines) {
                    if (line.isEmpty() || line[0] != 't' || !line.startsWith(imdb)) continue
                    val parsed = ImdbRatingsFormat.parseRating(line) ?: continue
                    if (parsed.first == imdb) return@readLines parsed.second
                }
                null
            }
        } catch (_: Exception) {
            null
        } ?: return null
        ImdbRatingsCache.merge(mapOf(imdb to score), emptyMap(), now)
        return score
    }

    /** Every known episode score of one series, keyed as `series:S01E02`. */
    fun seriesEpisodes(seriesImdb: String?, now: Long = System.currentTimeMillis()): Map<String, ImdbScore>? {
        if (seriesImdb.isNullOrBlank() || !ImdbRatingsFormat.isImdbId(seriesImdb)) return null
        val cached = ImdbRatingsCache.snapshot(now)?.episodes?.filterKeys { it.startsWith("$seriesImdb:") }
        if (!cached.isNullOrEmpty()) return cached
        if (!ImdbRatingsCache.hasFiles(now)) return null
        val episodesFile = ImdbRatingsCache.episodesFile()?.takeIf { it.exists() } ?: return null
        val ratingsFile = ImdbRatingsCache.ratingsFile()?.takeIf { it.exists() } ?: return null
        val refs = try {
            readLines(episodesFile) { lines -> ImdbRatingsFormat.keepEpisodes(lines, setOf(seriesImdb)) }
        } catch (_: Exception) {
            return null
        }
        if (refs.isEmpty()) return emptyMap()
        val scores = try {
            readLines(ratingsFile) { lines ->
                ImdbRatingsFormat.collectRatings(lines, emptySet(), refs).second
            }
        } catch (_: Exception) {
            return null
        }
        if (scores.isNotEmpty()) ImdbRatingsCache.merge(emptyMap(), scores, now)
        return scores
    }

    fun seriesKnown(seriesImdb: String?): Boolean {
        val key = seriesImdb ?: return false
        return ImdbRatingsCache.snapshot()?.episodes?.keys?.any { it.startsWith("$key:") } == true
    }
}
