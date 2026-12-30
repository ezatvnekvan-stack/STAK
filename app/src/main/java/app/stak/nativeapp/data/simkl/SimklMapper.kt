package app.stak.nativeapp.data.simkl

import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.db.SimklEpisodeEntity
import app.stak.nativeapp.data.db.SimklItemEntity
import app.stak.nativeapp.data.db.SimklListEntity
import app.stak.nativeapp.data.db.SimklListItemEntity
import app.stak.nativeapp.data.db.SimklPlaybackEntity
import app.stak.nativeapp.data.db.SimklProfileEntity
import app.stak.nativeapp.data.db.SimklStatsEntity
import com.google.gson.Gson

private val gson = Gson()

fun SimklItem.toEntity(): SimklItemEntity = SimklItemEntity(
    simklId = simklId,
    kind = kind.name,
    animeType = animeType,
    title = title,
    year = year,
    poster = poster,
    idsJson = gson.toJson(ids),
    status = status,
    watchedEpisodes = watchedEpisodes,
    totalEpisodes = totalEpisodes,
    notAiredEpisodes = notAiredEpisodes,
    lastWatchedAt = lastWatchedAt,
    nextToWatch = nextToWatch,
    addedToWatchlistAt = addedToWatchlistAt,
    userRating = userRating,
    userRatedAt = userRatedAt,
    memoText = memoText,
    memoPrivate = memoPrivate,
    isRewatch = isRewatch,
    rewatchId = rewatchId,
    rewatchStatus = rewatchStatus,
    updatedAt = updatedAt,
)

fun SimklItemEntity.toDomain(): SimklItem = SimklItem(
    simklId = simklId,
    kind = runCatching { SimklKind.valueOf(kind) }.getOrDefault(SimklKind.MOVIE),
    animeType = animeType,
    title = title,
    year = year,
    poster = poster,
    ids = runCatching { gson.fromJson(idsJson, SimklIds::class.java) }.getOrNull() ?: SimklIds(simkl = simklId),
    status = status,
    watchedEpisodes = watchedEpisodes,
    totalEpisodes = totalEpisodes,
    notAiredEpisodes = notAiredEpisodes,
    lastWatchedAt = lastWatchedAt,
    nextToWatch = nextToWatch,
    addedToWatchlistAt = addedToWatchlistAt,
    userRating = userRating,
    userRatedAt = userRatedAt,
    memoText = memoText,
    memoPrivate = memoPrivate,
    isRewatch = isRewatch,
    rewatchId = rewatchId,
    rewatchStatus = rewatchStatus,
    updatedAt = updatedAt,
)

fun SimklEpisodeWatch.toEntity(simklId: Long): SimklEpisodeEntity = SimklEpisodeEntity(simklId, season, episode, watchedAt, title)

fun SimklEpisodeEntity.toDomain(): SimklEpisodeWatch = SimklEpisodeWatch(season, episode, watchedAt, title)

fun SimklPlayback.toEntity(): SimklPlaybackEntity = SimklPlaybackEntity(
    playbackId, kind.name, simklId, title, year, poster, season, episode, progress, pausedAt, gson.toJson(ids)
)

fun SimklPlaybackEntity.toDomain(): SimklPlayback = SimklPlayback(
    playbackId = playbackId,
    kind = runCatching { SimklKind.valueOf(kind) }.getOrDefault(SimklKind.TV),
    simklId = simklId,
    title = title,
    year = year,
    poster = poster,
    season = season,
    episode = episode,
    progress = progress,
    pausedAt = pausedAt,
    ids = runCatching { gson.fromJson(idsJson, SimklIds::class.java) }.getOrNull() ?: SimklIds(simkl = simklId),
)

fun SimklProfile.toEntity(): SimklProfileEntity = SimklProfileEntity(
    userId = userId, name = name, avatar = avatar, plan = plan.wire, timezone = timezone,
    animeTitleLanguage = animeTitleLanguage, hideAnime = hideAnime, spoilersJson = spoilersJson,
    preferencesJson = preferencesJson, updatedAt = updatedAt,
)

fun SimklProfileEntity.toDomain(): SimklProfile = SimklProfile(
    userId = userId, name = name, avatar = avatar, plan = SimklPlan.parse(plan), timezone = timezone,
    animeTitleLanguage = animeTitleLanguage, hideAnime = hideAnime, spoilersJson = spoilersJson,
    preferencesJson = preferencesJson, updatedAt = updatedAt,
)

fun SimklStats.toEntity(): SimklStatsEntity = SimklStatsEntity(
    totalMinutes = totalMinutes, moviesCompleted = moviesCompleted, moviesMinutes = moviesMinutes,
    tvWatching = tvWatching, tvWatchedEpisodes = tvWatchedEpisodes, tvMinutes = tvMinutes,
    animeWatching = animeWatching, animeWatchedEpisodes = animeWatchedEpisodes, animeMinutes = animeMinutes,
    lastWeekMinutes = lastWeekMinutes, fetchedAt = fetchedAt,
)

fun SimklStatsEntity.toDomain(): SimklStats = SimklStats(
    totalMinutes = totalMinutes, moviesCompleted = moviesCompleted, moviesMinutes = moviesMinutes,
    tvWatching = tvWatching, tvWatchedEpisodes = tvWatchedEpisodes, tvMinutes = tvMinutes,
    animeWatching = animeWatching, animeWatchedEpisodes = animeWatchedEpisodes, animeMinutes = animeMinutes,
    lastWeekMinutes = lastWeekMinutes, fetchedAt = fetchedAt,
)

