package app.stak.nativeapp.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.Episode
import app.stak.nativeapp.ui.components.LocalReducedMotion
import app.stak.nativeapp.ui.components.StakArtwork
import app.stak.nativeapp.ui.components.TintedStakArtwork
import app.stak.nativeapp.ui.components.StakMotion
import app.stak.nativeapp.ui.components.StakProgress
import app.stak.nativeapp.ui.theme.*
import app.stak.nativeapp.data.net.number

/**
 * The Details page shows one season as a sideways rail of 16:9 episode cards:
 * still, number, release date with year, title and runtime. No outline and no
 * "next up" label; the rail simply starts at the first unwatched episode.
 */
@Composable fun DetailEpisodeRail(
    episodes: List<Episode>,
    onOpen: (Episode) -> Unit,
    onLongPress: ((Episode) -> Unit)? = null,
    onToggleWatched: ((Episode) -> Unit)? = null,
    watchedDates: Map<Pair<Int, Int>, Long?> = emptyMap()
) {
    if (episodes.isEmpty()) return
    val listState = rememberLazyListState()
    val nextIndex = remember(episodes) { episodes.indexOfFirst { !it.watched } }
    LaunchedEffect(episodes.firstOrNull()?.season, episodes.size) {
        if (nextIndex > 0) listState.scrollToItem(nextIndex.coerceIn(0, episodes.lastIndex))
    }
    LazyRow(
        state = listState,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(episodes, key = { "${it.season}:${it.episode}" }) { episode ->
            EpisodeCard(
                episode, { onOpen(episode) }, onLongPress?.let { press -> { press(episode) } },
                onToggleWatched?.let { toggle -> { toggle(episode) } },
                watchedDate = watchedDates[episode.season to episode.episode],
            )
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable internal fun EpisodeCard(
    episode: Episode,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)? = null,
    onToggleWatched: (() -> Unit)? = null,
    watchedDate: Long? = null,
) {
    val reduced = LocalReducedMotion.current
    val watched = episode.watched
    val ringBackground by animateColorAsState(
        if (watched) StakAccent else Color.Black.copy(alpha = .45f),
        tween(if (reduced) 0 else StakMotion.Quick), label = "episode-ring-bg",
    )
    val ringBorder by animateColorAsState(
        if (watched) StakAccent else StakText.copy(alpha = .55f),
        tween(if (reduced) 0 else StakMotion.Quick), label = "episode-ring-border",
    )
    val checkScale by animateFloatAsState(
        if (watched) 1f else .6f,
        tween(if (reduced) 0 else StakMotion.Standard), label = "episode-ring-check",
    )
    val checkAlpha by animateFloatAsState(
        if (watched) 1f else 0f,
        tween(if (reduced) 0 else StakMotion.Quick), label = "episode-ring-alpha",
    )
    Column(
        Modifier.width(190.dp)
            .combinedClickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick, onLongClick = onLongPress)
            .testTag("episode-card-${episode.season}-${episode.episode}")
            .padding(bottom = 2.dp)
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp)).background(StakText.copy(alpha = .06f))
        ) {
            TintedStakArtwork(episode.image, episode.name, Modifier.fillMaxSize())
            Box(
                Modifier.align(Alignment.TopStart).padding(6.dp)
                    .clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = .55f))
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                Text("E${episode.episode.toString().padStart(2, '0')}", fontFamily = TextFont, fontSize = 9.sp, color = StakText)
            }
            if (onToggleWatched != null) {
                Box(
                    Modifier.align(Alignment.TopEnd).size(44.dp)
                        .clickable(role = Role.Button, onClick = onToggleWatched)
                        .semantics {
                            contentDescription = if (watched) "Mark S${episode.season}E${episode.episode} unwatched"
                            else "Mark S${episode.season}E${episode.episode} watched"
                        },
                    contentAlignment = Alignment.TopEnd,
                ) {
                    Box(
                        Modifier.padding(8.dp).size(24.dp).clip(CircleShape)
                            .background(ringBackground).border(1.5.dp, ringBorder, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Lucide.Check, null, tint = StakText,
                            modifier = Modifier.size(13.dp).graphicsLayer {
                                scaleX = checkScale; scaleY = checkScale; alpha = checkAlpha
                            },
                        )
                    }
                }
            } else if (episode.watched) {
                Icon(
                    Lucide.Check, "Watched on Jellyfin", tint = StakText,
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(14.dp)
                )
            }
            if (episode.progress > 0f && !episode.watched) {
                StakProgress(episode.progress, Modifier.align(Alignment.BottomCenter), height = 3)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            episodeDate(episode),
            fontFamily = TextFont, fontSize = 9.sp, lineHeight = 11.sp, color = StakTextMuted
        )
        Spacer(Modifier.height(2.dp))
        Text(
            episode.name,
            fontFamily = TextFont, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 17.sp,
            color = StakText, maxLines = 2, overflow = TextOverflow.Ellipsis
        )
        val meta = listOfNotNull(
            episode.runtime?.takeIf { it.isNotBlank() },
            if (episode.progress > 0f && !episode.watched) "In progress" else null
        ).joinToString(" · ")
        if (meta.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(meta, fontFamily = TextFont, fontSize = 9.sp, lineHeight = 11.sp, color = StakTextMuted, maxLines = 1)
        }
        watchDateMeta(watchedDate)?.takeIf { watched }?.let { date ->
            Spacer(Modifier.height(2.dp))
            Text("WATCHED \u00b7 $date", fontFamily = TextFont, fontSize = 8.5.sp, lineHeight = 11.sp, letterSpacing = .5.sp, color = StakAccentInk, maxLines = 1)
        }
    }
}

/** "APR 6, 2025" when the provider has a date, otherwise the episode number. */
private fun episodeDate(episode: Episode): String {
    val raw = episode.released?.take(10)
    val formatted = raw?.let {
        runCatching {
            java.time.LocalDate.parse(it)
                .format(java.time.format.DateTimeFormatter.ofPattern("MMM d, yyyy", java.util.Locale.US))
                .uppercase(java.util.Locale.US)
        }.getOrNull()
    }
    return formatted ?: "E${episode.episode.toString().padStart(2, '0')}"
}
