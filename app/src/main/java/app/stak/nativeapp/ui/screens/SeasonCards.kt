package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.Episode
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.SeasonCard
import app.stak.nativeapp.ui.components.StakArtwork
import app.stak.nativeapp.ui.components.StakMotion
import app.stak.nativeapp.ui.theme.*
import java.util.Locale

/**
 * The season grid: two columns of season posters, each with the episode count and the average
 * runtime underneath. The poster is the season's own; when a season has none the show poster is
 * used with an S-number badge, so the grid never shows a hole.
 */
@Composable internal fun SeasonCardGrid(
    cards: List<SeasonCard>,
    showPoster: String?,
    episodeRuntimeMinutes: Int?,
    selectedSeason: Int,
    onOpen: (Int) -> Unit
) {
    val visible = cards.take(12)
    if (visible.isEmpty()) return
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        visible.chunked(2).forEachIndexed { rowIndex, pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { card ->
                    SeasonPosterCard(
                        card = card,
                        showPoster = showPoster,
                        episodeRuntimeMinutes = episodeRuntimeMinutes,
                        selected = card.number == selectedSeason,
                        onClick = { onOpen(card.number) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable private fun SeasonPosterCard(
    card: SeasonCard,
    showPoster: String?,
    episodeRuntimeMinutes: Int?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val image = card.poster ?: showPoster
    Column(modifier) {
        Box(
            Modifier.fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(6.dp))
                .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
                .then(if (selected) Modifier.border(2.dp, StakAccent, RoundedCornerShape(6.dp)) else Modifier)
        ) {
            StakArtwork(image, null, Modifier.fillMaxSize(), alignment = Alignment.TopCenter, contentScale = ContentScale.Crop)
            if (card.poster == null) {
                Box(
                    Modifier.align(Alignment.TopStart).padding(8.dp)
                        .clip(RoundedCornerShape(4.dp)).background(StakOverlay.copy(alpha = .72f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text("S${card.number}", fontFamily = TextFont, fontSize = 9.sp, letterSpacing = .5.sp, color = StakText)
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            card.name.takeIf { it.isNotBlank() } ?: "Season ${card.number}",
            fontFamily = TextFont, fontSize = 11.5.sp, color = StakText, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(3.dp))
        Text(
            seasonMeta(card, episodeRuntimeMinutes),
            fontFamily = TextFont, fontSize = 9.sp, letterSpacing = .2.sp, color = StakTextMuted, maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** "10 episodes · 8h 20m · 8.7" - only what the provider actually gave. */
internal fun seasonMeta(card: SeasonCard, episodeRuntimeMinutes: Int?): String {
    val parts = mutableListOf<String>()
    card.episodeCount?.let { count ->
        parts += "$count ${if (count == 1) "episode" else "episodes"}"
        if (episodeRuntimeMinutes != null && episodeRuntimeMinutes > 0) {
            val total = count.toLong() * episodeRuntimeMinutes
            val hours = total / 60
            val minutes = total % 60
            parts += when {
                hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
                hours > 0 -> "${hours}h"
                else -> "${minutes}m"
            }
        }
    }
    card.rating?.let { parts += String.format(Locale.US, "%.1f", it) }
    return parts.joinToString(" · ")
}

/**
 * A season opens in a sheet with its episodes. The list is the same episode rail the page used
 * to carry, so a season switch keeps one shape everywhere.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun SeasonEpisodesSheet(
    season: SeasonCard?,
    episodes: List<Episode>,
    loading: Boolean,
    media: MediaItem,
    onEpisode: (Episode) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StakSurface,
        contentColor = StakText,
        dragHandle = null
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 22.dp, bottom = 26.dp)) {
            Text(
                (season?.name ?: "Season").uppercase(), Modifier.fillMaxWidth(),
                fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp,
                letterSpacing = .2.sp, color = StakText, textAlign = TextAlign.Start
            )
            Spacer(Modifier.height(4.dp))
            Text(
                season?.let { seasonMeta(it, null) } ?: "",
                fontFamily = TextFont, fontSize = 9.sp, letterSpacing = .6.sp, color = StakTextMuted
            )
            Spacer(Modifier.height(16.dp))
            if (loading && episodes.isEmpty()) {
                repeat(3) { index ->
                    Box(
                        Modifier.fillMaxWidth().padding(vertical = 5.dp).height(52.dp)
                            .clip(RoundedCornerShape(6.dp)).background(StakSurface2)
                    ) {
                        Spacer(Modifier.fillMaxSize().background(StakSurface3.copy(alpha = .35f)))
                    }
                }
            } else if (episodes.isEmpty()) {
                Text(
                    "No episodes available for this season.",
                    fontFamily = TextFont, fontSize = 11.sp, color = StakTextMuted
                )
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(episodes, key = { "${it.season}:${it.episode}" }, contentType = { "episode" }) { episode ->
                        EpisodeCard(episode) { onEpisode(episode) }
                    }
                }
            }
        }
    }
}
