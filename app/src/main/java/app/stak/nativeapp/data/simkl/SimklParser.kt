package app.stak.nativeapp.data.simkl

import app.stak.nativeapp.data.net.SimklHttpResult
import app.stak.nativeapp.data.net.stringOrNull
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser

/** Pure JSON readers for Simkl responses. Kept free of Android/Room so they are unit-testable with fixtures. */
object SimklParser {

    fun parseId(value: JsonElement?): Long? = when {
        value == null || value.isJsonNull -> null
        value.isJsonPrimitive -> runCatching { value.asLong }.getOrNull() ?: value.asString.toLongOrNull()
        else -> null
    }

    private fun objString(obj: JsonObject?, name: String): String? = obj?.stringOrNull(name)

    fun parseIds(obj: JsonObject?): SimklIds {
        val ids = obj ?: return SimklIds()
        return SimklIds(
            simkl = parseId(ids.get("simkl")) ?: parseId(ids.get("simkl_id")),
            imdb = objString(ids, "imdb"),
            tmdb = objString(ids, "tmdb"),
            tvdb = objString(ids, "tvdb"),
            mal = objString(ids, "mal"),
            anidb = objString(ids, "anidb"),
        )
    }

    private fun normalizeStatus(raw: String?): String? = when (raw?.trim()?.lowercase()) {
        "1" -> "watching"
        "2" -> "plantowatch"
        "3" -> "completed"
        "4" -> "dropped"
        "5" -> "hold"
        "watching", "plantowatch", "hold", "dropped", "completed" -> raw.trim().lowercase()
        else -> raw?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
    }

    fun posterUrl(fragment: String?): String? = fragment?.takeIf { it.isNotBlank() }?.let {
        if (it.startsWith("http")) it else "https://wsrv.nl/?url=https://simkl.in/posters/${it}_m.webp&q=90"
    }

    fun parseSettings(obj: JsonObject, now: Long = System.currentTimeMillis()): SimklProfile {
        val user = obj.getAsJsonObject("user")
        val account = obj.getAsJsonObject("account")
        val prefs = obj.getAsJsonObject("preferences")
        val spoilers = prefs?.getAsJsonObject("spoilers")
        return SimklProfile(
            userId = parseId(account?.get("id")) ?: 0L,
            name = objString(user, "name").orEmpty(),
            avatar = objString(user, "avatar"),
            plan = SimklPlan.parse(objString(account, "type")),
            timezone = objString(account, "timezone") ?: "UTC",
            animeTitleLanguage = objString(account, "anime_title_language") ?: "en",
            hideAnime = prefs?.get("hide_anime")?.takeIf { it.isJsonPrimitive }?.asBoolean ?: false,
            spoilersJson = spoilers?.toString(),
            preferencesJson = prefs?.toString(),
            updatedAt = now,
        )
    }

