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
import androidx.compose.foundation.interaction.MutableInteractionSource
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
    onHeroPage: (Int) -> Unit = {},
    onSearch: () -> Unit = {},
    onAccount: () -> Unit = {},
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
        onHeroPage(Math.floorMod(pager.settledPage, count))
    }
    val itemKeys = remember(items) { items.map { it.mediaKey } }
    LaunchedEffect(itemKeys) {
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
    val mastheadH = 30.dp
    val factsH = 44.dp
    val progressH = 24.dp
    val pagerH = cardH + 20.dp
    val heroHeight = topInset + 10.dp + mastheadH + 8.dp + pagerH + 10.dp + factsH + 6.dp + progressH

    val index = Math.floorMod(pager.currentPage, count)
    val current = items[index]
    val ambientSource = rememberArtworkTint(current.poster)
    val ambient by animateColorAsState(
        ambientSource.value,
        tween(if (reduced) 0 else StakMotion.Quick, easing = StakMotion.Ease),
        label = "hero-ambient",
    )
    val glow = heroFieldTint(ambient)
    val shelf = heroShelfTint(glow)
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

    Box(modifier.fillMaxWidth().height(heroHeight).testTag("home-hero")) {
        // One atmosphere layer: the tint glow, the artwork bed and its scrim are masked together.
        // Nothing may sit outside this mask, or the hero would end in a visible line.
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.verticalGradient(
                            0f to Color.White,
                            .55f to Color.White,
                            .88f to Color.White.copy(alpha = .30f),
                            1f to Color.Transparent,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                }
        ) {
            // No second picture behind the poster: its own lifted colour is the field it melts into.
            Box(
                Modifier.fillMaxSize().drawBehind {
                    val pulse = breath?.value ?: 0f
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(
                                shelf.copy(alpha = .30f + .06f * pulse),
                                shelf.copy(alpha = .12f),
                                Color.Transparent,
                            ),
                            center = Offset(size.width * .50f, size.height * .36f),
                            radius = size.height * 1.15f,
                        )
                    )
                    drawRect(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            .55f to shelf.copy(alpha = .06f),
                            1f to shelf.copy(alpha = .16f),
                        )
                    )
                    // Keep the masthead legible over the field.
                    drawRect(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = .30f),
                            .24f to Color.Transparent,
                        )
                    )
                }
            )
        }
        // The palette shelf: the artwork's own colour pools under the card and fades out before the
        // next section, so the caption and the gap are never a flat black band.
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .height(factsH + progressH + 40.dp)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        .32f to shelf.copy(alpha = .22f),
                        1f to Color.Transparent,
                    )
                )
        )
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(topInset + 10.dp))
            Row(
                Modifier.fillMaxWidth().height(mastheadH).padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "STAK", fontFamily = DisplayFont, fontSize = 17.sp, letterSpacing = 3.sp,
                    color = StakText,
                )
                Spacer(Modifier.weight(1f))
                HeroIconButton(Lucide.Search, "Search", onSearch)
                Spacer(Modifier.width(4.dp))
                HeroIconButton(Lucide.Settings, "Settings", onAccount)
            }
            Spacer(Modifier.height(8.dp))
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
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Crossfade(current, animationSpec = tween(if (reduced) 0 else StakMotion.Quick), label = "hero-facts") { item ->
                    HeroCaptionLabel(item, cardW)
                }
            }
            Spacer(Modifier.height(6.dp))
            Column(Modifier.fillMaxWidth().height(progressH), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "${(index + 1).toString().padStart(2, '0')} / ${titleCount(count)}",
                    fontFamily = TextFont, fontSize = 7.sp, letterSpacing = 2.sp, color = StakTextMuted,
                )
                Spacer(Modifier.height(5.dp))
                Box(Modifier.width(220.dp).height(1.dp).background(Color.White.copy(alpha = .14f))) {
                    val frac = ((index + 1).toFloat() / count).coerceIn(0f, 1f)
                    Box(
                        Modifier
                            .offset(x = 212.dp * frac, y = (-1).dp)
                            .width(8.dp).height(3.dp)
                            .background(Color.White)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(36.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, tint = StakText, modifier = Modifier.size(18.dp))
    }
}

