package app.stak.nativeapp.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.artwork.artworkLogo
import app.stak.nativeapp.data.catalog.CinematicArtwork
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min

/**
 * The poster takeover hero: the featured poster fills the width (cropped from the top), its wordmark
 * sits on the lower third, one facts line under it, and the animated lap marks at the bottom. A page
 * change drifts the poster vertically and dissolves it; nothing is boxed, framed or tilted.
 */
@Composable
internal fun HeroTakeoverStage(
    items: List<MediaItem>,
    onOpenTitle: (MediaItem) -> Unit,
    reducedMotion: Boolean,
    autoPlay: Boolean = true,
    modifier: Modifier = Modifier,
    onHeroPage: (Int) -> Unit = {},
    onSearch: () -> Unit = {},
    onAccount: () -> Unit = {},
) {
    if (items.isEmpty()) return
    val count = items.size
    val reduced = reducedMotion || LocalReducedMotion.current
    val startPage = remember(count) { Int.MAX_VALUE / 2 - (Int.MAX_VALUE / 2 % count) }
    val pager = rememberPagerState(initialPage = startPage, pageCount = { Int.MAX_VALUE })
    val scope = rememberCoroutineScope()
    val latestAuto = rememberUpdatedState(autoPlay)
    LaunchedEffect(pager.settledPage, items) { onHeroPage(Math.floorMod(pager.settledPage, count)) }
    val itemKeys = remember(items) { items.map { it.mediaKey } }
    LaunchedEffect(itemKeys) {
        val aligned = Int.MAX_VALUE / 2 - (Int.MAX_VALUE / 2 % count)
        if (Math.floorMod(pager.currentPage, count) != 0) pager.scrollToPage(aligned)
    }
    LaunchedEffect(count, reduced) {
        if (reduced || count <= 1) return@LaunchedEffect
        while (true) {
            delay(StakMotion.Autoplay.toLong())
            if (latestAuto.value && !pager.isScrollInProgress) {
                pager.animateScrollToPage(pager.settledPage + 1, animationSpec = tween(StakMotion.Hero, easing = StakMotion.Ease))
            }
        }
    }

    val index = Math.floorMod(pager.settledPage, count)
    val current = items[index]
    val ambientSource = rememberArtworkTint(current.cinematicArtwork ?: current.poster)
    val ambient by animateColorAsState(
        ambientSource.value,
        tween(if (reduced) 0 else StakMotion.Quick, easing = StakMotion.Ease),
        label = "takeover-ambient"
    )
    val glow = heroFieldTint(ambient)
    LaunchedEffect(glow) { BackdropTint.tint = glow }

    val screenH = LocalConfiguration.current.screenHeightDp.dp
    val topInset = safeTopInset(8.dp)
    val heroHeight = (screenH * .58f).coerceIn(430.dp, 600.dp)

    Box(modifier.fillMaxWidth().height(heroHeight).testTag("home-hero")) {
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxSize(),
            pageSize = PageSize.Fill,
            beyondViewportPageCount = 1,
            key = { page -> "$page:${items[Math.floorMod(page, count)].mediaKey}" }
        ) { page ->
            val title = items[Math.floorMod(page, count)]
            val offset = (pager.currentPage - page) + pager.currentPageOffsetFraction
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer {
                        // The next poster rises into place instead of sliding sideways.
                        val away = min(1f, abs(offset))
                        translationY = -away * 26.dp.toPx()
                        alpha = 1f - away * .55f
                    }
                    .clickable(role = Role.Button) { onOpenTitle(title) }
                    .testTag("hero-poster-${title.mediaKey}")
            ) {
                StakArtwork(
                    // The textless artwork: the wordmark sits on it, so a baked-in title would double.
                    title.cinematicArtwork ?: title.poster,
                    title.name,
                    Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter
                )
                // Top scrim for the masthead, bottom scrim for the wordmark and the facts.
                Box(
                    Modifier.matchParentSize().background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = .42f),
                            .22f to Color.Transparent,
                            .52f to Color.Transparent,
                            .82f to Color.Black.copy(alpha = .62f),
                            1f to Color.Black.copy(alpha = .82f)
                        )
                    )
                )
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .padding(bottom = 34.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val logo = artworkLogo(title.mediaKey, title.logo ?: CinematicArtwork.metahubLogo(title.imdbId))
                    val markHeight = 58.dp
                    if (logo != null) {
                        var failed by remember(logo) { mutableStateOf(false) }
                        if (!failed) {
                            AsyncImage(
                                model = CinematicArtwork.original(logo),
                                contentDescription = title.name,
                                contentScale = ContentScale.Fit,
                                alignment = Alignment.Center,
                                onError = { failed = true },
                                modifier = Modifier.fillMaxWidth(.64f).height(markHeight)
                            )
                        } else {
                            TitleFallback(title.name, markHeight)
                        }
                    } else {
                        TitleFallback(title.name, markHeight)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        val facts = listOfNotNull(
                            title.year?.takeIf { it.isNotBlank() },
                            title.genres.firstOrNull()?.uppercase()?.takeIf { it.isNotBlank() },
                            heroTakeoverRuntime(title.runtime)
                        ).joinToString(" · ")
                        if (facts.isNotBlank()) {
                            Text(
                                facts, fontFamily = TextFont, fontSize = 8.5.sp, letterSpacing = 1.2.sp,
                                color = StakTextSoft, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        StakRatingBadge(title.certification, size = 8.5.sp, scrim = true)
                    }
                }
            }
        }
        // The masthead sits over the artwork, on a short top scrim of its own.
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(topInset + 10.dp))
            Row(
                Modifier.fillMaxWidth().height(30.dp).padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("STAK", fontFamily = DisplayFont, fontSize = 17.sp, letterSpacing = 3.sp, color = StakText)
                Spacer(Modifier.weight(1f))
                HeroIcon(Lucide.Search, "Search", onSearch)
                Spacer(Modifier.width(4.dp))
                HeroIcon(Lucide.Settings, "Settings", onAccount)
            }
            Spacer(Modifier.weight(1f))
            HeroPagerRail(
                pager = pager,
                count = count,
                index = index,
                reduced = reduced,
                onStep = { direction ->
                    scope.launch {
                        pager.animateScrollToPage(
                            pager.currentPage + direction,
                            animationSpec = tween(if (reduced) 0 else StakMotion.Slow, easing = StakMotion.Ease)
                        )
                    }
                }
            )
            Spacer(Modifier.height(6.dp))
        }
    }
}

