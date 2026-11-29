@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.catalog.ReleaseEvent
import app.stak.nativeapp.data.catalog.cinematicImage
import app.stak.nativeapp.data.catalog.cinematicImageFallback
import app.stak.nativeapp.ui.components.ProjectorArtwork
import app.stak.nativeapp.ui.components.StakArtwork
import app.stak.nativeapp.ui.theme.*
import java.time.LocalDate

/**
 * HOME WALL: the library as one continuous poster wall, with a continue insert and a coming band.
 *
 * The grid is the screen: three columns, three dp gaps, no section headers, no hero, no autoplay.
 * Tiles expand in place on long press (two columns, 16:9) with two real actions; everything else
 * dims. See `docs/` and the plan for the numbers.
 */
@Composable
fun HomeWall(
    items: List<MediaItem>,
    continueItem: MediaItem?,
    coming: ReleaseEvent?,
    onOpenTitle: (MediaItem, String) -> Unit,
    onSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLibrary: () -> Unit,
    reducedMotion: Boolean,
    loading: Boolean = false,
    modifier: Modifier = Modifier
) {
    val cells = remember(items, continueItem, coming, loading) {
        if (loading && items.isEmpty() && continueItem == null) List(6) { WallCell.Skeleton }
        else wallCells(items, continueItem, coming)
    }
    val grid = rememberLazyGridState()
    var focused by remember { mutableStateOf<String?>(null) }
    val haptics = LocalHapticFeedback.current
    val projector = remember { NativeRuntime.settings.projectorHero }
    val density = LocalDensity.current
    val scrim by remember {
        derivedStateOf {
            val px = with(density) { 96.dp.toPx() }
            if (grid.firstVisibleItemIndex > 0) 1f else (grid.firstVisibleItemScrollOffset / px).coerceIn(0f, 1f)
        }
    }

    Box(modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            state = grid,
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
            contentPadding = PaddingValues(bottom = 104.dp)
        ) {
            itemsIndexed(
                items = cells,
                key = { index, cell -> if (cell is WallCell.Skeleton) "skeleton-$index" else wallCellKey(cell) },
                span = { index, _ ->
                    val cell = cells[index]
                    val isFocused = cell is WallCell.Poster && focused == cell.item.mediaKey
                    GridItemSpan(if (cell.isFullWidth || isFocused) if (isFocused) 2 else 3 else 1)
                },
                contentType = { _, cell -> cell::class.simpleName }
            ) { _, cell ->
                val dim = focused != null && !(cell is WallCell.Poster && cell.item.mediaKey == focused)
                Box(Modifier.graphicsLayer { alpha = if (dim) 0.35f else 1f }) {
                    when (cell) {
                        is WallCell.Continue -> WallContinue(cell.item, projector, reducedMotion) {
                            onOpenTitle(cell.item, "wall-continue-${cell.item.mediaKey}")
                        }
                        is WallCell.Poster -> {
                            val isFocused = focused == cell.item.mediaKey
                            WallPoster(
                                item = cell.item,
                                focused = isFocused,
                                onOpen = { onOpenTitle(cell.item, "wall-${cell.item.mediaKey}") },
                                onFocus = {
                                    focused = cell.item.mediaKey
                                    if (!reducedMotion) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                                onClose = { focused = null }
                            )
                        }
                        is WallCell.Coming -> WallComing(cell.event) { onOpenTitle(cell.event.media, "wall-coming-${cell.event.media.mediaKey}") }
                        WallCell.Add -> WallAdd { onOpenLibrary() }
                        WallCell.End -> WallEnd(items.size, onOpenLibrary)
                        WallCell.Skeleton -> Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(2.dp)).background(StakTilePlaceholder))
                    }
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().align(Alignment.TopCenter).background(
                Brush.verticalGradient(0f to StakTopScrim, 0.62f to StakTopScrimFade, 1f to Color.Transparent)
            ).graphicsLayer { alpha = 0.55f + 0.45f * scrim }.padding(start = 18.dp, end = 8.dp).height(60.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("STAK", fontFamily = DotoFont, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, letterSpacing = 4.sp, color = StakText)
            Spacer(Modifier.weight(1f))
            WallIcon(Lucide.Search, "Keresés", onSearch)
            WallIcon(Lucide.Settings, "Beállítások", onOpenSettings)
        }
    }
}

@Composable
private fun WallIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).combinedClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.material3.Icon(icon, label, tint = StakText, modifier = Modifier.size(17.dp))
    }
}

