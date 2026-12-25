package app.stak.nativeapp.data.catalog
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.File
import java.io.InputStream
import app.stak.nativeapp.data.Episode
import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.net.array
import app.stak.nativeapp.data.net.number
import app.stak.nativeapp.data.net.text
import app.stak.nativeapp.data.settings.SettingsStore

/** One IMDb score with its vote count. */
data class ImdbScore(val rating: Double, val votes: Int = 0) {
    fun valid(): Boolean = rating.isFinite() && rating > 0.0 && rating <= 10.0
}

/**
 * One day's IMDb ratings for the titles and episodes this device cares about.
 *
 * The snapshot is a filtered copy of the official daily datasets
 * (`title.ratings.tsv.gz` and `title.episode.tsv.gz`); the raw files are never
 * stored. It expires after [TTL_MS] and is deleted, so the UI never shows a
 * rating that pretends to be daily when it is not.
 */
data class ImdbRatingsSnapshot(
    val updated: Long,
    val titles: Map<String, ImdbScore> = emptyMap(),
    val episodes: Map<String, ImdbScore> = emptyMap(),
    /** Dataset timestamp each series' cached episode rows were extracted from. */
    val episodeStamps: Map<String, Long> = emptyMap()
) {
    companion object {
        const val TTL_MS = 48L * 60 * 60 * 1000

        fun episodeKey(seriesImdb: String, season: Int, episode: Int): String =
            "$seriesImdb:S${season.toString().padStart(2, '0')}E${episode.toString().padStart(2, '0')}"
    }

    fun title(imdb: String): ImdbScore? = titles[imdb]

    fun episode(seriesImdb: String, season: Int, episode: Int): ImdbScore? =
        episodes[episodeKey(seriesImdb, season, episode)]

    val isEmpty: Boolean get() = titles.isEmpty() && episodes.isEmpty()
}

/** Parsing and JSON shape of the daily IMDb datasets; pure so it is testable. */
object ImdbRatingsFormat {
    const val RATINGS_URL = "https://datasets.imdbws.com/title.ratings.tsv.gz"
    const val EPISODE_URL = "https://datasets.imdbws.com/title.episode.tsv.gz"

    /**
     * A plain character check instead of a Regex: the datasets are read line by
     * line millions of times, and ICU's native matcher both allocates and can
     * exhaust memory there.
     */
    fun isImdbId(value: String): Boolean {
        if (value.length < 5 || value.length > 15 || value[0] != 't' || value[1] != 't') return false
        for (index in 2 until value.length) if (value[index] !in '0'..'9') return false
        return true
    }

    data class EpisodeRef(val episodeId: String, val seriesId: String, val season: Int, val episode: Int)

    /** `tconst  averageRating  numVotes` */
    fun parseRating(line: String): Pair<String, ImdbScore>? {
        val first = line.indexOf('\t')
        if (first <= 0) return null
        val id = line.substring(0, first)
        if (!isImdbId(id)) return null
        val second = line.indexOf('\t', first + 1)
        val ratingText = if (second < 0) line.substring(first + 1) else line.substring(first + 1, second)
        val rating = ratingText.trim().toDoubleOrNull() ?: return null
        if (!(rating > 0.0 && rating <= 10.0)) return null
        val votes = if (second < 0) 0 else line.substring(second + 1).trim().toIntOrNull() ?: 0
        return id to ImdbScore(rating, votes)
    }

    /** `tconst  parentTconst  seasonNumber  episodeNumber` */
    fun parseEpisode(line: String): EpisodeRef? {
        val first = line.indexOf('\t')
        if (first <= 0) return null
        val episodeId = line.substring(0, first)
        if (!isImdbId(episodeId)) return null
        val second = line.indexOf('\t', first + 1)
        if (second < 0) return null
        val seriesId = line.substring(first + 1, second)
        if (!isImdbId(seriesId)) return null
        val third = line.indexOf('\t', second + 1)
        if (third < 0) return null
        val season = line.substring(second + 1, third).trim().toIntOrNull() ?: return null
        val number = line.substring(third + 1).trim().toIntOrNull() ?: return null
        if (season < 0 || number < 1) return null
        return EpisodeRef(episodeId, seriesId, season, number)
    }

