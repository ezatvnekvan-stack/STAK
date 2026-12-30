package app.stak.nativeapp.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.Episode
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.simkl.NextEpisodeRef
import app.stak.nativeapp.data.simkl.SimklPlan
import app.stak.nativeapp.data.simkl.SimklRepository
import app.stak.nativeapp.data.simkl.SimklRuntime
import app.stak.nativeapp.data.simkl.matchFor
import app.stak.nativeapp.data.simkl.nextEpisodeFor
import app.stak.nativeapp.data.simkl.parseNextEpisode
import app.stak.nativeapp.data.simkl.simklStatusLabel
import app.stak.nativeapp.data.simkl.statusOptions
import app.stak.nativeapp.ui.components.GlassAlertDialog
import app.stak.nativeapp.ui.components.GlassBarDivider
import app.stak.nativeapp.ui.components.GlassBarSurface
import app.stak.nativeapp.ui.components.LocalReducedMotion
import app.stak.nativeapp.ui.components.PopupCard
import app.stak.nativeapp.ui.components.StakArtwork
import app.stak.nativeapp.ui.components.TintedStakArtwork
import app.stak.nativeapp.ui.components.StakButton
import app.stak.nativeapp.ui.components.StakButtonVariant
import app.stak.nativeapp.ui.components.StakMotion
import app.stak.nativeapp.ui.components.StakTextField
import app.stak.nativeapp.ui.theme.DisplayFont
import app.stak.nativeapp.ui.theme.Lucide
import app.stak.nativeapp.ui.theme.StakAccent
import app.stak.nativeapp.ui.theme.StakSurface
import app.stak.nativeapp.ui.theme.StakText
import app.stak.nativeapp.ui.theme.StakTextFaint
import app.stak.nativeapp.ui.theme.StakTextMuted
import app.stak.nativeapp.ui.theme.StakTextSoft
import app.stak.nativeapp.ui.theme.TextFont
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

const val CONFIRM_UNWATCH_MOVIE = "unwatch_movie"
const val CONFIRM_CLEAR_SHOW = "clear_show"
const val CONFIRM_REMOVE = "remove"
const val CONFIRM_MARK_SHOW = "mark_show"

/** Which mark-watched action is waiting for its date. */
private data class WatchPrompt(
    val media: MediaItem,
    val season: Int? = null,
    val episode: Int? = null,
    val editing: Boolean = false,
    val initialDate: Long? = null,
    val wholeShow: Boolean = false,
) {
    val episodeCode: String? get() = if (season != null && episode != null) "S%02dE%02d".format(season, episode) else null
}