@Composable
private fun WallPoster(item: MediaItem, focused: Boolean, onOpen: () -> Unit, onFocus: () -> Unit, onClose: () -> Unit) {
    val shape = RoundedCornerShape(if (focused) 3.dp else 2.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(if (focused) 16f / 9f else 2f / 3f)
            .clip(shape)
            .background(StakTilePlaceholder)
            .combinedClickable(onClick = if (focused) onOpen else onOpen, onLongClick = if (focused) null else onFocus)
    ) {
        if (focused && NativeRuntime.settings.projectorHero) {
            ProjectorArtwork(item.cinematicImage, item.name, Modifier.fillMaxSize(), Alignment.Center, item.cinematicImageFallback, animate = true)
        } else {
            StakArtwork(item.cinematicImage, item.name, Modifier.fillMaxSize(), ContentScale.Crop, alignment = Alignment.Center, fallbackModel = item.cinematicImageFallback)
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.52f to Color.Transparent, 0.78f to StakCaptionMid, 1f to StakCaptionFade)))

        wallStamp(item)?.let { stamp ->
            Text(
                stamp,
                fontFamily = SpaceMonoFont, fontSize = 5.6.sp, letterSpacing = .1.sp, color = StakText,
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                    .background(StakChipScrim, RoundedCornerShape(2.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(2.dp))
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
        if (item.watched) {
            Text(
                "✓", fontFamily = SpaceMonoFont, fontSize = 8.sp, color = StakText,
                modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                    .background(StakChipScrim, RoundedCornerShape(2.dp))
                    .padding(horizontal = 3.dp, vertical = 1.dp)
            )
        }
        Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 7.dp, vertical = if (focused) 42.dp else 7.dp)) {
            Text(
                item.name,
                fontFamily = SpaceMonoFont, fontWeight = FontWeight.SemiBold,
                fontSize = if (focused) 12.sp else 7.5.sp, lineHeight = if (focused) 15.sp else 10.sp,
                color = StakText, maxLines = if (focused) 2 else 1, overflow = TextOverflow.Ellipsis
            )
            val meta = wallMeta(item)
            if (meta.isNotBlank()) {
                Text(
                    meta, fontFamily = SpaceMonoFont, fontSize = if (focused) 7.sp else 5.6.sp,
                    letterSpacing = .12.sp, color = Color.White.copy(alpha = 0.70f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = if (focused) 3.dp else 2.dp)
                )
            }
        }
        if (item.progress in 0.001f..0.999f) {
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(2.dp).background(Color.White.copy(alpha = 0.20f))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(item.progress).background(StakAccent))
            }
        }
        if (focused) {
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(34.dp)
                    .background(StakActionScrim).border(1.dp, Color.White.copy(alpha = 0.12f))
            ) {
                WallAction("MEGNYITÁS", Modifier.weight(1f), onOpen)
                Box(Modifier.width(1.dp).height(34.dp).background(Color.White.copy(alpha = 0.13f)))
                WallAction("BEZÁRÁS", Modifier.weight(1f), onClose)
            }
        }
    }
}

@Composable
private fun WallAction(label: String, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.fillMaxHeight().combinedClickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(label, fontFamily = SpaceMonoFont, fontSize = 6.5.sp, letterSpacing = 1.2.sp, color = StakText)
    }
}

