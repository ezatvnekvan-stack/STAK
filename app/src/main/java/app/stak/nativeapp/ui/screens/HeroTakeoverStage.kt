package app.stak.nativeapp.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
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
import coil.request.ImageRequest
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.artwork.artworkLogo
import app.stak.nativeapp.data.catalog.CinematicArtwork
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min

/** The wordmark sheen has no resting position: `-1f` means it is not drawn. */
private const val HeroShineIdle = -1f

/**
 * The poster takeover hero: the featured poster fills the width (cropped from the top), its wordmark
 * sits on the lower third as a left-aligned credit block over a drawn hairline, then two tiers of
 * facts and the tick ladder with the counter in one line.
 *
 * The picture and the single scrim live in one offscreen layer, so the `DstIn` mask fades *that*
 * layer into the page: the artwork dissolves into the feed's own colour instead of ending on an
 * edge, and the page's background keeps showing through. The copy sits above the masked layer, so
 * it never dims; one scrim serves every page, so a swipe cannot double-darken.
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
        // Picture + one scrim, isolated so the mask fades this layer only: the fade lands on the
        // page's own colour and never punches a hole through the feed behind it.
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.verticalGradient(
                            0f to Color.White,
                            .60f to Color.White,
                            .78f to Color.White.copy(alpha = .48f),
                            .90f to Color.White.copy(alpha = .12f),
                            1f to Color.Transparent
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
        ) {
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
                            // The next poster rises from below while the leaving one drifts up.
                            translationY = away * 20.dp.toPx()
                            val scale = 1f + away * .02f
                            scaleX = scale
                            scaleY = scale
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
                }
            }
            // The only scrim: it darkens under the masthead and under the copy, and it is masked
            // with the picture, so it can never leave a band of its own.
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
            // The copy belongs to the settled title, not to a page: it rises once per change and
            // never slides with the swipe. Each element carries its own entrance beat (logo rise,
            // hairline draw, facts stagger, one sheen), all on the shared motion scale.
            AnimatedContent(
                targetState = current.mediaKey,
                transitionSpec = {
                    (fadeIn(tween(if (reduced) 0 else StakMotion.Quick, easing = StakMotion.Ease)) togetherWith
                        fadeOut(tween(if (reduced) 0 else StakMotion.Quick)))
                        .using(SizeTransform(clip = false))
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                label = "hero-copy"
            ) { key ->
                val title = items.firstOrNull { it.mediaKey == key } ?: current
                HeroCopy(title, reduced)
            }
            Spacer(Modifier.height(10.dp))
            HeroTickRail(
                count = count,
                index = index,
                reduced = reduced,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                onJump = { target ->
                    scope.launch {
                        pager.animateScrollToPage(
                            pager.currentPage + (target - index),
                            animationSpec = tween(if (reduced) 0 else StakMotion.Slow, easing = StakMotion.Ease)
                        )
                    }
                }
            )
            Spacer(Modifier.height(14.dp))
        }
    }
}

/**
 * The left-aligned credit block of one title: wordmark, a hairline that draws itself open, the two
 * fact tiers, then nothing else. Every beat reads its [Animatable] only in a layer or draw lambda,
 * so the entrance invalidates layers instead of recomposing the block on each frame.
 */
