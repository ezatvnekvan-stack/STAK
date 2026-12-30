package app.stak.nativeapp.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.stak.nativeapp.ui.components.LocalReducedMotion
import app.stak.nativeapp.ui.components.StakMotion
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.Episode
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.simkl.SimklCalendarEntry
import app.stak.nativeapp.data.simkl.SimklItem
import app.stak.nativeapp.data.simkl.SimklKind
import app.stak.nativeapp.data.simkl.SimklRepository
import app.stak.nativeapp.data.simkl.SimklState
import app.stak.nativeapp.data.simkl.SimklTime
import app.stak.nativeapp.data.simkl.activePlaybackRows
import app.stak.nativeapp.data.simkl.toMediaItem
import app.stak.nativeapp.ui.components.GlassAlertDialog
import app.stak.nativeapp.ui.components.PopupCard
import app.stak.nativeapp.ui.components.StakButton
import app.stak.nativeapp.ui.components.StakButtonVariant
import app.stak.nativeapp.ui.components.StakPageHeader
import app.stak.nativeapp.ui.components.StakTextField
import app.stak.nativeapp.ui.theme.DisplayFont
import app.stak.nativeapp.ui.theme.Lucide
import app.stak.nativeapp.ui.theme.StakSurface
import app.stak.nativeapp.ui.theme.StakText
import app.stak.nativeapp.ui.theme.StakTextMuted
import app.stak.nativeapp.ui.theme.StakTextSoft
import app.stak.nativeapp.ui.theme.TextFont
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private data class SimklHistoryRow(
    val item: SimklItem,
    val season: Int? = null,
    val episode: Int? = null,
    val episodeTitle: String? = null,
    val watchedAt: Long? = null,
)

private data class SimklContinueRow(val media: MediaItem, val label: String, val progress: Float)