    /** Episode rows belonging to the wanted series, keyed by episode tconst. */
    fun keepEpisodes(lines: Sequence<String>, series: Set<String>): Map<String, EpisodeRef> {
        if (series.isEmpty()) return emptyMap()
        val kept = HashMap<String, EpisodeRef>()
        for (line in lines) {
            if (line.startsWith("tconst")) continue
            val ref = parseEpisode(line) ?: continue
            if (ref.seriesId in series) kept[ref.episodeId] = ref
        }
        return kept
    }

    /**
     * Title scores for the wanted ids, plus episode scores keyed as
     * `series:S01E02` for the episodes found by [keepEpisodes].
     */
    fun collectRatings(
        lines: Sequence<String>,
        titles: Set<String>,
        episodes: Map<String, EpisodeRef>
    ): Pair<Map<String, ImdbScore>, Map<String, ImdbScore>> {
        val titleScores = HashMap<String, ImdbScore>()
        val episodeScores = HashMap<String, ImdbScore>()
        for (line in lines) {
            if (line.isEmpty() || line[0] != 't') continue
            val first = line.indexOf('\t')
            if (first <= 0) continue
            val id = line.substring(0, first)
            val wantedTitle = id in titles
            val ref = episodes[id]
            if (!wantedTitle && ref == null) continue
            val (parsedId, score) = parseRating(line) ?: continue
            if (wantedTitle) titleScores[parsedId] = score
            if (ref != null) episodeScores[ImdbRatingsSnapshot.episodeKey(ref.seriesId, ref.season, ref.episode)] = score
        }
        return titleScores to episodeScores
    }

    fun encode(snapshot: ImdbRatingsSnapshot): String {
        val root = JsonObject()
        root.addProperty("updated", snapshot.updated)
        val titles = JsonObject()
        snapshot.titles.forEach { (id, score) -> titles.add(id, scoreJson(score)) }
        root.add("titles", titles)
        val episodes = JsonObject()
        snapshot.episodes.forEach { (key, score) -> episodes.add(key, scoreJson(score)) }
        root.add("episodes", episodes)
        val stamps = JsonObject()
        snapshot.episodeStamps.forEach { (series, stamp) -> stamps.addProperty(series, stamp) }
        root.add("episodeStamps", stamps)
        return root.toString()
    }

    fun decode(json: String?): ImdbRatingsSnapshot? {
        if (json.isNullOrBlank()) return null
        return try {
            val root = JsonParser.parseString(json).asJsonObject
            val updated = root.get("updated")?.asLong ?: return null
            fun map(name: String): Map<String, ImdbScore> {
                val objectValue = root.getAsJsonObject(name) ?: return emptyMap()
                val out = HashMap<String, ImdbScore>(objectValue.size())
                objectValue.entrySet().forEach { entry ->
                    val array = entry.value as? com.google.gson.JsonArray ?: return@forEach
                    if (array.size() < 1) return@forEach
                    val rating = array.get(0).asDouble
                    val votes = if (array.size() > 1) array.get(1).asInt else 0
                    ImdbScore(rating, votes).takeIf { it.valid() }?.let { out[entry.key] = it }
                }
                return out
            }
            fun stamps(): Map<String, Long> {
                val objectValue = root.getAsJsonObject("episodeStamps") ?: return emptyMap()
                val out = HashMap<String, Long>(objectValue.size())
                objectValue.entrySet().forEach { entry -> runCatching { out[entry.key] = entry.value.asLong }.getOrNull() }
                return out
            }
            ImdbRatingsSnapshot(updated, map("titles"), map("episodes"), stamps())
        } catch (_: Exception) {
            null
        }
    }

    private fun scoreJson(score: ImdbScore) = com.google.gson.JsonArray().apply {
        add(score.rating)
        add(score.votes)
    }
}

/**
 * On-device cache of the filtered snapshot. Lives in the app cache directory
 * (the system may reclaim it), keeps one file, and deletes it when it expires.
 */
