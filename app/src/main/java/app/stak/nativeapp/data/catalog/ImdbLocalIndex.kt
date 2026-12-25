package app.stak.nativeapp.data.catalog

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
        val snapshot = ImdbRatingsCache.snapshot(now)
        val cached = snapshot?.episodes?.filterKeys { it.startsWith("$seriesImdb:") }
        val stamp = ImdbRatingsCache.datasetStamp()
        if (stamp <= 0L) return cached?.takeIf { it.isNotEmpty() }
        // Cached rows extracted from an older download must not hide newer episode scores;
        // rows checked against the current download are returned as-is (even if empty).
        if (stamp > 0L && snapshot?.episodeStamps?.get(seriesImdb) == stamp) return cached ?: emptyMap()
        if (!ImdbRatingsCache.hasFiles(now)) return cached?.takeIf { it.isNotEmpty() }
        val episodesFile = ImdbRatingsCache.episodesFile()?.takeIf { it.exists() } ?: return cached?.takeIf { it.isNotEmpty() }
        val ratingsFile = ImdbRatingsCache.ratingsFile()?.takeIf { it.exists() } ?: return cached?.takeIf { it.isNotEmpty() }
        val refs = try {
            readLines(episodesFile) { lines -> ImdbRatingsFormat.keepEpisodes(lines, setOf(seriesImdb)) }
        } catch (_: Exception) {
            return cached?.takeIf { it.isNotEmpty() }
        }
        if (refs.isEmpty()) {
            ImdbRatingsCache.merge(emptyMap(), emptyMap(), now, refreshSeries = seriesImdb)
            return emptyMap()
        }
        val scores = try {
            readLines(ratingsFile) { lines ->
                ImdbRatingsFormat.collectRatings(lines, emptySet(), refs).second
            }
        } catch (_: Exception) {
            return cached?.takeIf { it.isNotEmpty() }
        }
        ImdbRatingsCache.merge(emptyMap(), scores, now, refreshSeries = seriesImdb)
        return scores
    }

    fun seriesKnown(seriesImdb: String?): Boolean {
        val key = seriesImdb ?: return false
        val snapshot = ImdbRatingsCache.snapshot() ?: return false
        val stamp = ImdbRatingsCache.datasetStamp()
        // Without raw files the snapshot is the only source. With files a series counts
        // as checked once it was looked up in the current download - even when the
        // download had no episode rows for it, so a miss is not re-read every frame.
        if (stamp > 0L) return snapshot.episodeStamps[key] == stamp
        return snapshot.episodes.keys.any { it.startsWith("$key:") }
    }
}