@Composable
fun SimklTrackingScreen(
    repository: SimklRepository,
    onOpenTitle: (MediaItem) -> Unit,
    onOpenAccount: () -> Unit = {},
    onOpenLists: () -> Unit = {},
) {
    val state by repository.state.collectAsState()
    val items by repository.items.collectAsState(initial = emptyList())
    val episodes by repository.episodes.collectAsState(initial = emptyList())
    val playback by repository.playback.collectAsState(initial = emptyList())
    val stats by repository.stats.collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf("overview") }
    var selectedHistory by remember { mutableStateOf<SimklHistoryRow?>(null) }
    var pendingHistoryUnwatch by remember { mutableStateOf<SimklHistoryRow?>(null) }
    var calendarEntries by remember { mutableStateOf<List<SimklCalendarEntry>?>(null) }
    var calendarError by remember { mutableStateOf<String?>(null) }
    var calendarLoading by remember { mutableStateOf(false) }

    val history = remember(items, episodes) {
        val rows = mutableListOf<SimklHistoryRow>()
        val episodesByShow = episodes.groupBy { it.simklId }
        for (item in items) {
            if (item.kind == SimklKind.MOVIE) {
                if (item.status == "completed" || item.lastWatchedAt != null) rows += SimklHistoryRow(item, watchedAt = item.lastWatchedAt)
            } else {
                for (episode in episodesByShow[item.simklId].orEmpty()) {
                    if (episode.watchedAt != null) rows += SimklHistoryRow(item, episode.season, episode.episode, episode.title, episode.watchedAt)
                }
            }
        }
        rows.sortedByDescending { it.watchedAt ?: Long.MIN_VALUE }.take(250)
    }
    val continueRows = remember(items, playback, episodes) {
        val rows = mutableListOf<SimklContinueRow>()
        val watchedByShow = episodes.groupBy { it.simklId }.mapValues { (_, list) -> list.filter { it.watchedAt != null }.map { it.season to it.episode }.toSet() }
        val activePlayback = activePlaybackRows(playback, items, watchedByShow)
        for (pb in activePlayback) {
            val episodeLabel = if (pb.season != null && pb.episode != null) "S%02dE%02d · ".format(pb.season, pb.episode) else ""
            val progressLabel = if (pb.progress > 0.0) "${pb.progress.roundToInt()}% watched" else "Paused"
            rows += SimklContinueRow(pb.toMediaItem(items.firstOrNull { it.simklId == pb.simklId }), "$episodeLabel$progressLabel", (pb.progress / 100.0).toFloat())
        }
        val playbackIds = activePlayback.map { it.simklId }.toSet()
        for (item in items.filter { it.status == "watching" && it.nextToWatch != null && it.simklId !in playbackIds }.sortedByDescending { it.lastWatchedAt ?: 0L }) {
            rows += SimklContinueRow(item.toMediaItem(progress = 0f, watched = false), "Next ${item.nextToWatch}", 0f)
        }
        rows
    }
    val watching = remember(items) { items.filter { it.status == "watching" }.sortedByDescending { it.lastWatchedAt ?: 0L } }
    val activity = remember(items, episodes) { app.stak.nativeapp.data.simkl.watchActivity(episodes, items, days = 30) }
    val calendarSignature = remember(items) {
        items.filter { it.status == "watching" || it.status == "plantowatch" || it.status == "hold" }
            .sortedBy { it.simklId }.joinToString(",") { "${it.simklId}:${it.status}" }
    }

    LaunchedEffect(tab, state.connected, calendarSignature) {
        if (tab == "calendar" && state.connected) {
            calendarLoading = true
            calendarError = null
            try {
                calendarEntries = repository.upcomingCalendar()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                calendarError = error.message ?: "Could not load the Simkl calendar."
            } finally {
                calendarLoading = false
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 20.dp, 16.dp, 128.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    StakPageHeader("Tracking", modifier = Modifier.weight(1f))
                    Text("SIMKL", fontFamily = TextFont, fontSize = 9.5.sp, letterSpacing = 1.sp, color = StakTextMuted, modifier = Modifier.padding(horizontal = 6.dp))
                    IconButton(onClick = { repository.syncNow() }, enabled = !state.syncing) {
                        Icon(Lucide.Refresh, "Sync Simkl", tint = StakTextMuted, modifier = Modifier.size(20.dp))
                    }
                }
                StakSegments(
                    listOf("overview" to "OVERVIEW", "history" to "HISTORY", "calendar" to "CALENDAR", "stats" to "STATS"),
                    selected = tab, onSelect = { tab = it }, modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(4.dp))
                if (state.syncing) Text("Syncing with Simkl…", fontFamily = TextFont, fontSize = 10.sp, color = StakTextMuted)
                state.syncError?.let { error ->
                    Spacer(Modifier.height(4.dp))
                    Text(error, fontFamily = TextFont, fontSize = 10.5.sp, lineHeight = 16.sp, color = StakTextSoft)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (state.pendingWrites > 0) StakButton("Retry pending", { repository.retryFailedWrites() }, compact = true)
                        StakButton("Simkl settings", onOpenAccount, compact = true, variant = StakButtonVariant.Ghost)
                    }
                }
            }
        }

        when (tab) {
            "overview" -> {
                if (continueRows.isEmpty() && watching.isEmpty()) {
                    item {
                        StakState(
                            "Nothing in progress",
                            "Mark episodes watched or add titles to Plan to Watch on Simkl and they will appear here.",
                            "Simkl settings", onOpenAccount,
                        )
                    }
                } else {
                    if (continueRows.isNotEmpty()) {
                        item { StakGroupHeader("Continue watching", continueRows.size, number = 1) }
                        items(continueRows.size, key = { "continue-${continueRows[it].media.type}:${continueRows[it].media.mediaKey}:${continueRows[it].label}" }) { index ->
                            val row = continueRows[index]
                            StakRow(
                                poster = row.media.poster,
                                title = row.media.name,
                                meta = listOfNotNull(row.media.year, row.label),
                                onClick = { onOpenTitle(row.media) },
                            )
                        }
                    }
                    if (watching.isNotEmpty()) {
                        item { StakGroupHeader("Watching", watching.size, number = 2) }
                        items(watching.size, key = { "watching-${watching[it].simklId}" }) { index ->
                            val item = watching[index]
                            val media = item.toMediaItem(watched = false)
                            StakRow(
                                poster = media.poster,
                                title = item.title,
                                meta = listOfNotNull(
                                    item.year?.toString(),
                                    item.nextToWatch?.let { "Next $it" },
                                    if (item.totalEpisodes > 0) "${item.watchedEpisodes}/${item.totalEpisodes} episodes" else null,
                                ),
                                onClick = { onOpenTitle(media) },
                                trailing = { SimklStatusPill(item.status) },
                            )
                        }
                    }
                }
                item {
                    Spacer(Modifier.height(6.dp))
                    if (state.profile?.plan?.supportsCustomLists == true) {
                        StakButton("Simkl lists & favourites", onOpenLists, compact = true)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("The Jellyfin plugin scrobbles playback into Simkl. Changes made here update Simkl directly.", fontFamily = TextFont, fontSize = 10.sp, lineHeight = 15.sp, color = StakTextMuted)
                }
            }
            "history" -> {
                if (history.isEmpty()) {
                    item { StakState("No watch history yet", "Watched movies and episodes synced from Simkl will show up here.") }
                } else {
                    items(history.size, key = { "history-${history[it].item.simklId}:${history[it].season}:${history[it].episode}:${history[it].watchedAt}" }) { index ->
                        val row = history[index]
                        val media = row.item.toMediaItem(watched = true)
                        val title = if (row.season != null && row.episode != null) "${row.item.title} · S${row.season}E${row.episode}" else row.item.title
                        StakRow(
                            poster = media.poster,
                            title = title,
                            meta = listOfNotNull(
                                formatDay(row.watchedAt),
                                row.episodeTitle?.takeIf { it.isNotBlank() },
                            ),
                            onClick = { onOpenTitle(media) },
                            onLongClick = { selectedHistory = row },
                        )
                    }
                    item { Text("Long-press a history row to edit its date or mark it unwatched.", fontFamily = TextFont, fontSize = 10.sp, color = StakTextMuted) }
                }
            }
            "calendar" -> {
                if (calendarLoading) item { Text("Loading Simkl calendar…", fontFamily = TextFont, fontSize = 11.sp, color = StakTextMuted) }
                calendarError?.let { error -> item { Text(error, fontFamily = TextFont, fontSize = 11.sp, color = StakTextSoft) } }
                val entries = calendarEntries.orEmpty()
                if (!calendarLoading && calendarError == null && entries.isEmpty()) {
                    item { StakState("Nothing upcoming", "Episodes and releases for titles in your Simkl watchlist appear here for the next few weeks.") }
                }
                items(entries.size, key = { "cal-${entries[it].kind}-${entries[it].simklId}-${entries[it].dateMillis}-${entries[it].episode}" }) { index ->
                    val entry = entries[index]
                    val epLabel = when {
                        entry.season != null && entry.episode != null -> "S${entry.season}E${entry.episode}"
                        entry.episode != null -> "E${entry.episode}"
                        else -> null
                    }
                    val media = MediaItem(
                        id = "simkl:${entry.simklId}",
                        type = if (entry.kind == SimklKind.MOVIE) "movie" else "series",
                        name = entry.showTitle,
                        poster = entry.posterUrl,
                        background = entry.posterUrl,
                    )
                    StakRow(
                        poster = entry.posterUrl,
                        title = entry.showTitle,
                        meta = listOfNotNull(
                            calendarDateLabel(entry),
                            listOfNotNull(epLabel, entry.episodeTitle).joinToString(" · ").takeIf { it.isNotBlank() },
                            if (entry.finaleType != null) finaleLabel(entry.finaleType) else null,
                        ),
                        onClick = { onOpenTitle(media) },
                    )
                }
            }
            else -> {
                item {
                    SimklStatsPanel(
                        stats = stats,
                        items = items,
                        episodes = episodes,
                        activity = activity,
                        loading = state.statsLoading,
                        onRefresh = { repository.refreshStats() },
                    )
                }
            }
        }
    }

    selectedHistory?.let { row ->
        val media = row.item.toMediaItem(watched = true)
        val episode = row.season?.let { s -> row.episode?.let { e -> Episode(s, e, row.episodeTitle ?: "Episode $e") } }
        val subject = if (row.season != null && row.episode != null) "${row.item.title} \u00b7 S${row.season}E${row.episode}" else row.item.title
        WatchDateDialog(
            title = "Watched on",
            subject = subject,
            initialDateMillis = row.watchedAt,
            allowUnknown = true,
            confirmLabel = "Save date",
            onDismiss = { selectedHistory = null },
            onConfirm = { millis ->
                selectedHistory = null
                scope.launch { repository.editWatchedDate(media, episode, millis) }
            },
            onUnwatch = { selectedHistory = null; pendingHistoryUnwatch = row },
        )
    }
    pendingHistoryUnwatch?.let { row ->
        GlassAlertDialog(
            onDismissRequest = { pendingHistoryUnwatch = null },
            containerColor = StakSurface,
            title = { Text("Mark as unwatched?", fontFamily = DisplayFont) },
            text = {
                Text(
                    if (row.season != null && row.episode != null) "This removes ${row.item.title} S${row.season}E${row.episode} from your Simkl watched history."
                    else "This removes ${row.item.title} from your Simkl watched history.",
                    fontFamily = TextFont, fontSize = 12.sp, lineHeight = 19.sp,
                )
            },
            confirmButton = {
                StakButton("Mark unwatched", {
                    pendingHistoryUnwatch = null
                    val media = row.item.toMediaItem(watched = true)
                    scope.launch {
                        if (row.season != null && row.episode != null) repository.setEpisodeWatched(media, row.season, row.episode, false)
                        else repository.setMovieWatched(media, false, keepOnWatchlist = true)
                    }
                }, compact = true, variant = StakButtonVariant.Destructive)
            },
            dismissButton = { StakButton("Cancel", { pendingHistoryUnwatch = null }, compact = true) },
        )
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontFamily = TextFont, fontSize = 11.5.sp, color = StakTextMuted, modifier = Modifier.weight(1f))
        Text(value, fontFamily = app.stak.nativeapp.ui.theme.DisplayFont, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = StakText)
    }
}

