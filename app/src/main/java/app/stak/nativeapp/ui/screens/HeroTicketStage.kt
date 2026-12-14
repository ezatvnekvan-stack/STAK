package app.stak.nativeapp.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.pager.PagerState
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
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
 * The ticket hero: the title as a cinema ticket stub. The poster carries the wordmark on its lower
 * edge, the tear-off half lists the facts (year, seasons, episodes, runtime, status, rating), and
 * the animated lap marks sit underneath. A swipe lifts the stub and brings the next one in.
 */
@Composable
internal fun HeroTicketStage(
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
        label = "ticket-ambient"
    )
    val glow = heroFieldTint(ambient)
    LaunchedEffect(glow) { BackdropTint.tint = glow }

    val config = LocalConfiguration.current
    val screenW = config.screenWidthDp.dp
    val topInset = safeTopInset(8.dp)
    val mastheadH = 30.dp
    val ticketH = (screenW - 32.dp) * .52f * 1.5f
    val heroHeight = topInset + 10.dp + mastheadH + 6.dp + ticketH + 12.dp + 16.dp + 6.dp + 30.dp

    Box(modifier.fillMaxWidth().height(heroHeight).testTag("home-hero")) {
        Box(
            Modifier.fillMaxSize().drawBehind {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(glow.copy(alpha = .22f), glow.copy(alpha = .06f), Color.Transparent),
                        center = Offset(size.width / 2f, size.height * .42f),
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
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxWidth().height(ticketH),
                pageSize = PageSize.Fill,
                beyondViewportPageCount = 1,
                key = { page -> "$page:${items[Math.floorMod(page, count)].mediaKey}" }
            ) { page ->
                val title = items[Math.floorMod(page, count)]
                val offset = (pager.currentPage - page) + pager.currentPageOffsetFraction
                Box(
                    Modifier.fillMaxSize().padding(horizontal = 16.dp)
                        .graphicsLayer {
                            // The stub lifts and fades while it leaves: the tear-off, not a slide.
                            val away = min(1f, abs(offset))
                            translationY = -away * 18.dp.toPx()
                            alpha = 1f - away * .55f
                        }
                ) {
                    TicketCard(title, onOpen = { onOpenTitle(title) })
                }
            }
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().height(16.dp).padding(horizontal = 20.dp), contentAlignment = Alignment.CenterStart) {
                AnimatedContent(
                    targetState = current.mediaKey,
                    transitionSpec = {
                        fadeIn(tween(if (reduced) 0 else StakMotion.Standard)) togetherWith
                            fadeOut(tween(if (reduced) 0 else StakMotion.Quick))
                    },
                    label = "ticket-genres"
                ) { key ->
                    val title = items.firstOrNull { it.mediaKey == key } ?: current
                    Text(
                        title.genres.take(3).joinToString(" · ").uppercase(),
                        fontFamily = TextFont, fontSize = 8.sp, letterSpacing = 1.2.sp,
                        color = StakTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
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
 * One ticket: the poster (with its wordmark) on the left, the tear-off half on the right. The extra
 * facts only appear when the provider actually sent them - a missing one is absent, never a dash.
 */
@Composable
private fun TicketCard(title: MediaItem, onOpen: () -> Unit) {
    val shape = RoundedCornerShape(6.dp)
    val poster = title.cinematicArtwork ?: title.poster
    val logo = artworkLogo(title.mediaKey, title.logo ?: CinematicArtwork.metahubLogo(title.imdbId))
    Row(
        Modifier.fillMaxSize()
            .clip(shape)
            .background(StakSurface2)
            .border(1.dp, Color.White.copy(alpha = .14f), shape)
            .clickable(role = Role.Button, onClick = onOpen)
            .testTag("hero-ticket-${title.mediaKey}")
    ) {
        Box(Modifier.weight(.52f).fillMaxHeight()) {
            StakArtwork(poster ?: title.poster, title.name, Modifier.fillMaxSize())
            Box(
                Modifier.matchParentSize().background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        .55f to Color.Transparent,
                        1f to Color.Black.copy(alpha = .72f)
                    )
                )
            )
            if (logo != null) {
                var failed by remember(logo) { mutableStateOf(false) }
                if (!failed) {
                    AsyncImage(
                        model = CinematicArtwork.original(logo),
                        contentDescription = title.name,
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.BottomCenter,
                        onError = { failed = true },
                        modifier = Modifier.align(Alignment.BottomCenter)
                            .padding(start = 12.dp, end = 12.dp, bottom = 20.dp)
                            .fillMaxWidth(.68f).height(44.dp)
                    )
                }
            }
        }
        Column(
            Modifier.weight(.48f).fillMaxHeight()
                .drawBehind {
                    // The tear line: a dashed rule with a notch at each end.
                    val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()), 0f)
                    drawLine(
                        Color.White.copy(alpha = .20f),
                        Offset(0f, 0f), Offset(0f, size.height), 1.dp.toPx(), pathEffect = dash
                    )
                    drawCircle(Color.Black.copy(alpha = .70f), 5.5.dp.toPx(), Offset(0f, 0f))
                    drawCircle(Color.Black.copy(alpha = .70f), 5.5.dp.toPx(), Offset(0f, size.height))
                }
                .padding(start = 14.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TicketFact("YEAR", title.year)
            if (title.isSeries) TicketFact("SEASONS", title.seasonCount?.toString())
            if (title.isSeries) TicketFact("EPISODES", title.episodeCount?.toString())
            TicketFact("RUNTIME", heroRuntimeLabel(title.runtime))
            TicketFact("STATUS", heroStatusLabel(title.status))
            title.certification?.takeIf { it.isNotBlank() }?.let {
                Column {
                    Text(
                        "RATED", fontFamily = TextFont, fontSize = 5.5.sp, letterSpacing = 1.4.sp,
                        color = StakTextMuted, maxLines = 1
                    )
                    Spacer(Modifier.height(3.dp))
                    StakRatingBadge(it, size = 8.5.sp, scrim = true)
                }
            }
        }
    }
}

@Composable
private fun TicketFact(label: String, value: String?) {
    if (value.isNullOrBlank()) return
    Column {
        Text(
            label, fontFamily = TextFont, fontSize = 5.5.sp, letterSpacing = 1.4.sp,
            color = StakTextMuted, maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Text(
            value, fontFamily = TextFont, fontSize = 9.sp, letterSpacing = .3.sp,
            color = StakText, maxLines = 1, overflow = TextOverflow.Ellipsis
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
            "${(index + 1).toString().padStart(2, '0')} / ${heroCountLabel(count)}",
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

/** "51 min" -> "51 MIN"; a series runtime is the episode length, which is what the stub wants. */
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

/** TMDb's status sentence, in the ticket's own vocabulary. */
private fun heroStatusLabel(raw: String?): String? {
    val value = raw?.trim()?.takeIf { it.isNotBlank() } ?: return null
    val key = value.lowercase()
    return when {
        "returning" in key -> "RETURNING"
        "ended" in key -> "ENDED"
        "cancel" in key -> "CANCELED"
        "production" in key || "planned" in key -> "IN PRODUCTION"
        "released" in key -> "RELEASED"
        else -> value.uppercase()
    }
}

private fun heroCountLabel(count: Int): String =
    String.format(java.util.Locale.ENGLISH, "%,d", count).replace(',', ' ')