/** Compact 40 dp Simkl tracking bar on Details: next episode/watched, status, more. No rating control. */
@Composable
fun SimklDetailBar(media: MediaItem, statusRequest: Int = 0, onOpenSeasons: () -> Unit = {}, episodes: List<Episode> = emptyList()) {
    val context = LocalContext.current
    val repository = remember { SimklRuntime.get(context) }
    val state by repository.state.collectAsState()
    val items by repository.items.collectAsState(initial = emptyList())
    val profile by repository.profile.collectAsState(initial = null)
    val lists by repository.lists.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val reduced = LocalReducedMotion.current
    if (!state.connected) return
    val item = remember(items, media.mediaKey) { items.matchFor(media) }
    if (item == null) return
    val plan = profile?.plan ?: state.profile?.plan ?: SimklPlan.FREE

    var statusOpen by remember { mutableStateOf(false) }
    var watchPrompt by remember { mutableStateOf<WatchPrompt?>(null) }
    var moreOpen by remember { mutableStateOf(false) }
    var noteOpen by remember { mutableStateOf(false) }
    var listOpen by remember { mutableStateOf(false) }
    var upgradeOpen by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<String?>(null) }
    var noteDraft by remember { mutableStateOf("") }
    var notePrivate by remember { mutableStateOf(false) }
    var handledStatusRequest by remember { mutableStateOf(statusRequest) }

    LaunchedEffect(statusRequest) {
        if (statusRequest > handledStatusRequest) statusOpen = true
        handledStatusRequest = statusRequest
    }

    fun openNote() {
        noteDraft = item?.memoText.orEmpty()
        notePrivate = item?.memoPrivate ?: false
        noteOpen = true
    }

    Column(Modifier.fillMaxWidth()) {
        GlassBarSurface(Modifier.fillMaxWidth()) {
            if (media.isSeries) {
                val nextRef = if (item?.status == "completed") null else nextEpisodeFor(episodes, item?.nextToWatch)
                val label = when {
                    item == null -> "NOT TRACKED"
                    nextRef != null -> "NEXT ${nextRef.code}"
                    item.status == "plantowatch" || item.status == "hold" -> "UPCOMING"
                    else -> "CAUGHT UP"
                }
                SimklBarCell(
                    label = label,
                    dim = item == null || nextRef == null,
                    onClick = {
                        when {
                            item == null -> statusOpen = true
                            nextRef != null -> watchPrompt = WatchPrompt(media, nextRef.season, nextRef.episode)
                            else -> onOpenSeasons()
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            } else {
                val watched = item?.status == "completed"
                SimklBarCell(
                    label = if (watched) "WATCHED" else "MARK WATCHED",
                    accent = watched,
                    leadingCheck = watched,
                    onClick = {
                        watchPrompt = WatchPrompt(media, editing = watched, initialDate = item?.lastWatchedAt)
                    },
                    modifier = Modifier.weight(1f),
                )
            }
            GlassBarDivider()
            Row(
                Modifier.weight(1f).heightIn(min = 40.dp).clickable(role = Role.Button) { statusOpen = true }
                    .semantics { contentDescription = "Simkl status" },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                SimklStatusPill(item?.status)
                Spacer(Modifier.width(4.dp))
                Icon(Lucide.ChevronDown, null, tint = StakTextMuted, modifier = Modifier.size(11.dp))
            }
            GlassBarDivider()
            Row(
                Modifier.weight(1f).heightIn(min = 40.dp)
                    .clickable(role = Role.Button) { moreOpen = true }
                    .semantics { contentDescription = "More Simkl actions" }
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (state.pendingWrites > 0) {
                    SimklSavingDot()
                    Spacer(Modifier.width(5.dp))
                }
                Text("•••", fontFamily = TextFont, fontSize = 10.sp, letterSpacing = 1.sp, color = StakTextMuted)
            }
        }
        state.syncError?.takeIf { it.isNotBlank() }?.let { error ->
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp, start = 2.dp, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Simkl sync failed · $error",
                    Modifier.weight(1f),
                    fontFamily = TextFont, fontSize = 9.5.sp, lineHeight = 14.sp, color = StakTextMuted,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                StakButton(
                    if (state.pendingWrites > 0) "Retry" else "Sync",
                    { if (state.pendingWrites > 0) repository.retryFailedWrites() else repository.syncNow() },
                    compact = true, variant = StakButtonVariant.Ghost,
                )
            }
        }
    }

    if (statusOpen) {
        PopupCard(onDismiss = { statusOpen = false }) {
            Column(Modifier.fillMaxWidth().padding(18.dp)) {
                Text("Simkl status", fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = StakText)
                Spacer(Modifier.height(6.dp))
                val options = statusOptions(media.isSeries)
                options.forEachIndexed { index, id ->
                    val selected = item?.status == id
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 44.dp)
                            .clickable(role = Role.Button) {
                                statusOpen = false
                                scope.launch { repository.setStatus(media, id) }
                            }.padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            simklStatusLabel(id), Modifier.weight(1f),
                            fontFamily = TextFont, fontSize = 11.5.sp, letterSpacing = .6.sp,
                            color = if (selected) StakAccent else StakText,
                        )
                        if (selected) Icon(Lucide.Check, "Current status", tint = StakAccent, modifier = Modifier.size(15.dp))
                    }
                    if (index != options.lastIndex) {
                        Box(Modifier.fillMaxWidth().height(1.dp).background(StakText.copy(alpha = .07f)))
                    }
                }
                Spacer(Modifier.height(10.dp))
                StakButton("Close", { statusOpen = false }, compact = true, modifier = Modifier.fillMaxWidth())
            }
        }
    }

    if (moreOpen) {
        PopupCard(onDismiss = { moreOpen = false }) {
            Column(Modifier.fillMaxWidth().padding(18.dp)) {
                Text("More", fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = StakText)
                Spacer(Modifier.height(4.dp))
                SimklSheetRow(if (item?.memoText.isNullOrBlank()) "ADD NOTE" else "EDIT NOTE", "›") {
                    moreOpen = false; openNote()
                }
                SimklSheetRow("ADD TO SIMKL LIST", if (plan.supportsCustomLists) "›" else "PRO") {
                    moreOpen = false
                    if (plan.supportsCustomLists) { repository.refreshLists(); listOpen = true } else upgradeOpen = true
                }
                SimklSheetRow("FAVOURITE", if (plan.supportsCustomLists) "›" else "PRO") {
                    moreOpen = false
                    if (plan.supportsCustomLists) scope.launch { repository.setFavorite(media, true) } else upgradeOpen = true
                }
                if (!media.isSeries && item?.status == "completed") {
                    SimklSheetRow("EDIT WATCH DATE", "›") {
                        moreOpen = false
                        watchPrompt = WatchPrompt(media, editing = true, initialDate = item.lastWatchedAt)
                    }
                }
                if (state.rewatchEnabled && plan.supportsRewatch && item?.status == "completed") {
                    SimklSheetRow("START REWATCH", "›") {
                        moreOpen = false; scope.launch { repository.startRewatch(media) }
                    }
                }
                if (media.isSeries && item != null) {
                    if (item.status != "completed") {
                        SimklSheetRow("MARK WHOLE SHOW WATCHED", "›") {
                            moreOpen = false
                            watchPrompt = WatchPrompt(media, wholeShow = true)
                        }
                    }
                    if (item.watchedEpisodes > 0) {
                        SimklSheetRow("CLEAR WATCHED EPISODES", "›") {
                            moreOpen = false; confirm = CONFIRM_CLEAR_SHOW
                        }
                    }
                }
                if (item != null) {
                    SimklSheetRow("REMOVE FROM SIMKL LIBRARY", "›", danger = true) {
                        moreOpen = false; confirm = CONFIRM_REMOVE
                    }
                }
                Spacer(Modifier.height(10.dp))
                StakButton("Close", { moreOpen = false }, compact = true, modifier = Modifier.fillMaxWidth())
            }
        }
    }

    if (noteOpen) {
        PopupCard(onDismiss = { noteOpen = false }) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Note", fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = StakText)
                StakTextField(noteDraft, { noteDraft = it.take(140) }, "Private or public note (140 chars)", singleLine = false, height = 76)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Private", Modifier.weight(1f), fontFamily = TextFont, fontSize = 11.5.sp, color = StakTextSoft)
                    Switch(notePrivate, { notePrivate = it })
                }
                Text("${noteDraft.length}/140", fontFamily = TextFont, fontSize = 9.5.sp, color = StakTextMuted)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StakButton("Cancel", { noteOpen = false }, compact = true, modifier = Modifier.weight(1f))
                    StakButton(
                        "Save",
                        { noteOpen = false; scope.launch { repository.setMemo(media, noteDraft.trim(), notePrivate) } },
                        compact = true, variant = StakButtonVariant.Primary, modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    if (listOpen) {
        PopupCard(onDismiss = { listOpen = false }) {
            Column(Modifier.fillMaxWidth().padding(18.dp)) {
                Text("Add to Simkl list", fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = StakText)
                Spacer(Modifier.height(6.dp))
                if (lists.isEmpty()) {
                    Text("No custom lists yet. Create one on the Simkl lists screen first.", fontFamily = TextFont, fontSize = 11.5.sp, lineHeight = 18.sp, color = StakTextMuted)
                } else {
                    lists.forEach { list ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 44.dp)
                                .clickable(role = Role.Button) {
                                    listOpen = false
                                    scope.launch { repository.addToList(list.listId, media, item) }
                                }.padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(list.name, fontFamily = TextFont, fontSize = 11.5.sp, color = StakText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${list.mediaType.orEmpty()} · ${list.itemCount} items", fontFamily = TextFont, fontSize = 9.sp, color = StakTextMuted)
                            }
                            Icon(Lucide.ChevronRight, null, tint = StakTextMuted, modifier = Modifier.size(13.dp))
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                StakButton("Close", { listOpen = false }, compact = true)
            }
        }
    }

    if (upgradeOpen) {
        GlassAlertDialog(
            onDismissRequest = { upgradeOpen = false }, containerColor = StakSurface,
            title = { Text("Simkl PRO or VIP") },
            text = { Text("Custom lists and favourites require Simkl PRO or VIP. Watch history, ratings and the watchlist still work on the free plan.", fontFamily = TextFont, fontSize = 12.sp, lineHeight = 19.sp) },
            confirmButton = { StakButton("Open simkl.com/vip", { upgradeOpen = false; runCatching { uriHandler.openUri("https://simkl.com/vip/") } }, compact = true) },
            dismissButton = { StakButton("Not now", { upgradeOpen = false }, compact = true) },
        )
    }

    watchPrompt?.let { prompt ->
        val code = prompt.episodeCode
        WatchDateDialog(
            title = if (prompt.editing) "Watched on" else "When did you watch it?",
            subject = if (code != null) "${prompt.media.name} · $code" else prompt.media.name,
            initialDateMillis = prompt.initialDate,
            allowUnknown = true,
            confirmLabel = if (prompt.editing) "Save date" else if (code != null) "Mark episode watched" else "Mark watched",
            onDismiss = { watchPrompt = null },
            onConfirm = { millis ->
                val target = prompt
                watchPrompt = null
                scope.launch {
                    if (target.wholeShow) {
                        repository.setShowWatched(target.media, true, watchedAt = millis)
                    } else if (code != null) {
                        val season = target.season ?: return@launch
                        val episode = target.episode ?: return@launch
                        if (target.editing) repository.editWatchedDate(target.media, Episode(season, episode, "Episode $episode"), millis)
                        else repository.setEpisodeWatched(target.media, season, episode, true, watchedAt = millis)
                    } else if (target.editing) {
                        repository.editWatchedDate(target.media, null, millis)
                    } else {
                        repository.setMovieWatched(target.media, true, watchedAt = millis)
                    }
                }
            },
            onUnwatch = if (prompt.editing && code == null) ({ watchPrompt = null; confirm = CONFIRM_UNWATCH_MOVIE }) else null,
        )
    }

    confirm?.let { kind ->
        val (title, text, confirmLabel) = when (kind) {
            CONFIRM_UNWATCH_MOVIE -> Triple("Mark as unwatched?", "Simkl removes the watch event. The title stays on your watchlist as Plan to Watch.", "Mark unwatched")
            CONFIRM_CLEAR_SHOW -> Triple("Clear watched episodes?", "Every watched episode of ${media.name} is unmarked on Simkl. The show stays in your library.", "Clear watched")
            CONFIRM_MARK_SHOW -> Triple("Mark whole show watched?", "Every episode of ${media.name} is marked watched on Simkl and the show becomes Completed.", "Mark watched")
            else -> Triple("Remove from Simkl library?", "This deletes ${media.name} from your Simkl watchlist and watch history.", "Remove")
        }
        GlassAlertDialog(
            onDismissRequest = { confirm = null }, containerColor = StakSurface,
            title = { Text(title) },
            text = { Text(text, fontFamily = TextFont, fontSize = 12.sp, lineHeight = 19.sp) },
            confirmButton = {
                StakButton(confirmLabel, {
                    confirm = null
                    scope.launch {
                        when (kind) {
                            CONFIRM_UNWATCH_MOVIE -> repository.setMovieWatched(media, false, keepOnWatchlist = true)
                            CONFIRM_CLEAR_SHOW -> repository.setShowWatched(media, false)
                            CONFIRM_MARK_SHOW -> repository.setShowWatched(media, true)
                            else -> repository.removeFromLibrary(media)
                        }
                    }
                }, compact = true, variant = if (kind == CONFIRM_MARK_SHOW) StakButtonVariant.Primary else StakButtonVariant.Destructive)
            },
            dismissButton = { StakButton("Cancel", { confirm = null }, compact = true) },
        )
    }
}

@Composable
private fun SimklBarCell(
    label: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    dim: Boolean = false,
    leadingCheck: Boolean = false,
    trailingChevron: Boolean = false,
    onClick: () -> Unit,
) {
    val reduced = LocalReducedMotion.current
    Row(
        modifier.heightIn(min = 40.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (leadingCheck) {
            Icon(Lucide.Check, null, tint = if (accent) StakAccent else StakTextMuted, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(5.dp))
        }
        AnimatedContent(
            targetState = label,
            transitionSpec = {
                fadeIn(tween(if (reduced) 0 else StakMotion.Quick)) togetherWith fadeOut(tween(if (reduced) 0 else StakMotion.Quick))
            },
            label = "simkl-cell-label",
        ) { text ->
            Text(
                text,
                fontFamily = TextFont, fontSize = 8.5.sp, letterSpacing = .8.sp,
                color = when {
                    accent -> StakAccent
                    dim -> StakTextMuted
                    else -> StakText
                },
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailingChevron) {
            Spacer(Modifier.width(4.dp))
            Icon(Lucide.ChevronDown, null, tint = if (accent) StakAccent else StakTextMuted, modifier = Modifier.size(11.dp))
        }
    }
}

@Composable
private fun SimklSheetRow(label: String, trailing: String, danger: Boolean = false, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable(role = Role.Button, onClick = onClick).padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, Modifier.weight(1f), fontFamily = TextFont, fontSize = 10.sp, letterSpacing = .7.sp, color = if (danger) StakAccent else StakText)
            Text(trailing, fontFamily = TextFont, fontSize = 9.sp, letterSpacing = .6.sp, color = if (danger) StakAccent else StakTextMuted)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(StakText.copy(alpha = .07f)))
    }
}

