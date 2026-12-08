package app.stak.nativeapp.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import coil.compose.AsyncImage
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.catalog.CinematicArtwork
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * The Home hero as a single large card: the title's textless artwork fills it, the wordmark sits on
 * it, and the facts live in a frosted bar inside the card (a blurred copy of the same artwork, not
 * a flat strip). The card per page slides with the pager; the logo reveal starts only once the page
 * has settled, so it is visible instead of finishing during the swipe.
 */
@Composable
internal fun HeroCardStage(
    items: List<MediaItem>,
    onOpenTitle: (MediaItem) -> Unit,
    reducedMotion: Boolean,
    autoPlay: Boolean = true,
    modifier: Modifier = Modifier,
    onHeroPage: (MediaItem) -> Unit = {},
) {
    if (items.isEmpty()) return
    val count = items.size
    val reduced = reducedMotion || LocalReducedMotion.current
    // A practically endless pager: the content repeats by modulo. The middle start keeps both
    // swipe directions available, so the hero never stops at the fifth title.
    val startPage = remember(count) { Int.MAX_VALUE / 2 - (Int.MAX_VALUE / 2 % count) }
    val pager = rememberPagerState(initialPage = startPage, pageCount = { Int.MAX_VALUE })
    val scope = rememberCoroutineScope()
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val latestAuto = rememberUpdatedState(autoPlay)
    LaunchedEffect(pager.settledPage, items) {
        items[Math.floorMod(pager.settledPage, count)].let(onHeroPage)
    }
    LaunchedEffect(items.map { it.mediaKey }) {
        val aligned = Int.MAX_VALUE / 2 - (Int.MAX_VALUE / 2 % count)
        if (Math.floorMod(pager.currentPage, count) != 0) pager.scrollToPage(aligned)
    }

    val config = LocalConfiguration.current
    val screenW = config.screenWidthDp.dp
    val screenH = config.screenHeightDp.dp
    val topInset = safeTopInset(8.dp)
    val maxCardW = (screenW * .84f).coerceIn(220.dp, 420.dp)
    val maxCardH = (screenH * .52f).coerceIn(340.dp, 540.dp)
    var cardH = maxCardH
    var cardW = cardH / 1.5f
    if (cardW > maxCardW) {
        cardW = maxCardW
        cardH = cardW * 1.5f
    }
    val gap = 14.dp
    val pageW = cardW + gap
    val sidePad = ((screenW - pageW) / 2f).coerceAtLeast(0.dp)
    val headerH = 18.dp
    val dotsH = 30.dp
    val pagerH = cardH + 20.dp
    val heroHeight = topInset + 8.dp + headerH + 8.dp + pagerH + 6.dp + dotsH + 6.dp

    val index = Math.floorMod(pager.currentPage, count)
    val current = items[index]
    val ambientSource = rememberArtworkTint(current.poster)
    val ambient by animateColorAsState(
        ambientSource.value,
        tween(if (reduced) 0 else StakMotion.Quick, easing = StakMotion.Ease),
        label = "hero-ambient",
    )
    val glow = heroFieldTint(ambient)
    LaunchedEffect(glow) { BackdropTint.tint = glow }

    val breath: State<Float>? = if (autoPlay && !reduced) {
        val transition = rememberInfiniteTransition(label = "hero-breath")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                tween(StakMotion.Breath, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                androidx.compose.animation.core.RepeatMode.Reverse,
            ),
            label = "hero-breath-value",
        )
    } else null

    LaunchedEffect(count, reduced) {
        if (reduced || count <= 1) return@LaunchedEffect
        while (true) {
            delay(StakMotion.Autoplay.toLong())
            if (latestAuto.value && !pager.isScrollInProgress) {
                pager.animateScrollToPage(
                    pager.settledPage + 1,
                    animationSpec = tween(StakMotion.Hero, easing = StakMotion.Ease),
                )
            }
        }
    }

    Box(
        modifier.fillMaxWidth().height(heroHeight).testTag("home-hero")
            .drawBehind {
                val pulse = breath?.value ?: 0f
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(glow.copy(alpha = .24f + .05f * pulse), glow.copy(alpha = .09f), Color.Transparent),
                        center = Offset(size.width * .50f, size.height * .42f),
                        radius = size.height * 1.05f,
                    )
                )
            }
    ) {
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.verticalGradient(
                            0f to Color.White,
                            .55f to Color.White,
                            .90f to Color.White.copy(alpha = .30f),
                            1f to Color.Transparent,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                }
        ) {
            Crossfade(current, animationSpec = tween(StakMotion.Ambient), label = "hero-bed") { item ->
                StakArtwork(
                    model = item.cinematicArtwork ?: item.poster,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().blur(26.dp).graphicsLayer { alpha = .30f },
                    contentScale = ContentScale.Crop,
                )
            }
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = .52f),
                        .42f to Color.Black.copy(alpha = .26f),
                        1f to Color.Black.copy(alpha = .72f),
                    )
                )
            )
        }
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(topInset + 8.dp))
            Row(
                Modifier.fillMaxWidth().height(headerH).padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("FEATURED", fontFamily = TextFont, fontSize = 7.sp, letterSpacing = 1.6.sp, color = StakTextMuted)
                Spacer(Modifier.weight(1f))
                Text(
                    "${index + 1} / $count",
                    fontFamily = TextFont, fontSize = 7.sp, letterSpacing = 1.6.sp, color = StakTextMuted,
                )
            }
            Spacer(Modifier.height(10.dp))
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxWidth().height(pagerH),
                contentPadding = PaddingValues(horizontal = sidePad),
                pageSize = PageSize.Fixed(pageW),
                beyondViewportPageCount = 1,
                key = { page -> "$page:${items[Math.floorMod(page, count)].mediaKey}" },
            ) { page ->
                val title = items[Math.floorMod(page, count)]
                val offset = (pager.currentPage - page) + pager.currentPageOffsetFraction
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        val scale = 1f - abs(offset) * .06f
                        scaleX = scale
                        scaleY = scale
                        alpha = (1f - abs(offset) * .55f).coerceIn(0f, 1f)
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    HeroCard(
                        title = title,
                        cardW = cardW,
                        cardH = cardH,
                        active = pager.settledPage == page,
                        reduced = reduced,
                        tint = glow,
                        onOpen = { onOpenTitle(title) },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(dotsH), contentAlignment = Alignment.Center) {
                if (count > 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        repeat(count) { position ->
                            val width = animateDpAsState(
                                if (position == index) 18.dp else 4.dp,
                                if (reduced) snap() else tween(StakMotion.Standard, easing = StakMotion.Ease),
                                label = "hero-tick",
                            )
                            Box(
                                Modifier.height(28.dp).widthIn(min = 12.dp)
                                    .semantics {
                                        contentDescription = "Show featured title ${position + 1}"
                                    }
                                    .clickable {
                                        scope.launch {
                                            val delta = Math.floorMod(position - index, count)
                                            pager.animateScrollToPage(
                                                pager.currentPage + delta,
                                                animationSpec = tween(if (reduced) 0 else StakMotion.Slow, easing = StakMotion.Ease),
                                            )
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    Modifier.width(width.value).height(3.dp).clip(CircleShape)
                                        .background(if (position == index) Color.White else Color.White.copy(alpha = .28f))
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun HeroCard(
    title: MediaItem,
    cardW: Dp,
    cardH: Dp,
    active: Boolean,
    reduced: Boolean,
    tint: Color,
    onOpen: () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    val reveal = remember(title.mediaKey) { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(active, reduced) {
        if (reduced) reveal.snapTo(1f)
        else if (active) {
            reveal.snapTo(0f)
            reveal.animateTo(1f, tween(StakMotion.Loop, easing = StakMotion.Ease))
        }
    }
    val logoBottom = 48.dp
    Box(
        Modifier.width(cardW).height(cardH)
            .shadow(22.dp, shape)
            .clip(shape)
            .background(StakSurface)
            .border(1.dp, Color.White.copy(alpha = .14f), shape)
            .clickable(onClick = onOpen)
            .semantics { stateDescription = title.name },
    ) {
        HeroArtworkMotion(
            model = title.cinematicArtwork ?: title.poster,
            fallback = title.poster,
            active = active,
            reduced = reduced,
            tint = tint,
            modifier = Modifier.matchParentSize(),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    .42f to Color.Transparent,
                    .62f to Color.Black.copy(alpha = .20f),
                    .78f to Color.Black.copy(alpha = .58f),
                    .91f to Color.Black.copy(alpha = .86f),
                    1f to Color.Black.copy(alpha = .95f),
                )
            )
        )
        if (title.heroTextless) {
            val logoUrl = title.logo ?: CinematicArtwork.metahubLogo(title.imdbId)
            if (logoUrl != null) {
                HeroCardLogo(
                    url = logoUrl,
                    name = title.name,
                    reveal = reveal,
                    shine = active,
                    reduced = reduced,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = logoBottom).fillMaxWidth(.62f),
                )
            } else {
                HeroCardTitle(
                    title.name,
                    Modifier.align(Alignment.BottomCenter).padding(bottom = logoBottom).padding(horizontal = 20.dp)
                        .graphicsLayer {
                            alpha = reveal.value
                            translationY = (1f - reveal.value) * 16.dp.toPx()
                        },
                )
            }
        } else {
            HeroCardTitle(
                title.name,
                Modifier.align(Alignment.BottomCenter).padding(bottom = logoBottom).padding(horizontal = 20.dp)
                    .graphicsLayer {
                        alpha = reveal.value
                        translationY = (1f - reveal.value) * 16.dp.toPx()
                    },
            )
        }
        HeroCardFacts(
            title = title,
            reveal = reveal,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
        )
    }
}

@Composable
private fun HeroCardLogo(
    url: String,
    name: String,
    reveal: Animatable<Float, *>,
    shine: Boolean,
    reduced: Boolean,
    modifier: Modifier = Modifier,
) {
    val blur = (1f - reveal.value) * 14f
    HeroLogoShine(
        active = shine,
        reduced = reduced,
        modifier = modifier
            .then(if (blur > .3f) Modifier.blur(blur.dp) else Modifier)
            .graphicsLayer {
                alpha = reveal.value
                translationY = (1f - reveal.value) * 18.dp.toPx()
                val scale = 1f + (1f - reveal.value) * .05f
                scaleX = scale
                scaleY = scale
            },
    ) {
        AsyncImage(
            model = CinematicArtwork.original(url),
            contentDescription = name,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun HeroCardTitle(name: String, modifier: Modifier = Modifier) {
    Text(
        name.uppercase(),
        modifier,
        fontFamily = DisplayFont,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 26.sp,
        lineHeight = 30.sp,
        letterSpacing = .4.sp,
        color = StakText,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * Facts inside the card. The bar does not use a flat strip: it clips a second, blurred copy of the
 * same artwork, aligned to the card, so the glass really frosts what is behind it.
 */
@Composable
private fun HeroCardFacts(
    title: MediaItem,
    reveal: Animatable<Float, *>,
    modifier: Modifier = Modifier,
) {
    val facts = listOfNotNull(
        title.year?.takeIf { it.isNotBlank() },
        title.genres.firstOrNull()?.uppercase()?.takeIf { it.isNotBlank() },
        runtimeLabel(title.runtime),
        title.certification?.takeIf { it.isNotBlank() }?.uppercase(),
    ).joinToString(" · ")
    Row(
        modifier
            .graphicsLayer {
                val p = ((reveal.value - .30f) / .70f).coerceIn(0f, 1f)
                alpha = p
                translationY = (1f - p) * 12.dp.toPx()
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            facts,
            Modifier.weight(1f),
            fontFamily = TextFont, fontSize = 9.5.sp, letterSpacing = 1.3.sp,
            color = Color.White.copy(alpha = .95f), maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            "OPEN ›",
            fontFamily = TextFont, fontSize = 9.5.sp, letterSpacing = 1.3.sp,
            color = Color.White,
        )
    }
}

/** "112 min" → "1H 52M"; a bare minute count stays readable. */
private fun runtimeLabel(raw: String?): String? {
    val value = raw?.trim()?.takeIf { it.isNotBlank() } ?: return null
    val minutes = Regex("(\\d+)").find(value)?.groupValues?.get(1)?.toIntOrNull()
        ?: return value.uppercase()
    if (minutes <= 0 || minutes > 600) return value.uppercase()
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours > 0 && rest > 0 -> "${hours}H ${rest}M"
        hours > 0 -> "${hours}H"
        else -> "${rest}M"
    }
}
