@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import app.stak.nativeapp.data.*
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlin.math.roundToInt
import app.stak.nativeapp.data.catalog.CinematicArtwork
import app.stak.nativeapp.data.catalog.ContinueArtwork
import app.stak.nativeapp.data.library.jellyfinMediaItem
import app.stak.nativeapp.data.library.NowPlayingProgress
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.net.DirectCatalog
import app.stak.nativeapp.data.net.DirectJellyfin
import app.stak.nativeapp.data.net.text
import app.stak.nativeapp.data.tracking.credentialScope
import app.stak.nativeapp.data.tracking.jellyfinScope
import app.stak.nativeapp.data.catalog.continueBackground
import app.stak.nativeapp.data.catalog.continueImageFallback

@Composable internal fun ContinueRail(
    items: List<MediaItem>,
    artworkLoader: suspend (MediaItem) -> ContinueArtwork = { DirectCatalog().continueArtwork(it, ::continueSeriesMetadata) },
    onOpenTitle: (MediaItem) -> Unit
) {
    val cards = remember(items) { continueCards(items) }
    if (cards.isEmpty()) return
    val scope = credentialScope(NativeRuntime.settings.tmdbKey.orEmpty()) + jellyfinScope()
    val permits = remember { Semaphore(3) }
    BoxWithConstraints(Modifier.fillMaxWidth().testTag("continue-rail")) {
        val width = (maxWidth * .74f).coerceIn(minOf(220.dp, maxWidth * .84f), 276.dp)
        val railState = rememberRailState()
        LazyRow(
            state = railState,
            flingBehavior = rememberRailFling(railState),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(cards, key = { it.jellyfinId ?: it.mediaKey }) { item ->
                val backdrop = when {
                    item.jellyfinSeriesId != null -> item.continueImageFallback ?: item.continueBackground
                    else -> item.continueBackground
                }
                val fallback = ContinueArtwork(backdrop, app.stak.nativeapp.data.artwork.artworkLogo(item.mediaKey, CinematicArtwork.metahubLogo(item.imdbId)))
                val art by produceState(fallback, item.type, item.mediaKey, scope, item.background, item.logo, item.imdbId, item.jellyfinSeriesId, item.jellyfinProviderKeys) {
                    value = try {
                        permits.withPermit { artworkLoader(item) }
                    } catch (c: CancellationException) {
                        throw c
                    } catch (_: Exception) {
                        fallback
                    }
                }
                val next = remember(item, items) { nextEpisodeFor(item, items) }
                ContinueCard(item, art, next, width) { onOpenTitle(item) }
            }
        }
    }
}

/** Resolve only the explicit parent, using the same credential scope as the episode. */
private suspend fun continueSeriesMetadata(id: String): MediaItem? {
    val settings = NativeRuntime.settings
    if (!settings.jellyfinConnected) return null
    val scope = jellyfinScope(settings)
    val user = settings.jellyfinUserId.orEmpty()
    val server = DirectJellyfin.normalizeServer(settings.jellyfinUrl.orEmpty())
    val data = DirectJellyfin.sessionRequest("/Users/$user/Items/$id", expectedScope = scope)
    if (data.text("Id") != id || data.text("Type") != "Series") return null
    return jellyfinMediaItem(data, server)
}

/**
 * The Continue card is a backdrop with a clean title logo and the progress ring, with the episode
 * facts under the image. No percentage and no play glyph: the ring itself is the progress, and an
 * empty ring means the episode has not started.
 */