fun SimklListSummary.toEntity(): SimklListEntity = SimklListEntity(
    listId, name, slug, mediaType, type, privacy, role, pinned, itemCount, description, updatedAt, topItemsJson
)

fun SimklListEntity.toDomain(): SimklListSummary = SimklListSummary(
    listId, name, slug, mediaType, type, privacy, role, pinned, itemCount, description, updatedAt, topItemsJson
)

fun SimklListItem.toEntity(): SimklListItemEntity = SimklListItemEntity(
    listId, simklId, title, year, posterUrl, position, userPosition, mediaType, rawJson
)

fun SimklListItemEntity.toDomain(): SimklListItem = SimklListItem(
    listId, simklId, title, year, posterUrl, position, userPosition, mediaType, rawJson
)

/** Read-model adapter for screens that still speak MediaItem (watchlist, history, continue). */
fun SimklItem.toMediaItem(progress: Float = 0f, watched: Boolean? = null): MediaItem {
    val isSeries = kind != SimklKind.MOVIE
    val imdb = ids.imdb?.takeIf { it.startsWith("tt") }
    return MediaItem(
        id = imdb ?: ids.tmdb?.let { "tmdb:$it" } ?: "simkl:$simklId",
        imdbId = imdb,
        type = if (isSeries) "series" else "movie",
        name = title,
        year = year?.toString(),
        poster = posterUrl,
        background = posterUrl,
        progress = progress,
        watched = watched ?: (status == "completed"),
        addedAt = addedToWatchlistAt ?: 0L,
        lastPlayedAt = lastWatchedAt ?: 0L,
    )
}

fun SimklPlayback.toMediaItem(item: SimklItem? = null): MediaItem {
    val mergedIds = if (item != null) {
        SimklIds(
            simkl = item.ids.simkl ?: ids.simkl ?: simklId,
            imdb = item.ids.imdb ?: ids.imdb,
            tmdb = item.ids.tmdb ?: ids.tmdb,
            tvdb = item.ids.tvdb ?: ids.tvdb,
            mal = item.ids.mal ?: ids.mal,
            anidb = item.ids.anidb ?: ids.anidb,
        )
    } else ids.copy(simkl = ids.simkl ?: simklId)
    val mergedKind = item?.kind ?: kind
    val isSeries = mergedKind != SimklKind.MOVIE
    val imdb = mergedIds.imdb?.takeIf { it.startsWith("tt") }
    val posterValue = SimklParser.posterUrl(item?.poster ?: poster)
    return MediaItem(
        id = imdb ?: mergedIds.tmdb?.let { "tmdb:$it" } ?: "simkl:$simklId",
        imdbId = imdb,
        type = if (isSeries) "series" else "movie",
        name = item?.title ?: title,
        year = (item?.year ?: year)?.toString(),
        poster = posterValue,
        background = posterValue,
        season = season,
        episode = episode,
        progress = (progress / 100.0).toFloat().coerceIn(0f, 1f),
        nextUp = isSeries,
        lastPlayedAt = pausedAt ?: 0L,
    )
}

/**
 * Bridge Simkl cache rows into the existing TrackingEntity shape so watched markers, title states
 * and episode checks on Library/Discover/Details keep working without touching every screen.
 */
fun simklTrackingEntities(items: List<SimklItem>, episodes: List<SimklEpisodeEntity>, scope: String): List<app.stak.nativeapp.data.db.TrackingEntity> {
    val out = mutableListOf<app.stak.nativeapp.data.db.TrackingEntity>()
    val episodesByShow = episodes.groupBy { it.simklId }
    for (item in items) {
        val media = item.toMediaItem(watched = item.status == "completed")
        val updatedAt = item.lastWatchedAt ?: item.addedToWatchlistAt ?: 0L
        // Emit every tracked row, including an explicit played=false, so the UI can tell "Simkl says
        // unwatched" apart from "Simkl does not know this title" (and never falls back to stale
        // Jellyfin watched flags for a title Simkl owns).
        out += app.stak.nativeapp.data.tracking.trackingEntity(media, null, item.status == "completed", item.lastWatchedAt ?: 0L, scope, updatedAt)
        if (item.kind == SimklKind.MOVIE) continue
        for (episode in episodesByShow[item.simklId].orEmpty()) {
            val watchedAt = episode.watchedAt ?: continue
            val episodeMeta = app.stak.nativeapp.data.Episode(
                season = episode.season,
                episode = episode.episode,
                name = episode.title ?: "Episode ${episode.episode}",
            )
            out += app.stak.nativeapp.data.tracking.trackingEntity(media, episodeMeta, true, watchedAt, scope, watchedAt)
        }
    }
    return out
}

/** Find the cached Simkl item matching an app title by ids, falling back to title + year. */
fun List<SimklItem>.matchFor(media: MediaItem): SimklItem? {
    val ids = simklIdsOf(media)
    val byId = firstOrNull { it.matches(ids) && (ids.imdb != null || ids.tmdb != null || ids.simkl != null) }
    if (byId != null) return byId
    val name = media.name.trim().lowercase()
    if (name.isBlank()) return null
    return firstOrNull { it.title.trim().lowercase() == name && (media.year == null || it.year == null || it.year.toString() == media.year) }
}
