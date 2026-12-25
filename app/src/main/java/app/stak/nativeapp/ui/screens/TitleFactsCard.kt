@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package app.stak.nativeapp.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.TitleDetails
import app.stak.nativeapp.data.catalog.titleFactsLine
import app.stak.nativeapp.data.catalog.titleStatusLabel
import app.stak.nativeapp.data.tracking.runtimeMinutes
import app.stak.nativeapp.ui.components.FrostedSurface
import app.stak.nativeapp.ui.components.LocalReducedMotion
import app.stak.nativeapp.ui.components.StakMotion
import app.stak.nativeapp.ui.components.StakRatingBadge
import app.stak.nativeapp.ui.components.StakRing
import app.stak.nativeapp.ui.theme.Lucide
import app.stak.nativeapp.ui.theme.StakAccent
import app.stak.nativeapp.ui.theme.StakAccentInk
import app.stak.nativeapp.ui.theme.StakLine
import app.stak.nativeapp.ui.theme.StakRadius
import app.stak.nativeapp.ui.theme.StakSpace
import app.stak.nativeapp.ui.theme.StakText
import app.stak.nativeapp.ui.theme.StakTextFaint
import app.stak.nativeapp.ui.theme.StakTextMuted
import app.stak.nativeapp.ui.theme.StakTextSoft
import app.stak.nativeapp.ui.theme.TextFont

/**
 * The episode tick strip: at most [maxTicks] bars, filled proportionally to watched/total. An
 * incomplete show never reads as complete (the last tick stays empty while an episode is open).
 */
internal data class EpisodeTicks(val count: Int, val filled: Int)

internal fun episodeTicks(watched: Int, total: Int, maxTicks: Int = 24): EpisodeTicks {
    if (total <= 0) return EpisodeTicks(0, 0)
    val count = total.coerceAtMost(maxTicks.coerceAtLeast(1))
    if (watched <= 0) return EpisodeTicks(count, 0)
    if (watched >= total) return EpisodeTicks(count, count)
    if (count == 1) return EpisodeTicks(count, 0)
    val raw = kotlin.math.round(watched.toFloat() / total * count).toInt()
    return EpisodeTicks(count, raw.coerceIn(1, count - 1))
}

/** Runtime for films, the season count for series when no runtime is known. */
internal fun titleCardRuntimeOrSeasons(media: MediaItem, details: TitleDetails?): String? {
    val runtime = media.runtime?.takeIf { it.isNotBlank() }?.let(::runtimeMinutes)
    if (runtime != null) return runtime
    if (!media.isSeries) return null
    return details?.seasons?.count { it > 0 }?.takeIf { it > 0 }
        ?.let { "$it ${if (it == 1) "season" else "seasons"}" }
}

/** Year, runtime (or the season count) and status - the same facts line the hero always showed. */
internal fun titleCardFacts(media: MediaItem, details: TitleDetails?): String {
    val status = titleStatusLabel(details?.status, details?.seriesType, media.isSeries)
    return titleFactsLine(media.year, titleCardRuntimeOrSeasons(media, details), null, status)
}

internal fun titleCardGenres(media: MediaItem): String = media.genres.take(3).joinToString(" · ")

internal fun titleCardCertification(media: MediaItem, details: TitleDetails?): String? =
    details?.certification?.trim()?.takeIf { it.isNotEmpty() }
        ?: media.certification?.trim()?.takeIf { it.isNotEmpty() }

/**
 * The Watchmen-style data card that tucks under the hero artwork: genres with the age stamp, the
 * facts line, the four rating marks and (for series) the watched row with the episode tick strip.
 * Parental Guide stays in the management column; missing values are simply absent.
 */