    /** Parse /sync/all-items (or a date_from delta, or an ids-only list when [idsOnly] is true). */
    fun parseItems(obj: JsonObject, kindHint: SimklKind? = null, firstSeenAt: Long = System.currentTimeMillis(), idsOnly: Boolean = false): List<SimklItem> {
        val out = mutableListOf<SimklItem>()
        for ((key, kind) in listOf("shows" to SimklKind.TV, "movies" to SimklKind.MOVIE, "anime" to SimklKind.ANIME, "episodes" to null)) {
            val array = obj.get(key)?.takeIf { it.isJsonArray }?.asJsonArray ?: continue
            for (element in array) {
                val row = element.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                if (kind == null) {
                    parseTopLevelEpisode(row, kindHint ?: SimklKind.TV, firstSeenAt)?.let { out += it }
                    continue
                }
                val mediaObj = row.getAsJsonObject("show") ?: row.getAsJsonObject("movie") ?: row.getAsJsonObject("anime")
                val media = mediaObj ?: row
                val kindValue = when {
                    mediaObj == null && kindHint != null -> kindHint
                    kind == SimklKind.ANIME -> SimklKind.ANIME
                    mediaObj?.has("anime_type") == true || row.has("anime_type") -> SimklKind.ANIME
                    else -> kind
                }
                val ids = parseIds(media.getAsJsonObject("ids") ?: row.getAsJsonObject("ids"))
                val simklId = ids.simkl ?: continue
                val title = objString(media, "title") ?: objString(row, "title") ?: "Untitled"
                val year = objString(media, "year")?.toIntOrNull() ?: runCatching { media.get("year")?.asInt }.getOrNull()
                val poster = objString(media, "poster")
                val status = normalizeStatus(objString(row, "status"))
                val watchedCount = runCatching { row.get("watched_episodes_count")?.asInt }.getOrNull() ?: 0
                val totalCount = runCatching { row.get("total_episodes_count")?.asInt }.getOrNull() ?: 0
                val notAired = runCatching { row.get("not_aired_episodes_count")?.asInt }.getOrNull() ?: 0
                val episodes = if (idsOnly || kindValue == SimklKind.MOVIE) emptyList() else parseEpisodeRows(row)
                out += SimklItem(
                    simklId = simklId,
                    kind = kindValue,
                    animeType = objString(media, "anime_type") ?: objString(row, "anime_type"),
                    title = title,
                    year = year,
                    poster = poster,
                    ids = ids,
                    status = status,
                    watchedEpisodes = watchedCount,
                    totalEpisodes = totalCount,
                    notAiredEpisodes = notAired,
                    lastWatchedAt = SimklTime.parseMillis(objString(row, "last_watched_at") ?: objString(row, "last_watched")),
                    nextToWatch = objString(row, "next_to_watch"),
                    addedToWatchlistAt = SimklTime.parseMillis(objString(row, "added_to_watchlist_at")),
                    userRating = runCatching { row.get("user_rating")?.takeIf { !it.isJsonNull }?.asInt }.getOrNull(),
                    userRatedAt = SimklTime.parseMillis(objString(row, "user_rated_at")),
                    memoText = row.getAsJsonObject("memo")?.let { memo -> objString(memo, "text") },
                    memoPrivate = row.getAsJsonObject("memo")?.get("is_private")?.takeIf { it.isJsonPrimitive }?.asBoolean ?: false,
                    isRewatch = row.get("is_rewatch")?.takeIf { it.isJsonPrimitive }?.asBoolean ?: false,
                    rewatchId = parseId(row.get("rewatch_id")),
                    rewatchStatus = objString(row, "rewatch_status"),
                    episodes = episodes,
                    updatedAt = firstSeenAt,
                )
            }
        }
        return out
    }

    /** Ratings deltas carry whole watchlist rows; this keeps only the rating fields. */
    fun parseRatings(obj: JsonObject): List<Pair<SimklIds, Int?>> {
        val out = mutableListOf<Pair<SimklIds, Int?>>()
        for (key in listOf("shows", "movies", "anime")) {
            val array = obj.get(key)?.takeIf { it.isJsonArray }?.asJsonArray ?: continue
            for (element in array) {
                val row = element.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                val mediaObj = row.getAsJsonObject("show") ?: row.getAsJsonObject("movie") ?: row.getAsJsonObject("anime")
                val ids = parseIds(mediaObj?.getAsJsonObject("ids") ?: row.getAsJsonObject("ids"))
                if (ids.simkl == null) continue
                val rating = runCatching { row.get("user_rating")?.takeIf { !it.isJsonNull }?.asInt }.getOrNull()
                out += ids to rating
            }
        }
        return out
    }

    private fun parseEpisodeRows(row: JsonObject): List<SimklEpisodeWatch> {
        val out = mutableListOf<SimklEpisodeWatch>()
        val seasons = row.get("seasons")?.takeIf { it.isJsonArray }?.asJsonArray ?: return out
        for (seasonEl in seasons) {
            val season = seasonEl.takeIf { it.isJsonObject }?.asJsonObject ?: continue
            val seasonNumber = runCatching { season.get("number")?.asInt }.getOrNull() ?: continue
            val episodes = season.get("episodes")?.takeIf { it.isJsonArray }?.asJsonArray ?: continue
            for (epEl in episodes) {
                val ep = epEl.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                val number = parseId(ep.get("number"))?:continue
                val watched = SimklTime.parseMillis(objString(ep, "watched_at")) ?: continue
                out += SimklEpisodeWatch(
                    season = seasonNumber,
                    episode = number.toInt(),
                    watchedAt = watched,
                    title = objString(ep, "title"),
                )
            }
        }
        return out
    }

    private fun parseTopLevelEpisode(row: JsonObject, kind: SimklKind, now: Long): SimklItem? {
        val show = row.getAsJsonObject("show") ?: row.getAsJsonObject("anime") ?: return null
        val ids = parseIds(show.getAsJsonObject("ids"))
        val simklId = ids.simkl ?: return null
        val season = runCatching { row.getAsJsonObject("episode")?.get("season")?.asInt ?: row.get("season")?.asInt }.getOrNull() ?: 1
        val number = runCatching { row.getAsJsonObject("episode")?.get("number")?.asInt ?: row.get("episode")?.asInt }.getOrNull() ?: return null
        val watched = SimklTime.parseMillis(objString(row, "watched_at")) ?: now
        return SimklItem(
            simklId = simklId,
            kind = kind,
            title = objString(show, "title") ?: "Untitled",
            poster = objString(show, "poster"),
            ids = ids,
            episodes = listOf(SimklEpisodeWatch(season, number, watched)),
            updatedAt = now,
        )
    }