@Composable
private fun WallContinue(item: MediaItem, projector: Boolean, reducedMotion: Boolean, onOpen: () -> Unit) {
    val remaining = ((item.durationMs - item.positionMs).coerceAtLeast(0) / 60_000).toInt()
    val meta = listOfNotNull(
        item.season?.let { season -> item.episode?.let { "S${season.toString().padStart(2, '0')}E${it.toString().padStart(2, '0')}" } },
        if (remaining > 0) "$remaining PERC VAN HÁTRA" else null
    ).joinToString(" · ")
    Box(
        Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(2.dp))
            .background(StakTilePlaceholder).combinedClickable(onClick = onOpen)
    ) {
        if (projector) {
            ProjectorArtwork(item.cinematicImage, item.name, Modifier.fillMaxSize(), Alignment.Center, item.cinematicImageFallback, animate = !reducedMotion)
        } else {
            StakArtwork(item.cinematicImage, item.name, Modifier.fillMaxSize(), ContentScale.Crop, alignment = Alignment.Center, fallbackModel = item.cinematicImageFallback)
        }
        Box(Modifier.fillMaxSize().background(
            Brush.horizontalGradient(0f to StakContinueFade, 0.55f to StakContinueMid, 1f to Color.Transparent)
        ))
        Column(Modifier.align(Alignment.BottomStart).padding(start = 14.dp, end = 120.dp, bottom = 22.dp)) {
            Text("FOLYTATÁS", fontFamily = SpaceMonoFont, fontSize = 6.4.sp, letterSpacing = 2.2.sp, color = Color.White.copy(alpha = 0.60f))
            Text(
                item.name, fontFamily = DotoFont, fontWeight = FontWeight.ExtraBold,
                fontSize = 22.sp, lineHeight = 21.sp, color = StakText, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 5.dp)
            )
            if (meta.isNotBlank()) {
                Text(meta, fontFamily = SpaceMonoFont, fontSize = 6.4.sp, letterSpacing = 1.sp, color = Color.White.copy(alpha = 0.58f), modifier = Modifier.padding(top = 6.dp))
            }
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 26.dp).size(38.dp), contentAlignment = Alignment.Center) {
            val fraction = item.progress.coerceIn(0f, 1f)
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(Color.White.copy(alpha = 0.28f), style = Stroke(width = 2.dp.toPx()))
                if (fraction > 0f) drawArc(
                    color = StakAccent, startAngle = -90f, sweepAngle = 360f * fraction, useCenter = false,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            Text("${(fraction * 100).toInt()}", fontFamily = SpaceMonoFont, fontSize = 7.sp, color = StakText)
        }
        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(2.dp).background(Color.White.copy(alpha = 0.14f))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(item.progress.coerceIn(0f, 1f)).background(StakAccent))
        }
    }
}

@Composable
private fun WallComing(event: ReleaseEvent, onOpen: () -> Unit) {
    val (weekday, day, month) = comingDateParts(event.date)
    Row(
        Modifier.fillMaxWidth().height(74.dp).background(StakWallBand)
            .border(1.dp, Color.White.copy(alpha = 0.10f)).combinedClickable(onClick = onOpen)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(44.dp)) {
            Text(weekday, fontFamily = SpaceMonoFont, fontSize = 6.sp, letterSpacing = 1.6.sp, color = Color.White.copy(alpha = 0.45f))
            Text(day, fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 19.sp, color = StakText)
            Text(month, fontFamily = SpaceMonoFont, fontSize = 6.sp, letterSpacing = 1.6.sp, color = Color.White.copy(alpha = 0.45f))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(event.title, fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = StakText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(event.releaseLabel, if (event.season != null) "S${event.season}" else null).joinToString(" · ").ifBlank { "MEGJELENÉS" },
                fontFamily = SpaceMonoFont, fontSize = 6.sp, letterSpacing = 1.4.sp, color = Color.White.copy(alpha = 0.45f),
                modifier = Modifier.padding(top = 3.dp)
            )
        }
    }
}

@Composable
private fun WallAdd(onOpen: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().height(120.dp)
            .border(1.dp, Color.White.copy(alpha = 0.12f)).combinedClickable(onClick = onOpen),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("＋", fontFamily = SpaceMonoFont, fontSize = 18.sp, color = Color.White.copy(alpha = 0.55f))
        Text(
            "FORRÁS KERESÉSE", fontFamily = SpaceMonoFont, fontSize = 6.5.sp, letterSpacing = 1.8.sp,
            color = Color.White.copy(alpha = 0.55f), modifier = Modifier.padding(top = 6.dp)
        )
    }
}

@Composable
private fun WallEnd(count: Int, onOpenLibrary: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(96.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(wallCountLine(count), fontFamily = SpaceMonoFont, fontSize = 7.sp, letterSpacing = 1.8.sp, color = Color.White.copy(alpha = 0.40f))
        Spacer(Modifier.weight(1f))
        Text(
            "ÖSSZES", fontFamily = SpaceMonoFont, fontSize = 7.sp, letterSpacing = 1.8.sp, color = StakText,
            modifier = Modifier.combinedClickable(onClick = onOpenLibrary).padding(vertical = 12.dp)
        )
    }
}

private fun wallCellKey(cell: WallCell): String = when (cell) {
    is WallCell.Continue -> "continue"
    is WallCell.Poster -> cell.item.mediaKey
    is WallCell.Coming -> "coming"
    WallCell.Add -> "add"
    WallCell.End -> "end"
    WallCell.Skeleton -> "skeleton"
}

/** The Coming band is placed by `wallCells`; this keeps the date helper importable for tests. */
internal fun comingPartsForTest(date: LocalDate) = comingDateParts(date)