@Composable private fun ContinueCard(
    item: MediaItem,
    art: ContinueArtwork,
    next: MediaItem?,
    width: androidx.compose.ui.unit.Dp,
    onOpen: () -> Unit
) {
    var menu by remember(item.mediaKey) { mutableStateOf(false) }
    var logoFailed by remember(art.logo) { mutableStateOf(false) }
    val live = rememberNowPlayingProgress(item)
    val info = rememberContinueInfo(item, enabled = live == null)
    val press = rememberPressMotion()
    val status = if (live != null) { if (live.paused) "PAUSED" else "NOW PLAYING" } else continueStatus(item)
    val percent = ((live?.progress ?: item.progress).coerceIn(0f, 1f) * 100).roundToInt()
    val nextCode = next?.let(::continueCode)
    val metaText = continueMeta(item, live, info)
    val titleLine = continueTitleLine(item, info)
    val description = buildString {
        if (live != null) append("Now playing ") else if (item.nextUp) append("Next up ") else append("Continue ")
        append(titleLine)
        if (metaText.isNotBlank()) append(", ").append(metaText)
        if (live != null || !item.nextUp) if (percent > 0) append(", ").append(percent).append("% watched")
        if (nextCode != null && live == null) append(". Next ").append(nextCode)
    }
    val hasLogo = !art.logo.isNullOrBlank() && !logoFailed
    Column(
        Modifier.width(width).testTag("continue-card")
            .semantics(mergeDescendants = true) { contentDescription = description }
            .pressMotion(press)
            .combinedClickable(
                interactionSource = press.source,
                indication = LocalIndication.current,
                onClick = onOpen,
                onLongClick = { menu = true }
            )
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(3.dp)).background(StakSurface)
                .border(1.dp, Color.White.copy(alpha = .10f), RoundedCornerShape(3.dp))
        ) {
            TintedStakArtwork(art.image, null, Modifier.fillMaxSize().testTag("continue-image"), fallbackModel = item.continueImageFallback)
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        .34f to Color.Black.copy(alpha = .04f),
                        .66f to Color.Black.copy(alpha = .46f),
                        1f to Color.Black.copy(alpha = .92f)
                    )
                )
            )
            if (hasLogo) {
                AsyncImage(
                    CinematicArtwork.original(art.logo), null,
                    Modifier.align(Alignment.BottomStart)
                        .padding(start = 12.dp, bottom = 14.dp, end = 56.dp)
                        .width((width * .70f).coerceAtMost(190.dp)).height(30.dp)
                        .testTag("continue-logo"),
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.BottomStart,
                    onError = { logoFailed = true }
                )
            } else {
                // No wordmark: the display title sits on the artwork, so every card keeps the same
                // caption height and the "NEXT UP" line stays aligned across the rail.
                Text(
                    item.name.uppercase(),
                    Modifier.align(Alignment.BottomStart)
                        .padding(start = 12.dp, bottom = 14.dp, end = 56.dp)
                        .testTag("continue-wordmark"),
                    fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp, lineHeight = 16.sp, letterSpacing = .3.sp,
                    color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis
                )
            }
            ContinueRing(item, live)
        }
        Column(Modifier.padding(top = 6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    Modifier.size(4.dp).clip(CircleShape)
                        .background(if (item.nextUp && live == null) Color.White.copy(alpha = .55f) else StakAccent)
                )
                Text(
                    status, fontFamily = TextFont, fontSize = 9.5.sp,
                    letterSpacing = 1.0.sp, color = StakTextMuted, maxLines = 1
                )
                // The same hairline rule the rating strip uses, so the label and its value read
                // as two halves of one line instead of a tiny caption followed by bigger text.
                Box(
                    Modifier.width(1.dp).height(10.dp)
                        .background(Color.White.copy(alpha = .20f))
                        .testTag("continue-divider")
                )
                Text(
                    metaText,
                    Modifier.testTag("continue-info").weight(1f, fill = false),
                    fontFamily = TextFont, fontSize = 9.5.sp, lineHeight = 13.sp,
                    color = StakTextSoft, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                titleLine,
                Modifier.padding(top = 4.dp).testTag("continue-title"),
                fontFamily = TextFont, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 15.sp,
                color = StakText, maxLines = 2, overflow = TextOverflow.Ellipsis
            )
        }
        PosterContextMenu(item, menu, { menu = false }, onOpen)
    }
}

/** The ring is the only progress shape; the dark plate keeps an empty ring visible on artwork. */
@Composable private fun BoxScope.ContinueRing(item: MediaItem, live: NowPlayingProgress?) {
    val fraction = (live?.progress ?: if (item.nextUp) 0f else item.progress).coerceIn(0f, 1f)
    Box(
        Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = 10.dp)
            .size(34.dp).clip(CircleShape)
            .background(Color.Black.copy(alpha = .55f))
            .border(1.dp, Color.White.copy(alpha = .14f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        StakRing(
            fraction = fraction,
            size = 28.dp,
            track = Color.White.copy(alpha = if (item.nextUp && live == null) .30f else .16f),
            modifier = Modifier.testTag("continue-ring")
        )
    }
}
