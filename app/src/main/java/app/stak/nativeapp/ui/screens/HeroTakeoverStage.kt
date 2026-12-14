package app.stak.nativeapp.ui.screens

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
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
 * sits on the lower third, two tiers of facts under it, and a tick ladder at the bottom. The poster
 * itself is masked away at the bottom, so the artwork dissolves into the page instead of ending on a
 * band; a page change rises the next poster into place.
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
            modifier = Modifier.fillMaxSize().clipToBounds(),
            pageSize = PageSize.Fill,
            // No neighbour is composed: a full-width poster must never peek at the edge.
            beyondViewportPageCount = 0,
            key = { page -> "$page:${items[Math.floorMod(page, count)].mediaKey}" }
        ) { page ->
            val title = items[Math.floorMod(page, count)]
            val offset = (pager.currentPage - page) + pager.currentPageOffsetFraction
            val away = min(1f, abs(offset))
            Box(
                Modifier.fillMaxSize().clipToBounds()
                    .graphicsLayer {
                        // The next poster rises from below while the leaving one drifts up: a curtain,
                        // not a sideways slide.
                        translationY = away * 26.dp.toPx()
                        val scale = 1f + away * .02f
                        scaleX = scale
                        scaleY = scale
                        alpha = 1f - away * .65f
                    }
                    .clickable(role = Role.Button) { onOpenTitle(title) }
                    .testTag("hero-poster-${title.mediaKey}")
            ) {
                // Picture and scrim dissolve into the page: the mask ends in transparency, so the
                // hero has no bottom edge and no band of its own.
                Box(
                    Modifier.matchParentSize().drawWithContent {
                        drawContent()
                        drawRect(
                            Brush.verticalGradient(
                                0f to Color.White,
                                .62f to Color.White,
                                .80f to Color.White.copy(alpha = .45f),
                                .90f to Color.Transparent,
                                1f to Color.Transparent
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }
                ) {
                    StakArtwork(
                        // The textless artwork: the wordmark sits on it, so a baked-in title would double.
                        title.cinematicArtwork ?: title.poster,
                        title.name,
                        Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter
                    )
                    Box(
                        Modifier.matchParentSize().background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = .42f),
                                .22f to Color.Transparent,
                                .52f to Color.Transparent,
                                .84f to Color.Black.copy(alpha = .55f),
                                1f to Color.Black.copy(alpha = .72f)
                            )
                        )
                    )
                }
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = 92.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val active = pager.settledPage == page
                    val reveal = remember { Animatable(if (active && !reduced) 0f else 1f) }
                    LaunchedEffect(active) {
                        if (reduced) reveal.snapTo(if (active) 1f else 0f)
                        else if (active) {
                            reveal.snapTo(0f)
                            reveal.animateTo(1f, tween(StakMotion.Hero, easing = StakMotion.Ease))
                        }
                    }
                    // One shine crosses the wordmark after it has settled.
                    val shine = remember { Animatable(1.4f) }
                    LaunchedEffect(active) {
                        if (active && !reduced) {
                            delay(StakMotion.Standard.toLong())
                            shine.snapTo(-.35f)
                            shine.animateTo(1.35f, tween(StakMotion.Loop, easing = LinearEasing))
                        } else shine.snapTo(1.35f)
                    }
                    val logo = artworkLogo(title.mediaKey, title.logo ?: CinematicArtwork.metahubLogo(title.imdbId))
                    var failed by remember(logo) { mutableStateOf(false) }
                    val focus = (1f - reveal.value) * 6f
                    val mark = Modifier.fillMaxWidth(.78f).height(72.dp)
                        .graphicsLayer {
                            alpha = if (active) reveal.value else 0f
                            translationY = (1f - reveal.value) * 10.dp.toPx()
                        }
                        .then(if (focus > .4f && Build.VERSION.SDK_INT >= 31) Modifier.blur(focus.dp) else Modifier)
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            val p = shine.value
                            if (p in -.35f..1.35f && active) {
                                drawRect(
                                    Brush.horizontalGradient(
                                        colors = listOf(Color.Transparent, Color.White.copy(alpha = .22f), Color.Transparent),
                                        startX = size.width * p,
                                        endX = size.width * (p + .22f)
                                    ),
                                    blendMode = BlendMode.SrcAtop
                                )
                            }
                        }
                    if (logo != null && !failed) {
                        AsyncImage(
                            model = CinematicArtwork.original(logo),
                            contentDescription = title.name,
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.Center,
                            onError = { failed = true },
                            modifier = mark
                        )
                    } else {
                        Box(mark, contentAlignment = Alignment.Center) {
                            Text(
                                title.name.uppercase(), fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold,
                                fontSize = 26.sp, lineHeight = 29.sp, color = StakText, maxLines = 2,
                                overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    // Two tiers of facts: the spine (year, genre) then the detail line with the stamp.
                    HeroFacts(title)
                }
            }
        }
        // The picture mask fades the artwork; this bridge carries the last 84 dp into exactly the
        // page's own base colour, so the hero and the feed meet on the same tone, not on an edge.
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(84.dp)
                .background(Brush.verticalGradient(0f to Color.Transparent, 1f to StakPage))
        )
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
            HeroTickRail(
                count = count,
                index = index,
                onJump = { target ->
                    scope.launch {
                        pager.animateScrollToPage(
                            pager.currentPage + (target - index),
                            animationSpec = tween(if (reduced) 0 else StakMotion.Slow, easing = StakMotion.Ease)
                        )
                    }
                }
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** The two fact tiers: year/genre, then length/seasons with the rating mark. */
@Composable
private fun HeroFacts(title: MediaItem) {
    val spine = listOfNotNull(
        title.year?.takeIf { it.isNotBlank() },
        title.genres.firstOrNull()?.uppercase()?.takeIf { it.isNotBlank() }
    ).joinToString(" · ")
    val detail = listOfNotNull(
        heroTakeoverRuntime(title.runtime),
        title.seasonCount?.takeIf { it > 0 }?.let { "$it ${if (it == 1) "SEASON" else "SEASONS"}" }
    ).joinToString(" · ")
    val cert = title.certification?.takeIf { it.isNotBlank() }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (spine.isNotBlank()) {
            Text(
                spine, fontFamily = TextFont, fontSize = 8.5.sp, letterSpacing = 1.3.sp,
                color = StakTextSoft, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        if (detail.isNotBlank() || cert != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                if (detail.isNotBlank()) {
                    Text(
                        detail, fontFamily = TextFont, fontSize = 7.sp, letterSpacing = 1.1.sp,
                        color = StakTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                StakRatingBadge(cert, size = 7.5.sp, scrim = true)
            }
        }
    }
}

/**
 * The tick ladder: one tick per featured title, the current one white and taller. Each tick is an
 * 8 dp wide, 28 dp tall target; the counter sits underneath, so nothing else counts pages.
 */
@Composable
private fun HeroTickRail(count: Int, index: Int, onJump: (Int) -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            repeat(count) { i ->
                val active = i == index
                Box(
                    Modifier.width(8.dp).height(26.dp)
                        .clickable(role = Role.Button) { onJump(i) }
                        .semantics { contentDescription = "Featured title ${i + 1} of $count" },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier.width(2.dp).height(if (active) 9.dp else 5.dp).background(
                            if (active) Color.White else Color.White.copy(alpha = .24f)
                        )
                    )
                }
            }
        }
        Text(
            "${(index + 1).toString().padStart(2, '0')} / ${heroTakeoverCount(count)}",
            fontFamily = TextFont, fontSize = 7.sp, letterSpacing = 1.6.sp, color = StakTextMuted
        )
    }
}

@Composable
private fun HeroIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(36.dp).clip(androidx.compose.foundation.shape.CircleShape).clickable(onClick = onClick),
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
