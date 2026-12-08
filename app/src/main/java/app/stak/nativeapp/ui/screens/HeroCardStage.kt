package app.stak.nativeapp.ui.screens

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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
    val pager = rememberPagerState(initialPage = 0, pageCount = { count })
    val scope = rememberCoroutineScope()
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val latestAuto = rememberUpdatedState(autoPlay)
    LaunchedEffect(pager.settledPage, items) {
        items.getOrNull(pager.settledPage.coerceIn(0, count - 1))?.let(onHeroPage)
    }
    LaunchedEffect(items.map { it.mediaKey }) { if (pager.currentPage != 0) pager.scrollToPage(0) }

    val config = LocalConfiguration.current
    val screenW = config.screenWidthDp.dp
    val screenH = config.screenHeightDp.dp
    val topInset = safeTopInset(8.dp)
    val maxCardW = (screenW * .86f).coerceAtMost(420.dp).coerceIn(240.dp, 420.dp)
    val maxCardH = (screenH * .52f).coerceIn(360.dp, 560.dp)
    var cardW = maxCardH / 1.5f
    var cardH = maxCardH
    if (cardW > maxCardW) {
        cardW = maxCardW
        cardH = cardW * 1.5f
    }
    val headerH = 18.dp
    val dotsH = 38.dp
    val pagerH = cardH + 24.dp
    val heroHeight = topInset + 8.dp + headerH + 10.dp + pagerH + 8.dp + dotsH + 8.dp

    val index = pager.currentPage.coerceIn(0, count - 1)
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
                    (pager.settledPage + 1) % count,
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
                beyondViewportPageCount = 1,
                key = { items[it].mediaKey },
            ) { page ->
                val title = items[page]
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
                                            pager.animateScrollToPage(
                                                position,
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
    val barH = 46.dp
    val barMargin = 10.dp
    val logoBottom = barH + barMargin + 14.dp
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
                    .50f to Color.Transparent,
                    .74f to Color.Black.copy(alpha = .26f),
                    .88f to Color.Black.copy(alpha = .38f),
                    1f to Color.Black.copy(alpha = .52f),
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
        HeroFactsBar(
            title = title,
            cardW = cardW,
            cardH = cardH,
            reveal = reveal,
            modifier = Modifier.align(Alignment.BottomCenter),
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
private fun HeroFactsBar(
    title: MediaItem,
    cardW: Dp,
    cardH: Dp,
    reveal: Animatable<Float, *>,
    modifier: Modifier = Modifier,
) {
    val barH = 46.dp
    val margin = 10.dp
    val shape = RoundedCornerShape(12.dp)
    val facts = listOfNotNull(
        title.year?.takeIf { it.isNotBlank() },
        title.genres.firstOrNull()?.uppercase()?.takeIf { it.isNotBlank() },
        title.certification?.takeIf { it.isNotBlank() }?.uppercase(),
    ).joinToString(" · ")
    Box(
        modifier
            .padding(start = margin, end = margin, bottom = margin)
            .fillMaxWidth()
            .height(barH)
            .graphicsLayer {
                val p = ((reveal.value - .30f) / .70f).coerceIn(0f, 1f)
                alpha = p
                translationY = (1f - p) * 12.dp.toPx()
            }
            .clip(shape)
            .border(1.dp, Color.White.copy(alpha = .18f), shape)
    ) {
        Box(Modifier.matchParentSize().clipToBounds()) {
            StakArtwork(
                model = title.cinematicArtwork ?: title.poster,
                contentDescription = null,
                modifier = Modifier
                    .requiredSize(cardW, cardH)
                    .offset(x = -margin, y = -(cardH - barH - margin))
                    .blur(16.dp),
                contentScale = ContentScale.Crop,
            )
        }
        Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = .32f)))
        Row(
            Modifier.matchParentSize().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                facts,
                Modifier.weight(1f),
                fontFamily = TextFont, fontSize = 8.sp, letterSpacing = 1.2.sp,
                color = StakTextSoft, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "OPEN ›",
                fontFamily = TextFont, fontSize = 8.sp, letterSpacing = 1.2.sp,
                color = Color.White,
            )
        }
    }
}