@Composable
private fun SimklSavingDot() {
    val reduced = LocalReducedMotion.current
    val alpha = if (reduced) 1f else {
        val transition = rememberInfiniteTransition(label = "simkl-saving")
        val value by transition.animateFloat(
            initialValue = .25f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(StakMotion.Loading), RepeatMode.Reverse),
            label = "simkl-saving-alpha",
        )
        value
    }
    Box(Modifier.size(5.dp).clip(CircleShape).background(StakAccent).alpha(alpha))
}

private data class NextEpisodeCardState(
    val ref: NextEpisodeRef?,
    val name: String?,
    val image: String?,
    val date: String?,
    val runtime: String?,
)

/** The actionable "Next episode" card at the top of the About tab. */
@Composable
fun SimklNextEpisodeCard(media: MediaItem, episodes: List<Episode>, onOpenSeasons: () -> Unit) {
    val context = LocalContext.current
    val repository = remember { SimklRuntime.get(context) }
    val state by repository.state.collectAsState()
    val items by repository.items.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val reduced = LocalReducedMotion.current
    var watchRef by remember { mutableStateOf<NextEpisodeRef?>(null) }
    if (!state.connected || !media.isSeries) return
    val item = remember(items, media.mediaKey) { items.matchFor(media) } ?: return
    val sorted = remember(episodes) { episodes.filter { it.season > 0 }.sortedWith(compareBy({ it.season }, { it.episode })) }
    val targetRef = if (item.status == "completed") null else nextEpisodeFor(sorted, item.nextToWatch)
    val targetEpisode = targetRef?.let { t -> sorted.firstOrNull { it.season == t.season && it.episode == t.episode } }
    val cardState = NextEpisodeCardState(
        ref = targetRef,
        name = targetEpisode?.name,
        image = targetEpisode?.image,
        date = targetEpisode?.released?.take(10)?.let { raw ->
            runCatching { LocalDate.parse(raw).format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)).uppercase(Locale.US) }.getOrNull()
        },
        runtime = targetEpisode?.runtime?.takeIf { it.isNotBlank() },
    )
    val standard = if (reduced) 0 else StakMotion.Standard
    val quick = if (reduced) 0 else StakMotion.Quick
    AnimatedContent(
        targetState = cardState,
        transitionSpec = {
            (fadeIn(tween(standard, easing = StakMotion.Ease)) + slideInVertically(tween(standard, easing = StakMotion.Ease)) { it / 10 }) togetherWith
                (fadeOut(tween(quick)) + slideOutVertically(tween(quick)) { -it / 12 })
        },
        label = "simkl-next-episode",
    ) { current ->
        if (current.ref == null) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(StakSurface)
                    .clickable(role = Role.Button, onClick = onOpenSeasons).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(StakAccent.copy(alpha = .10f)).border(1.5.dp, StakAccent, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Lucide.Check, null, tint = StakAccent, modifier = Modifier.size(14.dp))
                }
                val finishedWatching = item.status == "watching" || item.status == "completed"
                Column(Modifier.weight(1f)) {
                    Text(if (finishedWatching) "You're caught up" else "Nothing aired yet", fontFamily = TextFont, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = StakText)
                    Text(
                        if (finishedWatching) "All aired episodes watched." else "New episodes will appear here when they air.",
                        fontFamily = TextFont, fontSize = 9.5.sp, color = StakTextMuted,
                    )
                }
            }
        } else {
            val ref = current.ref
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(StakSurface)
                    .clickable(role = Role.Button, onClick = onOpenSeasons).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.width(104.dp).height(59.dp).clip(RoundedCornerShape(8.dp)).background(StakText.copy(alpha = .06f))) {
                    current.image?.let { TintedStakArtwork(it, current.name.orEmpty(), Modifier.fillMaxSize()) }
                    Box(
                        Modifier.align(Alignment.TopStart).padding(6.dp)
                            .clip(RoundedCornerShape(4.dp)).background(androidx.compose.ui.graphics.Color.Black.copy(alpha = .48f))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(ref.code, fontFamily = TextFont, fontSize = 8.sp, letterSpacing = .5.sp, color = StakText)
                    }
                }
                Column(Modifier.weight(1f)) {
                    current.date?.let { Text(it, fontFamily = TextFont, fontSize = 8.sp, letterSpacing = .5.sp, color = StakTextMuted) }
                    Text(
                        current.name ?: "Episode ${ref.episode}",
                        fontFamily = TextFont, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = StakText,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(vertical = 2.dp),
                    )
                    Text(
                        listOfNotNull(ref.code, current.runtime).joinToString(" · "),
                        fontFamily = TextFont, fontSize = 8.5.sp, color = StakTextMuted,
                    )
                }
                Box(
                    Modifier.size(40.dp).clip(CircleShape)
                        .border(1.dp, StakText.copy(alpha = .14f), CircleShape)
                        .clickable(role = Role.Button) { watchRef = ref }
                        .semantics { contentDescription = "Mark ${ref.code} watched" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Lucide.Check, null, tint = StakText, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
    watchRef?.let { ref ->
        WatchDateDialog(
            title = "When did you watch it?",
            subject = "${media.name} ? ${ref.code}",
            initialDateMillis = null,
            allowUnknown = true,
            confirmLabel = "Mark episode watched",
            onDismiss = { watchRef = null },
            onConfirm = { millis ->
                val target = ref
                watchRef = null
                scope.launch { repository.setEpisodeWatched(media, target.season, target.episode, true, watchedAt = millis) }
            },
        )
    }
}

/** The shared Simkl status pill: one restrained shape for every list and detail surface. */
@Composable
fun SimklStatusPill(status: String?, modifier: Modifier = Modifier) {
    val accent = status == "watching"
    val shape = RoundedCornerShape(50)
    Row(
        modifier.clip(shape)
            .background(if (accent) StakAccent.copy(alpha = .12f) else Color.Transparent)
            .border(1.dp, if (accent) StakAccent.copy(alpha = .55f) else StakText.copy(alpha = .16f), shape)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            Modifier.size(3.dp).clip(CircleShape).background(
                when {
                    accent -> StakAccent
                    status == "completed" -> StakTextSoft
                    else -> StakTextMuted
                }
            )
        )
        Text(
            simklStatusLabel(status),
            fontFamily = TextFont, fontSize = 8.sp, letterSpacing = .8.sp,
            color = if (accent) StakAccent else StakTextSoft, maxLines = 1,
        )
    }
}
