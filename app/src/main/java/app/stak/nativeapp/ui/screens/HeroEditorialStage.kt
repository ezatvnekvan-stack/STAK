package app.stak.nativeapp.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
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

/**
 * The editorial hero: the wordmark, facts and synopsis live in the left column, the poster card
 * sits on the right, and the title's landscape backdrop moves behind both. It suits the whole
 * library: the pager is endless, branding arrives per window, and the living backdrop only runs for
 * the settled title.
 */
@Composable
internal fun HeroEditorialStage(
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

    val config = LocalConfiguration.current
    val screenW = config.screenWidthDp.dp
    val screenH = config.screenHeightDp.dp
    val topInset = safeTopInset(8.dp)
    val posterW = (screenW * .50f).coerceIn(150.dp, 220.dp)
    val posterH = posterW * 1.5f
    val mastheadH = 30.dp
    val railH = 24.dp
    val pagerH = posterH + 16.dp
    val heroHeight = topInset + 10.dp + mastheadH + 6.dp + pagerH + 6.dp + railH + 4.dp

    val index = Math.floorMod(pager.currentPage, count)
    val current = items[index]
    val ambientSource = rememberArtworkTint(current.background ?: current.poster)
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

    Box(modifier.fillMaxWidth().height(heroHeight).testTag("home-hero").clipToBounds()) {
        // Colour, not a second picture: the title's lifted tint sits over the app's dot grid, so the
        // dots stay visible, and a soft dark pool keeps the left column readable without an edge.
        Box(
            Modifier.fillMaxSize().drawBehind {
                val pulse = breath?.value ?: 0f
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(
                            shelf.copy(alpha = .16f + .05f * pulse),
                            shelf.copy(alpha = .06f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * .74f, size.height * .44f),
                        radius = size.height * .95f,
                    )
                )
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(Color.Black.copy(alpha = .42f), Color.Transparent),
                        center = Offset(size.width * .16f, size.height * .40f),
                        radius = size.height * .80f,
                    )
                )
            }
        )
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(topInset + 10.dp))
            Row(
                Modifier.fillMaxWidth().height(mastheadH).padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("STAK", fontFamily = DisplayFont, fontSize = 17.sp, letterSpacing = 3.sp, color = StakText)
                Spacer(Modifier.weight(1f))
                HeroIcon(Lucide.Search, "Search", onSearch)
                Spacer(Modifier.width(4.dp))
                HeroIcon(Lucide.Settings, "Settings", onAccount)
            }
            Spacer(Modifier.height(8.dp))
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxWidth().height(pagerH),
                beyondViewportPageCount = 1,
                key = { page -> "$page:${items[Math.floorMod(page, count)].mediaKey}" },
            ) { page ->
                val title = items[Math.floorMod(page, count)]
                val active = pager.settledPage == page
                Row(
                    Modifier.fillMaxSize().clickable { onOpenTitle(title) }
                        .padding(start = 20.dp, end = 20.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        // The facts live on one quiet plate: the poster's own colour is its top
                        // edge, then the year, genre and runtime with the rating stamp. Same spec
                        // language as the DETAILS block, not a second paragraph of grey type.
                        val year = title.year?.takeIf { it.isNotBlank() }
                        val genre = title.genres.firstOrNull()?.uppercase()?.takeIf { it.isNotBlank() }
                        val runtime = runtimeLabel(title.runtime)
                        val cert = title.certification?.takeIf { it.isNotBlank() }
                        Column(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(StakSurface.copy(alpha = .55f))
                                .border(1.dp, Color.White.copy(alpha = .07f), RoundedCornerShape(10.dp))
                        ) {
                            Box(
                                Modifier.fillMaxWidth().height(3.dp).background(
                                    Brush.horizontalGradient(
                                        listOf(shelf, shelf.copy(alpha = .34f), Color.Transparent)
                                    )
                                )
                            )
                            Column(
                                Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                if (year != null) Text(year, fontFamily = TextFont, fontSize = 9.sp, letterSpacing = 1.4.sp, color = StakText, maxLines = 1)
                                if (year != null && genre != null) Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .09f)))
                                if (genre != null) Text(genre, fontFamily = TextFont, fontSize = 8.5.sp, letterSpacing = 1.2.sp, color = StakTextSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (runtime != null || cert != null) Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .09f)))
                                if (runtime != null || cert != null) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        runtime?.let { Text(it, fontFamily = TextFont, fontSize = 8.5.sp, letterSpacing = 1.2.sp, color = StakTextMuted) }
                                        StakRatingBadge(cert, size = 8.5.sp, scrim = true)
                                    }
                                }
                                title.overview?.takeIf { it.isNotBlank() }?.let { overview ->
                                    Text(
                                        overview,
                                        Modifier.padding(top = 2.dp),
                                        fontFamily = TextFont, fontSize = 8.5.sp, lineHeight = 13.sp,
                                        color = StakTextMuted, maxLines = 4, overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    EditorialPoster(title, posterW, active, reduced, shelf)
                }
            }
            Spacer(Modifier.height(2.dp))
            Row(
                Modifier.fillMaxWidth().height(railH).padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.weight(1f))
                if (count > 1) {
                    PagerStep("\u2039", "Previous featured title") {
                        scope.launch {
                            pager.animateScrollToPage(
                                pager.currentPage - 1,
                                animationSpec = tween(if (reduced) 0 else StakMotion.Slow, easing = StakMotion.Ease)
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    // Window marks: the previous page, the current one as a longer pill, the next.
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(Modifier.width(4.dp).height(2.dp).background(Color.White.copy(alpha = .30f)))
                        Box(Modifier.width(12.dp).height(2.dp).background(Color.White))
                        Box(Modifier.width(4.dp).height(2.dp).background(Color.White.copy(alpha = .30f)))
                    }
                    Spacer(Modifier.width(12.dp))
                    PagerStep("\u203a", "Next featured title") {
                        scope.launch {
                            pager.animateScrollToPage(
                                pager.currentPage + 1,
                                animationSpec = tween(if (reduced) 0 else StakMotion.Slow, easing = StakMotion.Ease)
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                }
                Text(
                    "${(index + 1).toString().padStart(2, '0')} / ${titleCount(count)}",
                    fontFamily = TextFont, fontSize = 7.sp, letterSpacing = 1.6.sp, color = StakTextMuted,
                )
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun EditorialLogo(url: String, name: String, active: Boolean, reduced: Boolean, modifier: Modifier) {
    val reveal = remember(url) { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(active, reduced) {
        if (reduced) reveal.snapTo(1f)
        else if (active) {
            reveal.snapTo(0f)
            reveal.animateTo(1f, tween(StakMotion.Loop, easing = StakMotion.Ease))
        }
    }
    val blur = (1f - reveal.value) * 12f
    HeroLogoShine(
        active = active,
        reduced = reduced,
        modifier = modifier
            .then(if (blur > .3f) Modifier.blur(blur.dp) else Modifier)
            .graphicsLayer {
                alpha = reveal.value
                translationY = (1f - reveal.value) * 14.dp.toPx()
                val scale = 1f + (1f - reveal.value) * .04f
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
private fun EditorialTitle(name: String) {
    Text(
        name.uppercase(),
        fontFamily = DisplayFont,
        fontSize = 24.sp,
        lineHeight = 28.sp,
        color = StakText,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun EditorialPoster(title: MediaItem, width: Dp, active: Boolean, reduced: Boolean, tint: Color) {
    val shape = RoundedCornerShape(3.dp)
    Box(
        Modifier.width(width).aspectRatio(2f / 3f)
            .shadow(16.dp, shape)
            .clip(shape)
            .background(StakSurface)
            .border(1.dp, Color.White.copy(alpha = .16f), shape),
    ) {
        StakArtwork(
            model = title.cinematicArtwork ?: title.poster,
            contentDescription = null,
            modifier = Modifier.matchParentSize().blur(18.dp).graphicsLayer { alpha = .5f },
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
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(
                    .64f to Color.Transparent,
                    1f to Color.Black.copy(alpha = .55f),
                )
            )
        )
        if (title.heroTextless) {
            val logoUrl = title.logo ?: CinematicArtwork.metahubLogo(title.imdbId)
            if (logoUrl != null) {
                EditorialLogo(
                    url = logoUrl,
                    name = title.name,
                    active = active,
                    reduced = reduced,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp).fillMaxWidth(.68f),
                )
            } else {
                EditorialCardTitle(title.name, Modifier.align(Alignment.BottomCenter))
            }
        } else {
            EditorialCardTitle(title.name, Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun EditorialCardTitle(name: String, modifier: Modifier) {
    Text(
        name.uppercase(),
        modifier = modifier.padding(horizontal = 16.dp, vertical = 18.dp),
        fontFamily = DisplayFont,
        fontSize = 16.sp,
        lineHeight = 19.sp,
        color = StakText,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun PagerStep(glyph: String, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(24.dp).clip(CircleShape).clickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Text(glyph, fontFamily = TextFont, fontSize = 13.sp, color = StakTextSoft)
    }
}

@Composable
private fun HeroIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(36.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, tint = StakText, modifier = Modifier.size(18.dp))
    }
}

private fun titleCount(count: Int): String =
    String.format(java.util.Locale.ENGLISH, "%,d", count).replace(',', ' ')

/** The bed can be dark; lift the tint to a visible luminance while keeping the hue. */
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