private fun formatDay(ms: Long?): String {
    if (ms == null || SimklTime.isUnknown(ms)) return "Date unknown"
    val date = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()
    return date.format(DateTimeFormatter.ofPattern("MMM d, yyyy"))
}

private fun calendarDateLabel(entry: SimklCalendarEntry): String {
    val instant = Instant.ofEpochMilli(entry.dateMillis)
    if (!entry.hasTime) {
        val zone = if (entry.kind == SimklKind.ANIME) ZoneId.of("Asia/Tokyo") else ZoneId.of("America/New_York")
        return instant.atZone(zone).toLocalDate().format(DateTimeFormatter.ofPattern("MMM d"))
    }
    return instant.atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("MMM d, HH:mm"))
}

private fun finaleLabel(type: Int): String = when (type) {
    1 -> "Mid-season finale"
    2 -> "Season finale"
    3 -> "Series finale"
    else -> ""
}


@Composable
private fun SimklStatsPanel(
    stats: app.stak.nativeapp.data.simkl.SimklStats?,
    items: List<SimklItem>,
    episodes: List<app.stak.nativeapp.data.db.SimklEpisodeEntity>,
    activity: List<app.stak.nativeapp.data.simkl.WatchActivityDay>,
    loading: Boolean,
    onRefresh: () -> Unit,
) {
    val localMovies = items.count { it.kind == SimklKind.MOVIE && it.status == "completed" }
    val localEpisodes = episodes.count { it.watchedAt != null }
    val recent = activity.sumOf { it.count }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        StakGroupHeader("All time", number = 1)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatHeroCard("Watch time", stats?.totalMinutes?.div(60)?.toString() ?: "-", "H", Modifier.weight(1f))
            StatHeroCard("Movies", stats?.moviesCompleted?.toString() ?: localMovies.toString(), "WATCHED", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatHeroCard("TV episodes", stats?.tvWatchedEpisodes?.toString() ?: localEpisodes.toString(), "WATCHED", Modifier.weight(1f))
            StatHeroCard("Anime", stats?.animeWatchedEpisodes?.toString() ?: "-", "EPISODES", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            StakGroupHeader("Last 30 days", number = 2, modifier = Modifier.weight(1f))
            Text("$recent WATCHED", fontFamily = TextFont, fontSize = 9.sp, letterSpacing = .8.sp, color = StakTextMuted)
        }
        ActivityStrip(activity)
        Text(
            "Simkl statistics load on request. The strip uses your synced watch history.",
            fontFamily = TextFont, fontSize = 9.5.sp, lineHeight = 15.sp, color = StakTextMuted,
        )
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("LAST 7 DAYS", fontFamily = TextFont, fontSize = 8.sp, letterSpacing = 1.sp, color = StakTextMuted)
                Text(
                    stats?.let { "${it.lastWeekMinutes / 60} H" } ?: "NOT LOADED",
                    fontFamily = DisplayFont, fontWeight = FontWeight.Black, fontSize = 18.sp, color = StakText,
                )
            }
            StakButton(if (loading) "Refreshing..." else if (stats == null) "Load statistics" else "Refresh", onRefresh, compact = true, enabled = !loading)
        }
    }
}