object ImdbRatingsCache {
    private const val FILE_NAME = "ratings.json"
    private const val TEMP_NAME = "ratings.json.new"
    const val RATINGS_FILE = "title-ratings.tsv.gz"
    const val EPISODES_FILE = "title-episode.tsv.gz"

    /** Set from the activity; tests point it at a temporary directory. */
    @Volatile var directory: File? = null

    @Volatile private var memory: ImdbRatingsSnapshot? = null
    @Volatile private var loaded = false
    private val lock = Any()
    private val _revision = kotlinx.coroutines.flow.MutableStateFlow(0)

    /** Bumps whenever the snapshot changes, so open screens can refresh themselves. */
    val revision: kotlinx.coroutines.flow.StateFlow<Int> = _revision

    fun snapshot(now: Long = System.currentTimeMillis()): ImdbRatingsSnapshot? = synchronized(lock) {
        if (!loaded) {
            memory = readFile()
            loaded = true
        }
        val value = memory ?: return null
        if (value.updated <= 0L || now - value.updated > ImdbRatingsSnapshot.TTL_MS) {
            clearLocked()
            return null
        }
        value
    }

    fun save(value: ImdbRatingsSnapshot) = synchronized(lock) {
        val stamp = datasetStamp()
        val stamped = if (stamp > 0L && value.episodes.isNotEmpty()) {
            value.copy(episodeStamps = value.episodes.keys
                .mapNotNull { it.substringBefore(':', "").takeIf(String::isNotEmpty) }
                .distinct()
                .associateWith { stamp })
        } else value
        writeFile(stamped)
        memory = stamped
        loaded = true
        bump()
    }

    /** Adds freshly extracted rows (from the local dataset files) to the snapshot. */
    fun merge(
        titles: Map<String, ImdbScore>,
        episodes: Map<String, ImdbScore>,
        now: Long = System.currentTimeMillis(),
        refreshSeries: String? = null
    ): ImdbRatingsSnapshot? = synchronized(lock) {
        val current = memory ?: readFile()
        if (current == null || titles.isEmpty() && episodes.isEmpty() && refreshSeries == null) return current
        val prefix = refreshSeries?.let { "$it:" }
        val baseEpisodes = if (prefix == null) current.episodes else current.episodes.filterKeys { !it.startsWith(prefix) }
        val baseStamps = if (refreshSeries == null) current.episodeStamps else current.episodeStamps - refreshSeries
        val stamp = if (refreshSeries != null) datasetStamp() else 0L
        val stamps = if (refreshSeries != null && stamp > 0L) baseStamps + (refreshSeries to stamp) else baseStamps
        val merged = current.copy(titles = current.titles + titles, episodes = baseEpisodes + episodes, updated = now, episodeStamps = stamps)
        writeFile(merged)
        memory = merged
        loaded = true
        bump()
        merged
    }

    /**
     * The raw dataset files' timestamp: the identity of the data the cached
     * episode rows were extracted from. A newer download changes it, so rows
     * extracted from the previous files are never mistaken for current ones.
     */
    fun datasetStamp(): Long {
        val ratings = ratingsFile()?.takeIf { it.exists() && it.length() > 0 }?.lastModified() ?: 0L
        val episodes = episodesFile()?.takeIf { it.exists() && it.length() > 0 }?.lastModified() ?: 0L
        return maxOf(ratings, episodes)
    }

    /** Resolves the cache directory even when a background worker starts a cold process. */
    fun ensureDirectory(context: android.content.Context): File {
        directory?.let { return it }
        return synchronized(lock) {
            directory ?: File(context.applicationContext.cacheDir, "imdb-ratings").also { directory = it }
        }
    }

    fun clear() = synchronized(lock) { clearLocked(); bump() }

    private fun bump() {
        _revision.value = _revision.value + 1
    }

    fun title(imdb: String?): ImdbScore? {
        if (imdb.isNullOrBlank()) return null
        return snapshot()?.title(imdb)
    }

    fun episode(seriesImdb: String?, season: Int, episode: Int): ImdbScore? {
        if (seriesImdb.isNullOrBlank() || season < 0 || episode < 1) return null
        return snapshot()?.episode(seriesImdb, season, episode)
    }

