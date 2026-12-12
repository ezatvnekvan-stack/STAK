package app.stak.nativeapp.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.SeasonCard
import app.stak.nativeapp.data.Episode
import app.stak.nativeapp.ui.components.LocalReducedMotion
import app.stak.nativeapp.ui.components.StakArtwork
import app.stak.nativeapp.ui.components.StakMotion
import app.stak.nativeapp.ui.theme.StakSurface2
import app.stak.nativeapp.ui.theme.StakText
import app.stak.nativeapp.ui.theme.StakTextMuted
import app.stak.nativeapp.ui.theme.StakTextSoft
import app.stak.nativeapp.ui.theme.TextFont

/**
 * The seasons sit in one horizontal rail of 2:3 posters, so four seasons take one row instead of
 * two screens. The poster is only artwork - no caption, no outline: the name and the episode count
 * under it say everything, and the open season is named again above its episodes. A season without
 * its own poster borrows the show poster, dimmed, so a stand-in is never mistaken for the real one.
 */
@Composable internal fun SeasonRail(
    cards: List<SeasonCard>,
    showPoster: String?,
    selectedSeason: Int,
    expandedSeason: Int?,
    onSelect: (Int) -> Unit,
    onArtwork: (Int) -> Unit
) {
    if (cards.isEmpty()) return
    LazyRow(
        modifier = Modifier.fillMaxWidth().testTag("season-rail"),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(cards, key = { "season-${it.number}" }, contentType = { "season" }) { card ->
            SeasonTile(
                card = card,
                showPoster = showPoster,
                selected = card.number == selectedSeason,
                expanded = card.number == expandedSeason,
                onClick = { onSelect(card.number) },
                onLongPress = { onArtwork(card.number) }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable private fun SeasonTile(
    card: SeasonCard,
    showPoster: String?,
    selected: Boolean,
    expanded: Boolean,
    onClick: () -> Unit,
    onLongPress: () -> Unit
) {
    val shape = RoundedCornerShape(3.dp)
    Column(Modifier.width(96.dp)) {
        Box(
            Modifier.fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(shape)
                .combinedClickable(onClick = onClick, onLongClick = onLongPress)
                .testTag("season-tile-${card.number}")
        ) {
            val own = card.poster
            if (own != null) {
                StakArtwork(own, null, Modifier.fillMaxSize())
            } else if (showPoster != null) {
                // The show poster stands in for a missing season image: dimmed, so it cannot be
                // read as the season's own artwork.
                StakArtwork(showPoster, null, Modifier.fillMaxSize().graphicsLayer { alpha = .55f })
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            card.name.takeIf { it.isNotBlank() } ?: seasonLabel(card.number).lowercase().replaceFirstChar { it.uppercase() },
            fontFamily = TextFont, fontSize = 11.sp, lineHeight = 14.sp,
            color = if (selected || expanded) StakText else StakTextSoft,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            seasonMeta(card),
            fontFamily = TextFont, fontSize = 8.5.sp, letterSpacing = .2.sp, color = StakTextMuted,
            maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis
        )
    }
}

/** "SEASON 2", or "SPECIALS" for season zero. */
internal fun seasonLabel(number: Int): String =
    if (number == 0) "SPECIALS" else "SEASON $number"

/**
 * "9 eps" / "1 ep" - the count only. A season average and a summed runtime both read as numbers
 * nobody asked for on a poster rail; the episode list itself carries the lengths.
 */
internal fun seasonMeta(card: SeasonCard): String {
    val count = card.episodeCount?.takeIf { it > 0 } ?: return ""
    return "$count ${if (count == 1) "ep" else "eps"}"
}

/** What one expanded season draws; equality decides when the crossfade runs. */
private data class SeasonView(
    val number: Int,
    val name: String,
    val meta: String,
    val episodes: List<Episode>,
    val loading: Boolean,
    val failed: Boolean
)

/**
 * The expanded season, unfolded under the rail. No sheet and no popup: the page grows by its own
 * height, the episodes slide in from the top, and a season switch crossfades the block in place.
 */
@Composable internal fun SeasonEpisodesInline(
    visible: Boolean,
    season: SeasonCard?,
    episodes: List<Episode>,
    loading: Boolean,
    failed: Boolean,
    onRetry: () -> Unit,
    onEpisode: (Episode) -> Unit,
    onEpisodeArtwork: (Episode) -> Unit
) {
    val reduced = LocalReducedMotion.current
    val quick = if (reduced) 0 else StakMotion.Quick
    val standard = if (reduced) 0 else StakMotion.Standard
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(animationSpec = tween(if (reduced) 0 else StakMotion.Slow), expandFrom = Alignment.Top) +
            fadeIn(animationSpec = tween(standard)),
        exit = shrinkVertically(animationSpec = tween(quick), shrinkTowards = Alignment.Top) +
            fadeOut(animationSpec = tween(quick))
    ) {
        val view = remember(season?.number, season?.name, episodes, loading, failed) {
            SeasonView(
                number = season?.number ?: 0,
                name = season?.name.orEmpty(),
                meta = season?.let { seasonMeta(it) }.orEmpty(),
                episodes = episodes,
                loading = loading,
                failed = failed
            )
        }
        AnimatedContent(
            targetState = view,
            transitionSpec = {
                (fadeIn(tween(standard)) + slideInVertically(tween(standard)) { it / 8 }) togetherWith
                    (fadeOut(tween(quick)) + slideOutVertically(tween(quick)) { -it / 8 })
            }
        ) { current ->
            Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                Text(
                    listOf(seasonLabel(current.number), current.name.uppercase().takeIf { it.isNotBlank() && it != seasonLabel(current.number) }, current.meta.uppercase().takeIf { it.isNotBlank() })
                        .filterNotNull().joinToString(" · "),
                    Modifier.padding(horizontal = 16.dp),
                    fontFamily = TextFont, fontSize = 8.5.sp, letterSpacing = .9.sp, color = StakTextMuted,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(10.dp))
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
                    else -> DetailEpisodeRail(current.episodes, onEpisode, onLongPress = onEpisodeArtwork)
                }
            }
        }
    }
}