private fun titleCount(count: Int): String =
    String.format(java.util.Locale.ENGLISH, "%,d", count).replace(',', ' ')

/** The bed can be dark; lift the shelf colour to a visible luminance while keeping the hue. */
private fun heroShelfTint(tint: Color): Color {
    val luminance = .2126f * tint.red + .7152f * tint.green + .0722f * tint.blue
    if (luminance >= .16f) return tint
    if (luminance <= .002f) return StakSurface3
    val k = (.16f / luminance).coerceAtMost(5f)
    return Color(
        (tint.red * k).coerceAtMost(1f),
        (tint.green * k).coerceAtMost(1f),
        (tint.blue * k).coerceAtMost(1f),
    )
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
    val reveal = remember(title.mediaKey) { Animatable(if (reduced) 1f else 0f) }
    val interaction = remember { MutableInteractionSource() }
    LaunchedEffect(active, reduced) {
        if (reduced) reveal.snapTo(1f)
        else if (active) {
            reveal.snapTo(0f)
            reveal.animateTo(1f, tween(StakMotion.Loop, easing = StakMotion.Ease))
        }
    }
    val logoBottom = cardH * .22f
    Box(
        Modifier.width(cardW).height(cardH)
            .clickable(interactionSource = interaction, indication = null, onClick = onOpen)
            .semantics { stateDescription = title.name },
    ) {
        // No frame, no shadow, no panel: the artwork feathers out on its edges into the blurred copy
        // of the same image behind it. Two linear DstIn masks (vertical × horizontal) keep the
        // poster's rectangle; a radial mask made it look circular.
        Box(
            Modifier.matchParentSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            .07f to Color.White,
                            .80f to Color.White,
                            1f to Color.Transparent,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                }
        ) {
            Box(
                Modifier.matchParentSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            Brush.horizontalGradient(
                                0f to Color.Transparent,
                                .06f to Color.White,
                                .94f to Color.White,
                                1f to Color.Transparent,
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    }
            ) {
                // The whole poster stays visible: a blurred copy fills the card when the aspect
                // differs, the real artwork is drawn with Fit on top.
                StakArtwork(
                    model = title.cinematicArtwork ?: title.poster,
                    contentDescription = null,
                    modifier = Modifier.matchParentSize().blur(24.dp).graphicsLayer { alpha = .55f },
                    contentScale = ContentScale.Crop,
                    fallbackModel = title.poster,
                )
                HeroArtworkMotion(
                    model = title.cinematicArtwork ?: title.poster,
                    fallback = title.poster,
                    active = active,
                    reduced = reduced,
                    tint = tint,
                    modifier = Modifier.matchParentSize(),
                    contentScale = ContentScale.Fit,
                )
            }
        }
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
 * The caption under the print: a short warm rule (the artwork's own tone, not the accent red),
 * then one line with the year, genre and length, and the parental rating as an outlined stamp.
 * The artwork stays completely uncovered; a long genre may wrap to a second line.
 */
@Composable
private fun HeroCaptionLabel(title: MediaItem, cardW: Dp) {
    val year = title.year?.take(4)?.takeIf { it.isNotBlank() }
    val genre = title.genres.firstOrNull()?.uppercase()?.takeIf { it.isNotBlank() }
    val runtime = runtimeLabel(title.runtime)
    val rating = title.certification?.takeIf { it.isNotBlank() }?.uppercase()
    val line = listOfNotNull(year, genre, runtime).joinToString(" · ")
    Column(Modifier.width(cardW)) {
        Box(Modifier.width(26.dp).height(1.dp).background(StakGold.copy(alpha = .55f)))
        Spacer(Modifier.height(9.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                line,
                Modifier.weight(1f),
                fontFamily = TextFont, fontSize = 8.5.sp, lineHeight = 13.sp, letterSpacing = 1.3.sp,
                color = StakText, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            if (rating != null) RatingStamp(rating)
        }
    }
}

@Composable
private fun RatingStamp(label: String) {
    Text(
        label,
        fontFamily = TextFont, fontSize = 8.sp, letterSpacing = .8.sp, color = StakTextMuted,
        modifier = Modifier
            .border(1.dp, Color.White.copy(alpha = .38f), RoundedCornerShape(3.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp),
    )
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