    fun ratingsFile(): File? = directory?.resolve(RATINGS_FILE)
    fun episodesFile(): File? = directory?.resolve(EPISODES_FILE)

    /** True when the raw dataset files are on disk and not expired. */
    fun hasFiles(now: Long = System.currentTimeMillis()): Boolean {
        val updated = snapshot(now)?.updated ?: return false
        val ratings = ratingsFile()?.takeIf { it.exists() && it.length() > 0 } ?: return false
        return now - updated <= ImdbRatingsSnapshot.TTL_MS && ratings.exists()
    }

    fun removeRawFiles() = synchronized(lock) {
        runCatching { ratingsFile()?.delete() }
        runCatching { episodesFile()?.delete() }
    }

    private fun clearLocked() {
        memory = null
        loaded = true
        runCatching { directory?.resolve(FILE_NAME)?.delete() }
        runCatching { directory?.resolve(TEMP_NAME)?.delete() }
        removeRawFiles()
    }

    private fun readFile(): ImdbRatingsSnapshot? = try {
        val file = directory?.resolve(FILE_NAME)
        if (file == null || !file.exists()) null else ImdbRatingsFormat.decode(file.readText())
    } catch (_: Exception) {
        null
    }

    private fun writeFile(value: ImdbRatingsSnapshot) {
        try {
            val root = directory ?: return
            root.mkdirs()
            val temp = File(root, TEMP_NAME)
            val target = File(root, FILE_NAME)
            temp.writeText(ImdbRatingsFormat.encode(value))
            if (!temp.renameTo(target)) {
                target.writeText(temp.readText())
                temp.delete()
            }
        } catch (_: Exception) {
            runCatching { directory?.resolve(TEMP_NAME)?.delete() }
        }
    }
}

/**
 * Which titles the next download keeps. Stored in preferences (not the cache)
 * so losing the cache never loses what the user follows or watches.
 */
object ImdbRatingsWanted {
    private const val MAX_TITLES = 4000
    private const val MAX_SERIES = 500
    
    data class Wanted(val titles: Set<String>, val series: Set<String>) {
        val isEmpty: Boolean get() = titles.isEmpty() && series.isEmpty()
    }

    fun read(settings: SettingsStore = NativeRuntime.settings): Wanted {
        val json = settings.imdbRatingsWantedJson ?: return Wanted(emptySet(), emptySet())
        return try {
            val root = JsonParser.parseString(json).asJsonObject
            fun list(name: String): Set<String> = root.getAsJsonArray(name)?.mapNotNull { it.asString?.takeIf(ImdbRatingsFormat::isImdbId) }?.toSet() ?: emptySet()
            Wanted(list("titles"), list("series"))
        } catch (_: Exception) {
            Wanted(emptySet(), emptySet())
        }
    }

    fun rememberTitle(imdb: String?, settings: SettingsStore = NativeRuntime.settings): Boolean {
        if (imdb.isNullOrBlank() || !ImdbRatingsFormat.isImdbId(imdb)) return false
        val current = read(settings)
        if (imdb in current.titles) return false
        write(current.copy(titles = (current.titles + imdb).toList().takeLast(MAX_TITLES).toSet()), settings)
        return true
    }

    fun rememberSeries(imdb: String?, settings: SettingsStore = NativeRuntime.settings): Boolean {
        if (imdb.isNullOrBlank() || !ImdbRatingsFormat.isImdbId(imdb)) return false
        val current = read(settings)
        if (imdb in current.series) return false
        write(current.copy(series = (current.series + imdb).toList().takeLast(MAX_SERIES).toSet()), settings)
        return true
    }

    fun remember(titles: Collection<String>, series: Collection<String>, settings: SettingsStore = NativeRuntime.settings) {
        val current = read(settings)
        val nextTitles = (current.titles + titles.filter(ImdbRatingsFormat::isImdbId)).toList().takeLast(MAX_TITLES).toSet()
        val nextSeries = (current.series + series.filter(ImdbRatingsFormat::isImdbId)).toList().takeLast(MAX_SERIES).toSet()
        if (nextTitles == current.titles && nextSeries == current.series) return
        write(Wanted(nextTitles, nextSeries), settings)
    }

