package app.stak.nativeapp.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.Episode
import app.stak.nativeapp.data.SeasonCard
import app.stak.nativeapp.data.simkl.SeasonWatchProgress
import app.stak.nativeapp.data.simkl.SeasonWatchState
import app.stak.nativeapp.data.simkl.seasonWatchProgress
import app.stak.nativeapp.ui.components.GlassBarDivider
import app.stak.nativeapp.ui.components.GlassBarSurface
import app.stak.nativeapp.ui.components.LocalReducedMotion
import app.stak.nativeapp.ui.components.StakMotion
import app.stak.nativeapp.ui.theme.Lucide
import app.stak.nativeapp.ui.theme.StakAccent
import app.stak.nativeapp.ui.theme.StakSurface2
import app.stak.nativeapp.ui.theme.StakText
import app.stak.nativeapp.ui.theme.StakTextMuted
import app.stak.nativeapp.ui.theme.StakTextSoft
import app.stak.nativeapp.ui.theme.TextFont

/** "S3" on a season cell; season zero is the "SP" specials cell. */
internal fun seasonChipLabel(number: Int): String = if (number <= 0) "SP" else "S$number"

/**
 * The order the season picker draws: regular seasons ascending, specials last. A duplicate season
 * number keeps its first card, so a repeated provider row can never draw two identical cells.
 */
internal fun seasonSelectorCards(cards: List<SeasonCard>): List<SeasonCard> {
    val unique = LinkedHashMap<Int, SeasonCard>()
    cards.forEach { card -> if (card.number !in unique) unique[card.number] = card }
    val regular = unique.values.filter { it.number > 0 }.sortedBy { it.number }
    val specials = unique.values.filter { it.number <= 0 }.sortedBy { it.number }
    return regular + specials
}

/** "SEASON 1 · 10 EPISODES", with the season's own name when it is not just "Season 1". */
internal fun seasonHeaderLine(card: SeasonCard?): String {
    if (card == null) return ""
    val label = seasonLabel(card.number)
    val name = card.name.trim().uppercase().takeIf { it.isNotEmpty() && it != label }
    val count = card.episodeCount?.takeIf { it > 0 }?.let { "$it ${if (it == 1) "EPISODE" else "EPISODES"}" }
    return listOfNotNull(label, name, count).joinToString(" · ")
}

/**
 * The season picker: one 40 dp glass bar of fixed 54 dp cells with a sliding white underline and
 * scroll-into-view, so ten seasons stay one row and no season poster is decoded for it. Long press
 * on a cell edits that season's artwork.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SeasonSelector(
    cards: List<SeasonCard>,
    selectedSeason: Int,
    onSelect: (Int) -> Unit,
    onArtwork: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val ordered = remember(cards) { seasonSelectorCards(cards) }
    if (ordered.isEmpty()) return
    val reduced = LocalReducedMotion.current
    val density = LocalDensity.current
    val scroll = rememberScrollState()
    val cell = 54.dp
    val divider = 1.dp
    val pitch = cell + divider
    val height = 40.dp
    val index = ordered.indexOfFirst { it.number == selectedSeason }.coerceAtLeast(0)
    val pillOffset by animateDpAsState(
        targetValue = pitch * index,
        animationSpec = if (reduced) snap() else tween(StakMotion.Standard, easing = StakMotion.Ease),
        label = "season-pill"
    )
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val viewport = maxWidth
        LaunchedEffect(index, ordered.size, viewport) {
            val targetPx = with(density) { (pitch * index - (viewport - cell) / 2).roundToPx() }
            runCatching { scroll.animateScrollTo(targetPx.coerceIn(0, scroll.maxValue)) }
        }
        GlassBarSurface(Modifier.widthIn(max = viewport)) {
            Box(Modifier.horizontalScroll(scroll)) {
                Box(Modifier.width(pitch * ordered.size - divider).height(height)) {
                    Box(
                        Modifier.align(Alignment.BottomStart)
                            .offset(x = pillOffset)
                            .width(cell).height(2.dp)
                            .background(StakText)
                    )
                    Row(Modifier.height(height), verticalAlignment = Alignment.CenterVertically) {
                        ordered.forEachIndexed { position, card ->
                            if (position > 0) GlassBarDivider()
                            val active = card.number == selectedSeason
                            val ink by animateColorAsState(
                                targetValue = if (active) StakText else StakTextMuted,
                                animationSpec = if (reduced) snap() else tween(StakMotion.Standard, easing = StakMotion.Ease),
                                label = "season-ink"
                            )
                            Box(
                                Modifier.width(cell).height(height)
                                    .combinedClickable(
                                        role = Role.Tab,
                                        onClick = { onSelect(card.number) },
                                        onLongClick = { onArtwork(card.number) }
                                    )
                                    .semantics {
                                        contentDescription = if (card.number <= 0) "Specials" else "Season ${card.number}"
                                        selected = active
                                    }
                                    .testTag("season-chip-${card.number}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    seasonChipLabel(card.number),
                                    fontFamily = TextFont,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 11.sp,
                                    letterSpacing = .4.sp,
                                    color = ink,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** "SEASON 2", or "SPECIALS" for season zero. */