@Composable
internal fun TitleFactsCard(
    media: MediaItem,
    details: TitleDetails?,
    ratingsLoading: Boolean,
    watched: Int,
    total: Int,
    gridOpen: Boolean,
    onToggleGrid: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reduced = LocalReducedMotion.current
    val genres = titleCardGenres(media)
    val facts = titleCardFacts(media, details)
    val certification = titleCardCertification(media, details)
    val showProgress = media.isSeries && total > 0
    FrostedSurface(
        modifier = modifier.fillMaxWidth()
            .animateContentSize(if (reduced) snap() else tween(StakMotion.Standard, easing = StakMotion.Ease))
            .testTag("title-facts-card"),
        shape = RoundedCornerShape(StakRadius.Card)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (genres.isNotEmpty() || certification != null) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        genres, Modifier.weight(1f).testTag("title-genres"),
                        fontFamily = TextFont, fontSize = 10.5.sp, lineHeight = 16.sp, color = StakTextMuted,
                        maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                    if (certification != null) {
                        Spacer(Modifier.width(10.dp))
                        StakRatingBadge(certification, size = 10.sp, filled = true)
                    }
                }
            }
            if (facts.isNotBlank()) {
                Text(
                    facts, Modifier.testTag("title-facts-line"),
                    fontFamily = TextFont, fontSize = 11.5.sp, lineHeight = 18.sp, color = StakTextSoft,
                    maxLines = 2, overflow = TextOverflow.Ellipsis
                )
            }
            // The rating slot keeps its height before the scores arrive, so the card
            // does not grow under the reader once the metadata lands.
            Row(
                Modifier.heightIn(min = 20.dp).testTag("title-rating-slot"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedVisibility(
                    visible = details != null,
                    enter = if (reduced) EnterTransition.None else fadeIn(tween(StakMotion.Standard)),
                    exit = if (reduced) ExitTransition.None else fadeOut(tween(StakMotion.Quick))
                ) {
                    details?.let { TitleScoreRow(it, ratingsLoading) }
                }
            }
            if (showProgress) {
                Box(
                    Modifier.fillMaxWidth().height(StakSpace.Hairline)
                        .background(Color.White.copy(alpha = StakLine.HairlineAlpha))
                )
                WatchedRow(watched = watched, total = total, gridOpen = gridOpen, onToggleGrid = onToggleGrid)
                EpisodeTickStrip(watched = watched, total = total)
            }
        }
    }
}

@Composable
private fun WatchedRow(watched: Int, total: Int, gridOpen: Boolean, onToggleGrid: () -> Unit) {
    val fraction = if (total > 0) (watched.toFloat() / total).coerceIn(0f, 1f) else 0f
    Row(
        Modifier.fillMaxWidth().heightIn(min = 36.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StakRing(fraction = fraction, size = 24.dp, complete = watched > 0 && watched >= total)
        Row(
            Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                "$watched / $total",
                fontFamily = TextFont, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                color = if (watched > 0) StakAccentInk else StakText, maxLines = 1
            )
            Text("watched", fontFamily = TextFont, fontSize = 10.sp, color = StakTextMuted, maxLines = 1)
        }
        EpisodeGridToggle(gridOpen, onToggleGrid)
    }
}

@Composable
private fun EpisodeTickStrip(watched: Int, total: Int) {
    val ticks = remember(watched, total) { episodeTicks(watched, total) }
    if (ticks.count <= 0) return
    Row(
        Modifier.fillMaxWidth().padding(top = 2.dp).testTag("episode-ticks"),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        repeat(ticks.count) { index ->
            Box(
                Modifier.weight(1f).height(2.dp).clip(RoundedCornerShape(1.dp))
                    .background(if (index < ticks.filled) StakAccent else Color.White.copy(alpha = .15f))
            )
        }
    }
}

@Composable
private fun EpisodeGridToggle(open: Boolean, onToggle: () -> Unit) {
    Box(
        Modifier.size(36.dp).clip(RoundedCornerShape(StakRadius.Chip))
            .clickable(role = Role.Button, onClick = onToggle)
            .semantics { contentDescription = if (open) "Hide episode rating grid" else "Show episode rating grid" }
            .testTag("episode-rating-grid-toggle"),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
            EpisodeGridMark(18.dp, StakText, StakAccent)
            Icon(
                Lucide.ChevronDown, null, tint = StakTextFaint,
                modifier = Modifier.size(8.dp).graphicsLayer { rotationZ = if (open) 180f else 0f }
            )
        }
    }
}

/** Pure grid mark: a hairline table with one filled cell (accent by default). */
@Composable
private fun EpisodeGridMark(size: Dp = 18.dp, tint: Color = StakText, cell: Color = StakAccent) {
    Canvas(Modifier.size(size)) {
        val s = this.size.minDimension
        val stroke = (s * .065f).coerceAtLeast(1f)
        val inset = stroke / 2f
        drawRoundRect(
            color = tint,
            topLeft = Offset(inset, inset),
            size = Size(s - stroke, s - stroke),
            cornerRadius = CornerRadius(s * .1f),
            style = Stroke(stroke)
        )
        val third = s / 3f
        drawLine(tint, Offset(third, inset), Offset(third, s - inset), strokeWidth = stroke * .8f)
        drawLine(tint, Offset(third * 2, inset), Offset(third * 2, s - inset), strokeWidth = stroke * .8f)
        drawLine(tint, Offset(inset, third), Offset(s - inset, third), strokeWidth = stroke * .8f)
        drawLine(tint, Offset(inset, third * 2), Offset(s - inset, third * 2), strokeWidth = stroke * .8f)
        val pad = stroke * 1.4f
        drawRect(cell, topLeft = Offset(third + pad, third + pad), size = Size(third - pad * 2, third - pad * 2))
    }
}