/** When a title has no wordmark: the display name, in place of the logo. */
@Composable
private fun TitleFallback(name: String, height: androidx.compose.ui.unit.Dp) {
    Box(Modifier.fillMaxWidth(.86f).height(height), contentAlignment = Alignment.Center) {
        Text(
            name.uppercase(), fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold,
            fontSize = 24.sp, lineHeight = 27.sp, color = StakText, maxLines = 2,
            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
        )
    }
}

/**
 * The animated lap marks: the active pill is read straight from the pager's offset fraction, so a
 * drag shrinks it and slides it toward the page that is coming in. A single sweep crosses the pill
 * when a page settles. Everything is drawn, never measured, so dragging does not recompose.
 */
@Composable
private fun HeroPagerRail(
    pager: PagerState,
    count: Int,
    index: Int,
    reduced: Boolean,
    onStep: (Int) -> Unit
) {
    val sweep = remember { Animatable(1f) }
    LaunchedEffect(pager.settledPage) {
        if (reduced) sweep.snapTo(1f) else {
            sweep.snapTo(0f)
            sweep.animateTo(1f, tween(StakMotion.Slow, easing = StakMotion.Ease))
        }
    }
    Row(
        Modifier.fillMaxWidth().height(30.dp).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Spacer(Modifier.weight(1f))
        if (count > 1) {
            HeroStep("\u2039", "Previous featured title") { onStep(-1) }
            Spacer(Modifier.width(10.dp))
            Canvas(Modifier.width(56.dp).height(12.dp)) {
                val fraction = pager.currentPageOffsetFraction
                val away = min(1f, abs(fraction) * 2f)
                val h = 2.dp.toPx()
                val r = CornerRadius(h / 2f)
                val y = (size.height - h) / 2f
                val cx = size.width / 2f
                val gap = 15.dp.toPx()
                val dot = 4.dp.toPx()
                val pill = 12.dp.toPx()
                drawRoundRect(Color.White.copy(alpha = .30f), Offset(cx - gap - dot / 2f, y), Size(dot, h), r)
                drawRoundRect(Color.White.copy(alpha = .30f), Offset(cx + gap - dot / 2f, y), Size(dot, h), r)
                val width = pill - (pill - dot) * away
                val left = cx - width / 2f + fraction * gap
                drawRoundRect(Color.White, Offset(left, y), Size(width, h), r)
                if (sweep.value < 1f) {
                    val x = left + width * sweep.value
                    drawRoundRect(
                        Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, Color.White.copy(alpha = .55f), Color.Transparent),
                            startX = x - width * .35f,
                            endX = x + width * .35f
                        ),
                        Offset(left, y), Size(width, h), r
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            HeroStep("\u203a", "Next featured title") { onStep(1) }
            Spacer(Modifier.width(12.dp))
        }
        Text(
            "${(index + 1).toString().padStart(2, '0')} / ${heroTakeoverCount(count)}",
            fontFamily = TextFont, fontSize = 7.sp, letterSpacing = 1.6.sp, color = StakTextMuted
        )
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun HeroStep(glyph: String, label: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) .92f else 1f,
        tween(StakMotion.Quick, easing = StakMotion.Ease),
        label = "hero-step-press"
    )
    Box(
        Modifier.size(26.dp).graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Text(glyph, fontFamily = TextFont, fontSize = 14.sp, color = StakTextSoft)
    }
}

@Composable
private fun HeroIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(36.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, label, tint = StakText, modifier = Modifier.size(18.dp))
    }
}

/** "51 min" -> "51M"; a series runtime is the episode length, which is what the line wants. */
private fun heroTakeoverRuntime(raw: String?): String? {
    val value = raw?.trim()?.takeIf { it.isNotBlank() } ?: return null
    val minutes = Regex("(\\d+)").find(value)?.groupValues?.get(1)?.toIntOrNull() ?: return value.uppercase()
    if (minutes <= 0 || minutes > 600) return value.uppercase()
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours > 0 && rest > 0 -> "${hours}H ${rest}M"
        hours > 0 -> "${hours}H"
        else -> "${rest}M"
    }
}

private fun heroTakeoverCount(count: Int): String =
    String.format(java.util.Locale.ENGLISH, "%,d", count).replace(',', ' ')
