package app.stak.nativeapp.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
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
 * The cover-flow hero: the active title as a 2:3 card in 3D, its neighbours turning away at the
 * edges, a mirrored strip under it, the wordmark above and one facts line below. Swiping rotates
 * the deck; every transform is read in `graphicsLayer`, so a running hero never recomposes.
 *
 * Only the settled card animates (light, mirror); the neighbours stay still, which is what keeps
 * this the calm version of the two heroes.
 */
@Composable
internal fun HeroCoverFlowStage(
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
    LaunchedEffect(pager.settledPage, items) {
        onHeroPage(Math.floorMod(pager.settledPage, count))
    }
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
                pager.animateScrollToPage(
                    pager.settledPage + 1,
                    animationSpec = tween(StakMotion.Hero, easing = StakMotion.Ease)
                )
            }
        }
    }

    val index = Math.floorMod(pager.settledPage, count)
    val current = items[index]
    val ambientSource = rememberArtworkTint(current.cinematicArtwork ?: current.poster)
    val ambient by animateColorAsState(
        ambientSource.value,
        tween(if (reduced) 0 else StakMotion.Quick, easing = StakMotion.Ease),
        label = "coverflow-ambient"
    )
    val glow = heroFieldTint(ambient)
    LaunchedEffect(glow) { BackdropTint.tint = glow }

    val config = LocalConfiguration.current
    val screenW = config.screenWidthDp.dp
    val topInset = safeTopInset(8.dp)
    val cardW = 132.dp
    val cardH = 198.dp
    val mastheadH = 30.dp
    val logoH = 42.dp
    val mirrorH = 34.dp
    val factsH = 20.dp
    val railH = 26.dp
    val heroHeight = topInset + 10.dp + mastheadH + 6.dp + logoH + 4.dp + cardH + 2.dp + mirrorH +
        6.dp + factsH + 6.dp + railH + 4.dp

    Box(modifier.fillMaxWidth().height(heroHeight).testTag("home-hero")) {
        // The title's colour as a pool behind the deck, never a second picture.
        Box(
            Modifier.fillMaxSize().drawBehind {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(glow.copy(alpha = .22f), glow.copy(alpha = .07f), Color.Transparent),
                        center = Offset(size.width / 2f, size.height * .55f),
                        radius = size.height * .95f
                    )
                )
            }
        )
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(topInset + 10.dp))
            Row(
                Modifier.fillMaxWidth().height(mastheadH).padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("STAK", fontFamily = DisplayFont, fontSize = 17.sp, letterSpacing = 3.sp, color = StakText)
                Spacer(Modifier.weight(1f))
                HeroIcon(Lucide.Search, "Search", onSearch)
                Spacer(Modifier.width(4.dp))
                HeroIcon(Lucide.Settings, "Settings", onAccount)
            }
            Spacer(Modifier.height(6.dp))
            // The wordmark belongs to the settled card: it swaps with a short rise.
            Box(Modifier.fillMaxWidth().height(logoH), contentAlignment = Alignment.Center) {
                val logo = artworkLogo(current.mediaKey, current.logo ?: CinematicArtwork.metahubLogo(current.imdbId))
                val fallbackTitle = current.name.uppercase()
                AnimatedContent(
                    targetState = logo,
                    transitionSpec = {
                        (fadeIn(tween(if (reduced) 0 else StakMotion.Standard, easing = StakMotion.Ease)) +
                            androidx.compose.animation.slideInVertically(
                                tween(if (reduced) 0 else StakMotion.Standard, easing = StakMotion.Ease)
                            ) { it / 4 }) togetherWith
                            fadeOut(tween(if (reduced) 0 else StakMotion.Quick))
                    },
                    label = "coverflow-logo"
                ) { url ->
                    if (url != null) {
                        StakArtwork(
                            url, current.name,
                            Modifier.widthIn(max = 240.dp).fillMaxWidth().height(logoH),
                            contentScale = ContentScale.Fit
                        )
                    } else {
                        Text(
                            fallbackTitle, fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold,
                            fontSize = 19.sp, lineHeight = 22.sp, color = StakText, maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            val step = cardW * .72f
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxWidth().height(cardH),
                pageSize = PageSize.Fixed(step),
                contentPadding = PaddingValues(horizontal = (screenW - step) / 2),
                beyondViewportPageCount = 2,
                key = { page -> "$page:${items[Math.floorMod(page, count)].mediaKey}" }
            ) { page ->
                val title = items[Math.floorMod(page, count)]
                val offset = (pager.currentPage - page) + pager.currentPageOffsetFraction
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    val shape = RoundedCornerShape(4.dp)
                    Box(
                        Modifier.requiredSize(cardW, cardH)
                            .zIndex(if (page == pager.currentPage) 1f else 0f)
                            .graphicsLayer {
                                // The deck turns around the card's own centre, so a neighbour
                                // recedes in depth instead of sliding off a flat plane.
                                rotationY = -offset * 34f
                                cameraDistance = 18f * density
                                transformOrigin = TransformOrigin(.5f, .5f)
                                val away = min(1f, abs(offset))
                                scaleX = 1f - away * .14f
                                scaleY = 1f - away * .14f
                                alpha = 1f - away * .5f
                            }
                            .clip(shape)
                            .background(StakSurface)
                            .border(1.dp, Color.White.copy(alpha = .16f), shape)
                            .clickable(role = Role.Button) { onOpenTitle(title) }
                            .testTag("hero-card-${title.mediaKey}")
                    ) {
                        StakArtwork(
                            title.cinematicArtwork ?: title.poster, title.name,
                            Modifier.fillMaxSize()
                        )
                        Box(
                            Modifier.matchParentSize().background(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    .62f to Color.Transparent,
                                    1f to Color.Black.copy(alpha = .55f)
                                )
                            )
                        )
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
            // One soft mirror under the settled card: the poster's bottom band, flipped, fading out.
            Box(Modifier.fillMaxWidth().height(mirrorH), contentAlignment = Alignment.TopCenter) {
                Box(
                    Modifier.width(cardW).height(mirrorH).clipToBounds()
                        .graphicsLayer { alpha = .18f }
                ) {
                    StakArtwork(
                        current.cinematicArtwork ?: current.poster, null,
                        Modifier.fillMaxSize().graphicsLayer { scaleY = -1f },
                        alignment = Alignment.BottomCenter,
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        Modifier.matchParentSize().background(
                            Brush.verticalGradient(0f to Color.Transparent, 1f to StakSurface)
                        )
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.fillMaxWidth().height(factsH).padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                val facts = listOfNotNull(
                    current.year?.takeIf { it.isNotBlank() },
                    current.genres.firstOrNull()?.uppercase()?.takeIf { it.isNotBlank() },
                    heroRuntimeLabel(current.runtime)
                ).joinToString(" · ")
                if (facts.isNotBlank()) {
                    Text(
                        facts, fontFamily = TextFont, fontSize = 8.5.sp, letterSpacing = 1.2.sp,
                        color = StakTextSoft, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(8.dp))
                }
                StakRatingBadge(current.certification, size = 8.5.sp, scrim = true)
            }
            Spacer(Modifier.height(6.dp))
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
        }
    }
}

/**
 * The animated lap marks: the active pill is read straight from the pager's offset fraction, so a
 * drag shrinks it and slides it toward the page that is coming in. A single sweep crosses the pill
 * when a page settles. Everything is drawn, never measured, so dragging does not recompose.
 */
@Composable
private fun HeroPagerRail(
    pager: androidx.compose.foundation.pager.PagerState,
    count: Int,
    index: Int,
    reduced: Boolean,
    onStep: (Int) -> Unit
) {
    val sweep = remember { Animatable(1f) }
    LaunchedEffect(pager.settledPage) {
        if (reduced) {
            sweep.snapTo(1f)
        } else {
            sweep.snapTo(0f)
            sweep.animateTo(1f, tween(StakMotion.Slow, easing = StakMotion.Ease))
        }
        Unit
    }
    Row(
        Modifier.fillMaxWidth().height(26.dp).padding(horizontal = 20.dp),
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
                drawRoundRect(
                    Color.White.copy(alpha = .30f),
                    Offset(cx - gap - dot / 2f, y), Size(dot, h), r
                )
                drawRoundRect(
                    Color.White.copy(alpha = .30f),
                    Offset(cx + gap - dot / 2f, y), Size(dot, h), r
                )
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
            "${(index + 1).toString().padStart(2, '0')} / ${heroTitleCount(count)}",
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

private fun heroRuntimeLabel(raw: String?): String? {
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

private fun heroTitleCount(count: Int): String =
    String.format(java.util.Locale.ENGLISH, "%,d", count).replace(',', ' ');