    fun clear(settings: SettingsStore = NativeRuntime.settings) {
        settings.imdbRatingsWantedJson = null
    }

    private fun write(value: Wanted, settings: SettingsStore) {
        val root = JsonObject()
        val titles = com.google.gson.JsonArray()
        value.titles.forEach { titles.add(it) }
        root.add("titles", titles)
        val series = com.google.gson.JsonArray()
        value.series.forEach { series.add(it) }
        root.add("series", series)
        settings.imdbRatingsWantedJson = root.toString()
    }
}

/**
 * Downloads both daily IMDb datasets to the cache directory and keeps only the
 * wanted rows. The gzip files stay on disk (48 h TTL) so a newly opened series
 * can be read locally instead of waiting for the next download.
 */
class ImdbRatingsSync(private val download: (String, File) -> Unit = ::downloadToFile) {

    fun run(
        wanted: ImdbRatingsWanted.Wanted,
        episodesEnabled: Boolean = true,
        now: Long = System.currentTimeMillis(),
        directory: File
    ): ImdbRatingsSnapshot {
        // Nothing is followed or watched yet: do not download tens of megabytes.
        if (wanted.isEmpty) return ImdbRatingsSnapshot(now)
        directory.mkdirs()
        val ratingsFile = File(directory, ImdbRatingsCache.RATINGS_FILE)
        val episodesFile = File(directory, ImdbRatingsCache.EPISODES_FILE)

        val series = wanted.series.filter(ImdbRatingsFormat::isImdbId).toSet()
        val refs = if (episodesEnabled && series.isNotEmpty()) {
            download(ImdbRatingsFormat.EPISODE_URL, episodesFile)
            readLines(episodesFile) { lines -> ImdbRatingsFormat.keepEpisodes(lines, series) }
        } else emptyMap()

        download(ImdbRatingsFormat.RATINGS_URL, ratingsFile)
        val titles = wanted.titles.filter(ImdbRatingsFormat::isImdbId).toSet()
        val (titleScores, episodeScores) = readLines(ratingsFile) { lines ->
            ImdbRatingsFormat.collectRatings(lines, titles, refs)
        }
        return ImdbRatingsSnapshot(now, titleScores, episodeScores)
    }

    companion object {
        fun downloadToFile(url: String, target: File) {
            val temp = File(target.path + ".new")
            try {
                val connection = java.net.URL(url).openConnection()
                connection.connectTimeout = 30_000
                connection.readTimeout = 180_000
                connection.setRequestProperty("User-Agent", "STAK/1.5.10 (personal use)")
                connection.setRequestProperty("Accept-Encoding", "identity")
                connection.getInputStream().use { input ->
                    java.io.BufferedInputStream(input, 1 shl 16).use { buffered ->
                        temp.outputStream().use { output -> buffered.copyTo(output, 1 shl 16) }
                    }
                }
                if (temp.length() < 1024L) throw java.io.IOException("The dataset download looks empty")
                target.parentFile?.mkdirs()
                if (target.exists() && !target.delete()) throw java.io.IOException("Could not replace the previous dataset")
                if (!temp.renameTo(target)) {
                    temp.copyTo(target, overwrite = true)
                    temp.delete()
                }
            } finally {
                runCatching { temp.delete() }
            }
        }

        /** The datasets are gzip, but tests feed plain text; sniff the magic bytes. */
        fun openReading(file: File): java.io.InputStream {
            val buffered = java.io.BufferedInputStream(java.io.FileInputStream(file), 1 shl 16)
            buffered.mark(2)
            val first = buffered.read()
            val second = buffered.read()
            buffered.reset()
            return if (first == 0x1f && second == 0x8b) java.util.zip.GZIPInputStream(buffered, 1 shl 16) else buffered
        }
    }
}

internal fun <T> readLines(file: File, block: (Sequence<String>) -> T): T =
    ImdbRatingsSync.openReading(file).bufferedReader(Charsets.UTF_8).use { reader -> block(reader.lineSequence()) }