internal fun seasonLabel(number: Int): String =
    if (number <= 0) "SPECIALS" else "SEASON $number"

/**
 * "9 eps" / "1 ep" - the count only. A season average and a summed runtime both read as numbers
 * nobody asked for; the episode list itself carries the lengths.
 */
internal fun seasonMeta(card: SeasonCard): String {
    val count = card.episodeCount?.takeIf { it > 0 } ?: return ""
    return "$count ${if (count == 1) "ep" else "eps"}"
}

/** What one selected season draws; equality decides when the crossfade runs. */
private data class SeasonView(
    val number: Int,
    val name: String,
    val episodeCount: Int?,
    val hasCard: Boolean,
    val episodes: List<Episode>,
    val loading: Boolean,
    val failed: Boolean
)

/**
 * The episodes of the selected season, always visible right under the picker. A season switch
 * crossfades the block in place (fade + a short rise); the header names the season and its count,
 * and the palette button on its right edits the selected season's artwork.
 */
@Composable
internal fun SeasonEpisodesSection(
    season: SeasonCard?,
    episodes: List<Episode>,
    loading: Boolean,
    failed: Boolean,
    onRetry: () -> Unit,
    onEpisode: (Episode) -> Unit,
    onEpisodeArtwork: (Episode) -> Unit,
    onArtwork: (Int) -> Unit,
    simklConnected: Boolean = false,
    onToggleEpisodeWatched: ((Episode) -> Unit)? = null,
    onSeasonWatchedToggle: (() -> Unit)? = null,
    watchedDates: Map<Pair<Int, Int>, Long?> = emptyMap(),
) {
    val reduced = LocalReducedMotion.current
    val standard = if (reduced) 0 else StakMotion.Standard
    val quick = if (reduced) 0 else StakMotion.Quick
    val view = remember(season?.number, season?.name, season?.episodeCount, episodes, loading, failed, watchedDates) {
        SeasonView(
            number = season?.number ?: 0,
            name = season?.name.orEmpty(),
            episodeCount = season?.episodeCount,
            hasCard = season != null,
            episodes = episodes,
            loading = loading,
            failed = failed
        )
    }
    AnimatedContent(
        targetState = view,
        transitionSpec = {
            (fadeIn(tween(standard, easing = StakMotion.Ease)) +
                slideInVertically(tween(standard, easing = StakMotion.Ease)) { it / 10 }) togetherWith
                (fadeOut(tween(quick)) + slideOutVertically(tween(quick)) { -it / 12 })
        },
        modifier = Modifier.fillMaxWidth(),
        label = "season-episodes"
    ) { current ->
        val watchedCount = current.episodes.count { it.watched }
        val totalCount = current.episodes.size
        val progress = remember(watchedCount, totalCount) { seasonWatchProgress(watchedCount, totalCount) }
        Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (current.hasCard) {
                    val baseLine = seasonHeaderLine(SeasonCard(current.number, current.name, episodeCount = current.episodeCount))
                    val header = if (simklConnected && totalCount > 0) "$baseLine · $watchedCount/$totalCount WATCHED" else baseLine
                    Text(
                        header,
                        Modifier.weight(1f),
                        fontFamily = TextFont, fontSize = 8.5.sp, letterSpacing = .9.sp, color = StakTextMuted,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    if (simklConnected && totalCount > 0 && onSeasonWatchedToggle != null) {
                        SeasonWatchedRing(progress, current.number, onSeasonWatchedToggle)
                    }
                    Box(
                        Modifier.size(36.dp).clip(CircleShape)
                            .clickable(role = Role.Button) { onArtwork(current.number) }
                            .semantics { contentDescription = "Change season artwork" }
                            .testTag("season-artwork"),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Icon(Lucide.Palette, null, tint = StakTextSoft, modifier = Modifier.size(15.dp))
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(8.dp))
            when {
                current.failed && current.episodes.isEmpty() -> Column(Modifier.padding(horizontal = 16.dp)) {
                    Text("This season could not load.", fontFamily = TextFont, fontSize = 11.sp, color = StakTextMuted)
                    Text(
                        "RETRY", Modifier.padding(top = 8.dp).clickable(role = Role.Button, onClick = onRetry),
                        fontFamily = TextFont, fontSize = 9.sp, letterSpacing = .8.sp, color = StakTextSoft
                    )
                }
                current.episodes.isEmpty() && current.loading -> Box(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(138.dp)
                        .clip(RoundedCornerShape(10.dp)).background(StakSurface2)
                )
                current.episodes.isEmpty() -> Text(
                    "No episodes available for this season.",
                    Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    fontFamily = TextFont, fontSize = 11.sp, color = StakTextMuted
                )
                else -> DetailEpisodeRail(
                    current.episodes, onEpisode, onLongPress = onEpisodeArtwork,
                    onToggleWatched = if (simklConnected) onToggleEpisodeWatched else null,
                    watchedDates = watchedDates,
                )
            }
        }
    }
}

@Composable
private fun SeasonWatchedRing(progress: SeasonWatchProgress, seasonNumber: Int, onClick: () -> Unit) {
    val reduced = LocalReducedMotion.current
    val fraction by animateFloatAsState(
        targetValue = progress.fraction,
        animationSpec = tween(if (reduced) 0 else StakMotion.Slow, easing = StakMotion.Ease),
        label = "season-ring-progress",
    )
    val checkAlpha by animateFloatAsState(
        targetValue = if (progress.state == SeasonWatchState.FULL) 1f else 0f,
        animationSpec = tween(if (reduced) 0 else StakMotion.Standard, easing = StakMotion.Ease),
        label = "season-ring-check",
    )
    val description = when (progress.state) {
        SeasonWatchState.FULL -> "Season $seasonNumber: ${progress.watched} of ${progress.total} watched. Clear watched episodes."
        else -> "Season $seasonNumber: ${progress.watched} of ${progress.total} watched. Mark whole season watched."
    }
    Box(
        Modifier.size(44.dp).clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .testTag("season-watched-toggle"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(22.dp)) {
            val stroke = 1.6.dp.toPx()
            val radius = size.minDimension / 2f - stroke
            val center = Offset(size.width / 2f, size.height / 2f)
            if (progress.state == SeasonWatchState.FULL) {
                drawCircle(StakAccent.copy(alpha = .14f), radius = size.minDimension / 2f, center = center)
            }
            drawCircle(StakText.copy(alpha = .18f), radius = radius, center = center, style = Stroke(stroke))
            if (fraction > 0f) {
                drawArc(
                    color = StakAccent,
                    startAngle = -90f,
                    sweepAngle = 360f * fraction,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
        }
        Icon(
            Lucide.Check, null, tint = StakAccent,
            modifier = Modifier.size(12.dp).alpha(checkAlpha),
        )
    }
}