@Composable
private fun HeroCopy(title: MediaItem, reduced: Boolean) {
    val logo = remember { Animatable(if (reduced) 1f else 0f) }
    val rule = remember { Animatable(if (reduced) 1f else 0f) }
    val spine = remember { Animatable(if (reduced) 1f else 0f) }
    val detail = remember { Animatable(if (reduced) 1f else 0f) }
    val shine = remember { Animatable(HeroShineIdle) }
    LaunchedEffect(reduced) {
        if (reduced) {
            logo.snapTo(1f)
            rule.snapTo(1f)
            spine.snapTo(1f)
            detail.snapTo(1f)
            shine.snapTo(HeroShineIdle)
            return@LaunchedEffect
        }
        logo.snapTo(0f)
        rule.snapTo(0f)
        spine.snapTo(0f)
        detail.snapTo(0f)
        shine.snapTo(HeroShineIdle)
        // One choreography: the wordmark rises first, the hairline opens under it while the facts
        // settle in a quick stagger, and one soft sheen crosses the wordmark once it has landed.
        launch { logo.animateTo(1f, tween(StakMotion.Hero, easing = StakMotion.Ease)) }
        launch {
            delay((StakMotion.Quick / 2).toLong())
            rule.animateTo(1f, tween(StakMotion.Slow, easing = StakMotion.Ease))
        }
        launch {
            delay(StakMotion.Quick.toLong())
            spine.animateTo(1f, tween(StakMotion.Standard, easing = StakMotion.Ease))
        }
        launch {
            delay((StakMotion.Quick + StakMotion.Quick / 2).toLong())
            detail.animateTo(1f, tween(StakMotion.Standard, easing = StakMotion.Ease))
        }
        launch {
            delay((StakMotion.Quick * 2).toLong())
            shine.snapTo(0f)
            shine.animateTo(1f, tween(StakMotion.Loop, easing = LinearEasing))
            shine.snapTo(HeroShineIdle)
        }
    }
    Column(Modifier.fillMaxWidth()) {
        Wordmark(
            title = title,
            enter = { logo.value },
            shine = { shine.value },
            modifier = Modifier.fillMaxWidth(.78f).height(64.dp)
        )
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier.fillMaxWidth().height(1.dp)
                .graphicsLayer {
                    scaleX = rule.value
                    transformOrigin = TransformOrigin(0f, .5f)
                }
                .background(
                    Brush.horizontalGradient(
                        0f to Color.White.copy(alpha = .34f),
                        .55f to Color.White.copy(alpha = .12f),
                        1f to Color.Transparent
                    )
                )
        )
        Spacer(Modifier.height(12.dp))
        HeroFacts(title, spineEnter = { spine.value }, detailEnter = { detail.value })
    }
}

/**
 * The wordmark: one image, the shared rise, and one soft diagonal sheen that crosses it once after
 * the logo lands. Coil's own crossfade is off, because two fades at once read as a flash.
 */
@Composable
private fun Wordmark(
    title: MediaItem,
    enter: () -> Float,
    shine: () -> Float,
    modifier: Modifier = Modifier
) {
    val logo = artworkLogo(title.mediaKey, title.logo ?: CinematicArtwork.metahubLogo(title.imdbId))
    var failed by remember(logo) { mutableStateOf(false) }
    val context = LocalContext.current
    val mark = modifier
        .graphicsLayer {
            val e = enter()
            alpha = e
            translationY = (1f - e) * 24f * density
            val s = .90f + .10f * e
            scaleX = s
            scaleY = s
            compositingStrategy = CompositingStrategy.Offscreen
        }
        .drawWithContent {
            drawContent()
            val p = shine()
            if (p in 0f..1f) {
                val band = size.width * .26f
                val x = -band + (size.width + band * 2f) * p
                rotate(14f, pivot = Offset(size.width / 2f, size.height / 2f)) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, Color.White.copy(alpha = .26f), Color.Transparent),
                            startX = x,
                            endX = x + band
                        ),
                        topLeft = Offset(-size.width, -size.height),
                        size = Size(size.width * 3f, size.height * 3f),
                        blendMode = BlendMode.SrcAtop
                    )
                }
            }
        }
    if (logo != null && !failed) {
        val request = remember(logo, context) {
            ImageRequest.Builder(context).data(CinematicArtwork.original(logo)).crossfade(0).build()
        }
        AsyncImage(
            model = request,
            contentDescription = title.name,
            contentScale = ContentScale.Fit,
            alignment = Alignment.CenterStart,
            onError = { failed = true },
            modifier = mark
        )
    } else {
        Box(mark, contentAlignment = Alignment.CenterStart) {
            Text(
                title.name.uppercase(), fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold,
                fontSize = 24.sp, lineHeight = 26.sp, color = StakText, maxLines = 2,
                overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Start
            )
        }
    }
}