    fun parsePlayback(element: JsonElement, now: Long = System.currentTimeMillis()): List<SimklPlayback> {
        val array = when {
            element.isJsonArray -> element.asJsonArray
            element.isJsonObject -> {
                val obj = element.asJsonObject
                val found = listOf("playback", "episodes", "movies", "items", "data").firstNotNullOfOrNull { key ->
                    obj.get(key)?.takeIf { it.isJsonArray }?.asJsonArray
                }
                found
            }
            else -> null
        } ?: return emptyList()
        val out = mutableListOf<SimklPlayback>()
        for (el in array) {
            val row = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
            val id = parseId(row.get("id")) ?: parseId(row.get("playback_id")) ?: continue
            val episodeObj = row.getAsJsonObject("episode")
            val container = row.getAsJsonObject("anime") ?: row.getAsJsonObject("show") ?: row.getAsJsonObject("movie")
            val kind = when {
                row.has("anime") || episodeObj?.has("anime_type") == true -> SimklKind.ANIME
                row.has("movie") && row.get("movie")?.isJsonObject == true -> SimklKind.MOVIE
                row.get("type")?.takeIf { it.isJsonPrimitive }?.asString == "movie" -> SimklKind.MOVIE
                else -> SimklKind.TV
            }
            val ids = parseIds(container?.getAsJsonObject("ids") ?: row.getAsJsonObject("ids"))
            val simklId = ids.simkl ?: continue
            out += SimklPlayback(
                playbackId = id,
                kind = kind,
                simklId = simklId,
                title = objString(container, "title") ?: objString(row, "title") ?: "Untitled",
                year = objString(container, "year")?.toIntOrNull() ?: runCatching { container?.get("year")?.asInt }.getOrNull(),
                poster = objString(container, "poster"),
                season = episodeObj?.let { runCatching { it.get("season")?.asInt }.getOrNull() } ?: row.get("tvdb_season")?.let { runCatching { it.asInt }.getOrNull() },
                episode = episodeObj?.let { runCatching { it.get("number")?.asInt ?: it.get("episode")?.asInt }.getOrNull() },
                progress = runCatching { row.get("progress")?.asDouble }.getOrNull() ?: 0.0,
                pausedAt = SimklTime.parseMillis(objString(row, "paused_at")),
                ids = ids,
            )
        }
        return out
    }

    fun parseStats(obj: JsonObject, now: Long = System.currentTimeMillis()): SimklStats {
        fun section(name: String) = obj.getAsJsonObject(name)
        fun intOf(o: JsonObject?, vararg path: String): Int {
            var current: JsonElement? = o
            for (p in path) current = current?.takeIf { it.isJsonObject }?.asJsonObject?.get(p)
            return runCatching { current?.asInt }.getOrNull() ?: 0
        }
        val movies = section("movies")
        val tv = section("tv")
        val anime = section("anime")
        return SimklStats(
            totalMinutes = intOf(obj, "total_mins"),
            moviesCompleted = intOf(movies, "completed", "count"),
            moviesMinutes = intOf(movies, "total_mins"),
            tvWatching = intOf(tv, "watching", "count"),
            tvWatchedEpisodes = intOf(tv, "watching", "watched_episodes_count"),
            tvMinutes = intOf(tv, "total_mins"),
            animeWatching = intOf(anime, "watching", "count"),
            animeWatchedEpisodes = intOf(anime, "watching", "watched_episodes_count"),
            animeMinutes = intOf(anime, "total_mins"),
            lastWeekMinutes = intOf(obj, "watched_last_week", "total_mins"),
            fetchedAt = now,
        )
    }

    fun parseLists(obj: JsonObject): List<SimklListSummary> {
        val lists = obj.get("lists")?.takeIf { it.isJsonArray }?.asJsonArray ?: return emptyList()
        return lists.mapNotNull { element ->
            val row = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            val id = parseId(row.get("id")) ?: return@mapNotNull null
            val counts = row.getAsJsonObject("counts")
            SimklListSummary(
                listId = id,
                name = objString(row, "name") ?: "List",
                slug = objString(row, "slug"),
                mediaType = objString(row, "media_type"),
                type = objString(row, "type"),
                privacy = objString(row, "privacy"),
                role = objString(row, "role"),
                pinned = row.get("pinned")?.takeIf { it.isJsonPrimitive }?.asBoolean ?: false,
                itemCount = runCatching { counts?.get("items")?.asInt }.getOrNull() ?: 0,
                description = objString(row, "description"),
                updatedAt = SimklTime.parseMillis(objString(row, "updated_at")),
                topItemsJson = row.get("top_items")?.takeIf { it.isJsonArray }?.toString(),
            )
        }
    }