@Composable
private fun StatHeroCard(label: String, value: String, unit: String, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
            .background(StakSurface.copy(alpha = .72f))
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(label.uppercase(), fontFamily = TextFont, fontSize = 8.sp, letterSpacing = 1.sp, color = StakTextMuted)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(value, fontFamily = DisplayFont, fontWeight = FontWeight.Black, fontSize = 24.sp, lineHeight = 27.sp, color = StakText, maxLines = 1)
            Text(unit, fontFamily = TextFont, fontSize = 7.5.sp, letterSpacing = .8.sp, color = StakTextMuted, modifier = Modifier.padding(bottom = 4.dp))
        }
    }
}

@Composable
private fun ActivityStrip(days: List<app.stak.nativeapp.data.simkl.WatchActivityDay>) {
    val reduced = LocalReducedMotion.current
    val max = (days.maxOfOrNull { it.count } ?: 0).coerceAtLeast(1)
    val total = days.sumOf { it.count }
    Column(
        Modifier.fillMaxWidth()
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
            .background(StakSurface.copy(alpha = .55f))
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .semantics { contentDescription = "Watch activity in the last ${days.size} days: $total watched items" },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(58.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
            days.forEach { day ->
                val fraction by animateFloatAsState(
                    targetValue = if (total == 0) 0f else (day.count.toFloat() / max).coerceIn(0f, 1f),
                    animationSpec = if (reduced) snap() else tween(StakMotion.Slow, easing = StakMotion.Ease),
                    label = "activity-bar",
                )
                Box(
                    Modifier.weight(1f).fillMaxHeight()
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = .05f)),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    if (fraction > 0f) {
                        Box(
                            Modifier.fillMaxWidth().fillMaxHeight(fraction)
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(2.dp))
                                .background(app.stak.nativeapp.ui.theme.StakAccent)
                        )
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(if (days.isEmpty()) "" else days.first().date.format(DateTimeFormatter.ofPattern("MMM d", java.util.Locale.US)).uppercase(java.util.Locale.US), fontFamily = TextFont, fontSize = 8.sp, letterSpacing = .6.sp, color = StakTextMuted)
            Spacer(Modifier.weight(1f))
            Text(if (days.isEmpty()) "" else days.last().date.format(DateTimeFormatter.ofPattern("MMM d", java.util.Locale.US)).uppercase(java.util.Locale.US), fontFamily = TextFont, fontSize = 8.sp, letterSpacing = .6.sp, color = StakTextMuted)
        }
    }
}