/** The two fact tiers: year/genre, then length/seasons with the rating mark. */
@Composable
private fun HeroFacts(title: MediaItem, spineEnter: () -> Float, detailEnter: () -> Float) {
    val spine = heroSpine(title)
    val detail = heroDetail(title)
    val cert = title.certification?.takeIf { it.isNotBlank() }
    if (spine.isEmpty() && detail.isEmpty() && cert == null) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (spine.isNotEmpty()) {
            Text(
                spine,
                Modifier.graphicsLayer {
                    val a = spineEnter()
                    alpha = a
                    translationY = (1f - a) * 10f * density
                },
                fontFamily = TextFont, fontSize = 9.5.sp, letterSpacing = 1.4.sp,
                color = StakTextSoft, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        if (detail.isNotEmpty() || cert != null) {
            Row(
                Modifier.graphicsLayer {
                    val a = detailEnter()
                    alpha = a
                    translationY = (1f - a) * 10f * density
                },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                if (detail.isNotEmpty()) {
                    Text(
                        detail, Modifier.weight(1f, fill = false),
                        fontFamily = TextFont, fontSize = 8.sp, letterSpacing = 1.2.sp,
                        color = StakTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                StakRatingBadge(cert, size = 8.sp, scrim = true)
            }
        }
    }
}

/**
 * The tick ladder: one tick per featured title, the current one white and taller, drawn on the left
 * and the `NN / NN` counter on the same line at the right. Each tick is an 8 dp wide, 26 dp tall
 * target (narrower only when the featured set is very long); nothing else counts pages.
 */
@Composable
private fun HeroTickRail(
    count: Int,
    index: Int,
    reduced: Boolean,
    onJump: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val targetWidth = when {
        count <= 30 -> 8.dp
        count <= 50 -> 6.dp
        count <= 80 -> 4.dp
        else -> 2.dp
    }
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(horizontalArrangement = Arrangement.Start, verticalAlignment = Alignment.CenterVertically) {
            repeat(count) { i ->
                val active = i == index
                val tickHeight by animateDpAsState(
                    targetValue = if (active) 9.dp else 5.dp,
                    animationSpec = tween(if (reduced) 0 else StakMotion.Standard, easing = StakMotion.Ease),
                    label = "hero-tick-height"
                )
                val tickColor by animateColorAsState(
                    targetValue = if (active) Color.White else Color.White.copy(alpha = .24f),
                    animationSpec = tween(if (reduced) 0 else StakMotion.Standard, easing = StakMotion.Ease),
                    label = "hero-tick-color"
                )
                Box(
                    Modifier.width(targetWidth).height(26.dp)
                        .clickable(role = Role.Button) { onJump(i) }
                        .semantics { contentDescription = "Featured title ${i + 1} of $count" },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier.width(2.dp).height(tickHeight).background(tickColor)
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Text(
            "${(index + 1).toString().padStart(2, '0')} / ${heroTakeoverCount(count)}",
            Modifier.padding(start = 10.dp).testTag("hero-counter"),
            fontFamily = TextFont, fontSize = 8.sp, letterSpacing = 1.5.sp, color = StakTextMuted,
            maxLines = 1
        )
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

/** "2021 · SCIENCE FICTION" - year then the first genre; missing parts are omitted, never a dash. */
internal fun heroSpine(title: MediaItem): String = listOfNotNull(
    title.year?.trim()?.takeIf { it.isNotEmpty() },
    title.genres.firstOrNull { it.isNotBlank() }?.trim()?.uppercase()
).joinToString(" · ")

/** "2H 35M · 2 SEASONS" - runtime then the season count, each omitted when unknown. */
internal fun heroDetail(title: MediaItem): String = listOfNotNull(
    heroTakeoverRuntime(title.runtime),
    title.seasonCount?.takeIf { it > 0 }?.let { "$it ${if (it == 1) "SEASON" else "SEASONS"}" }
).joinToString(" · ")

/** "51 min" -> "51M", "2h 35m" -> "2H 35M"; a series runtime is the episode length. */
internal fun heroTakeoverRuntime(raw: String?): String? {
    val value = raw?.trim()?.takeIf { it.isNotBlank() } ?: return null
    val hoursPart = Regex("(\\d+)\\s*h", RegexOption.IGNORE_CASE).find(value)?.groupValues?.get(1)?.toIntOrNull()
    val minutes = if (hoursPart != null) {
        hoursPart * 60 + (Regex("(\\d+)\\s*m", RegexOption.IGNORE_CASE).find(value)?.groupValues?.get(1)?.toIntOrNull() ?: 0)
    } else {
        Regex("(\\d+)").find(value)?.groupValues?.get(1)?.toIntOrNull() ?: return value.uppercase()
    }
    if (minutes <= 0 || minutes > 600) return value.uppercase()
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours > 0 && rest > 0 -> "${hours}H ${rest}M"
        hours > 0 -> "${hours}H"
        else -> "${rest}M"
    }
}

internal fun heroTakeoverCount(count: Int): String =
    String.format(java.util.Locale.ENGLISH, "%,d", count).replace(',', ' ')
