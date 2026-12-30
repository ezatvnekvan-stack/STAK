package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.ui.components.GlassBarColor
import app.stak.nativeapp.ui.components.Haptic
import app.stak.nativeapp.ui.components.TintedStakArtwork
import app.stak.nativeapp.ui.components.rememberPosterTint
import app.stak.nativeapp.ui.components.stakHaptic
import app.stak.nativeapp.ui.theme.DisplayFont
import app.stak.nativeapp.ui.theme.StakAccent
import app.stak.nativeapp.ui.theme.StakText
import app.stak.nativeapp.ui.theme.StakTextMuted
import app.stak.nativeapp.ui.theme.StakTextSoft
import app.stak.nativeapp.ui.theme.TextFont
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.catalog.ContinueInfo
import app.stak.nativeapp.data.catalog.ContinueMetadata
import app.stak.nativeapp.data.library.NowPlayingProgress
import app.stak.nativeapp.data.library.NowPlayingTracker
import app.stak.nativeapp.data.library.nowPlayingProgressFor
import kotlinx.coroutines.delay

/**
 * Live progress for a Continue Watching row when it is the title currently playing on Jellyfin.
 * Only the matching card collects/tickers (once per second between WebSocket/session updates).
 */
@Composable
internal fun rememberNowPlayingProgress(item: MediaItem): NowPlayingProgress? {
    val playing by NowPlayingTracker.state.collectAsState()
    if (!app.stak.nativeapp.data.library.nowPlayingMatches(item, playing)) return null
    val live by produceState(
        initialValue = nowPlayingProgressFor(item, playing),
        key1 = playing,
    ) {
        while (true) {
            val current = NowPlayingTracker.state.value
            if (!app.stak.nativeapp.data.library.nowPlayingMatches(item, current)) {
                value = null
                break
            }
            value = nowPlayingProgressFor(item, current)
            delay(1_000)
        }
    }
    return live
}

/** Episode name/runtime for a Continue Watching row, fetched once and cached per episode/movie. */
@Composable
internal fun rememberContinueInfo(item: MediaItem, enabled: Boolean = true): ContinueInfo? {
    val all by ContinueMetadata.info.collectAsState()
    val key = ContinueMetadata.key(item)
    LaunchedEffect(key, enabled) { if (enabled) ContinueMetadata.ensure(item) }
    return all[key]
}


/**
 * Compact live-session bar above the dock: ambient tint from the poster, one hairline progress
 * strip and a tap straight to the title. It never shows when Jellyfin reports nothing playing.
 */
@Composable
internal fun NowPlayingMiniPlayer(onOpen: (MediaItem) -> Unit, modifier: Modifier = Modifier) {
    val playing by NowPlayingTracker.state.collectAsState()
    val current = playing ?: return
    val view = LocalView.current
    val position by produceState(initialValue = NowPlayingTracker.positionAt(current), key1 = current) {
        while (true) {
            val latest = NowPlayingTracker.state.value ?: break
            value = NowPlayingTracker.positionAt(latest)
            delay(1_000)
        }
    }
    val progress = if (current.durationMs > 0) (position.toFloat() / current.durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    val tint = rememberPosterTint(current.media.poster ?: current.media.background)
    val shape = RoundedCornerShape(12.dp)
    val media = current.media
    val code = if (media.season != null && media.episode != null) "S%02dE%02d".format(media.season, media.episode) else null
    Column(
        modifier.fillMaxWidth().clip(shape)
            .background(Brush.horizontalGradient(listOf(tint.copy(alpha = .30f), GlassBarColor, GlassBarColor)))
            .border(1.dp, Color.White.copy(alpha = .10f), shape)
            .clickable {
                view.stakHaptic(Haptic.Tap)
                onOpen(media)
            }
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(width = 30.dp, height = 44.dp).clip(RoundedCornerShape(3.dp))) {
                TintedStakArtwork(media.poster ?: media.background, media.name, Modifier.fillMaxWidth().height(44.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    if (current.paused) "PAUSED ON JELLYFIN" else "NOW PLAYING",
                    fontFamily = TextFont, fontSize = 7.5.sp, letterSpacing = 1.sp,
                    color = if (current.paused) StakTextMuted else StakAccent,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    media.name,
                    fontFamily = TextFont, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp,
                    color = StakText, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    code.orEmpty(),
                    fontFamily = TextFont, fontSize = 9.sp, color = StakTextMuted,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                "${(progress * 100).toInt()}%",
                fontFamily = DisplayFont, fontWeight = FontWeight.Black, fontSize = 13.sp, color = StakTextSoft,
            )
        }
        Box(Modifier.fillMaxWidth().height(2.dp).background(Color.White.copy(alpha = .10f))) {
            Box(Modifier.fillMaxWidth(progress).height(2.dp).background(StakAccent))
        }
    }
}