    fun parseListItems(obj: JsonObject, listId: Long, mediaType: String? = null): List<SimklListItem> {
        val items = obj.get("items")?.takeIf { it.isJsonArray }?.asJsonArray ?: return emptyList()
        return items.mapNotNull { element ->
            val row = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            val ids = parseIds(row.getAsJsonObject("ids"))
            val simklId = ids.simkl ?: return@mapNotNull null
            SimklListItem(
                listId = listId,
                simklId = simklId,
                title = objString(row, "title") ?: "Untitled",
                year = objString(row, "year")?.toIntOrNull(),
                posterUrl = posterUrl(objString(row, "poster")),
                position = runCatching { row.get("position")?.asInt }.getOrNull() ?: 0,
                userPosition = runCatching { row.get("user_position")?.asInt }.getOrNull(),
                mediaType = objString(row, "type") ?: mediaType,
                rawJson = row.toString(),
            )
        }
    }

    fun parseToken(result: SimklHttpResult): SimklTokenPair? {
        if (result.code !in 200..299) return null
        val obj = runCatching { JsonParser.parseString(result.body).asJsonObject }.getOrNull() ?: return null
        val access = obj.stringOrNull("access_token") ?: return null
        return SimklTokenPair(
            accessToken = access,
            refreshToken = obj.stringOrNull("refresh_token"),
            scope = obj.stringOrNull("scope"),
            expiresInSeconds = runCatching { obj.get("expires_in")?.asLong }.getOrNull() ?: 604_800L,
        )
    }
}

data class SimklActivityChanges(
    val initial: Boolean,
    val watchlist: Boolean,
    val removedFromList: Boolean,
    val ratings: Boolean,
    val playback: Boolean,
    val settings: Boolean,
    val customLists: Boolean,
)

/** Compare two /sync/activities payloads and decide which deltas need fetching. */
fun simklActivityChanges(oldRaw: String?, newObj: JsonObject): SimklActivityChanges {
    val old = oldRaw?.let { runCatching { JsonParser.parseString(it).asJsonObject }.getOrNull() } ?: return SimklActivityChanges(true, true, true, true, true, true, true)
    fun block(obj: JsonObject, key: String): JsonObject? = obj.get(key)?.takeIf { it.isJsonObject }?.asJsonObject
    fun changed(key: String): Boolean = block(old, key)?.stringOrNull("all") != block(newObj, key)?.stringOrNull("all")
    val watchlist = listOf("tv_shows", "movies", "anime").any { type ->
        val a = block(old, type)
        val b = block(newObj, type)
        a?.stringOrNull("all") != b?.stringOrNull("all") ||
            a?.stringOrNull("removed_from_list") != b?.stringOrNull("removed_from_list")
    }
    val removed = listOf("tv_shows", "movies", "anime").any { type ->
        block(old, type)?.stringOrNull("removed_from_list") != block(newObj, type)?.stringOrNull("removed_from_list")
    }
    val ratings = listOf("tv_shows", "movies", "anime").any { type ->
        block(old, type)?.stringOrNull("rated_at") != block(newObj, type)?.stringOrNull("rated_at")
    }
    val playback = listOf("tv_shows", "movies", "anime").any { type ->
        block(old, type)?.stringOrNull("playback") != block(newObj, type)?.stringOrNull("playback")
    }
    val settings = block(old, "settings")?.stringOrNull("all") != block(newObj, "settings")?.stringOrNull("all")
    val customLists = old.getAsJsonObject("custom_lists")?.getAsJsonObject("lists")?.stringOrNull("all") !=
        newObj.getAsJsonObject("custom_lists")?.getAsJsonObject("lists")?.stringOrNull("all")
    return SimklActivityChanges(
        initial = false,
        watchlist = watchlist,
        removedFromList = removed,
        ratings = ratings,
        playback = playback,
        settings = settings,
        customLists = customLists,
    )
}

internal fun JsonArray.objects(): List<JsonObject> = mapNotNull { it.takeIf { el -> el.isJsonObject }?.asJsonObject }
