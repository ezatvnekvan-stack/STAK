@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.*
import app.stak.nativeapp.ui.components.StakButton
import app.stak.nativeapp.ui.components.StakButtonVariant
import app.stak.nativeapp.ui.theme.*
import app.stak.nativeapp.data.catalog.EpisodeGrid
import app.stak.nativeapp.data.catalog.EpisodeRatingBands
import app.stak.nativeapp.data.catalog.ImdbLocalIndex
import app.stak.nativeapp.data.catalog.ImdbRatingsCache
import app.stak.nativeapp.data.catalog.ImdbRatingsCoordinator
import app.stak.nativeapp.data.Episode
import app.stak.nativeapp.data.net.number
import app.stak.nativeapp.data.net.text

/**
 * The monochrome mark used instead of the "rating grid" label: the IMDb badge
 * and a 3x3 grid next to it, sized to sit inside the Episodes header row.
 */
@Composable fun ImdbGridMark(scale: Float = 1f, modifier: Modifier = Modifier) {
    val gap = (1.2f * scale).dp
    val cell = (4.4f * scale).dp
    val filled = remember { setOf(0 to 1, 1 to 1, 2 to 0) }
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((5f * scale).dp)
    ) {
        Text(
            "IMDb",
            fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold,
            fontSize = (10f * scale).sp, letterSpacing = (-0.4f * scale).sp,
            color = StakText, maxLines = 1
        )
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            repeat(3) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    repeat(3) { column ->
                        val on = (row to column) in filled
                        Box(
                            Modifier.size(cell).clip(RoundedCornerShape((1.3f * scale).dp))
                                .then(
                                    if (on) Modifier.background(StakText.copy(alpha = .9f))
                                    else Modifier.border(0.9f.dp, StakText.copy(alpha = .42f), RoundedCornerShape((1.3f * scale).dp))
                                )
                        )
                    }
                }
            }
        }
    }
}

/**
 * Text-free grid: season columns, episode rows and the average line. The button
 * in the header carries the mark; this panel is only the grid.
 */
@Composable fun EpisodeRatingPanel(
    episodes: List<Episode>,
    seriesImdb: String?,
    loading: Boolean,
    onOpenSettings: () -> Unit
) {
    var revision by remember { mutableStateOf(0) }
    var filling by remember { mutableStateOf(false) }
    val cacheRevision by ImdbRatingsCache.revision.collectAsState()

    LaunchedEffect(seriesImdb, episodes.size, cacheRevision) {
        if (seriesImdb.isNullOrBlank() || episodes.isEmpty()) return@LaunchedEffect
        if (ImdbLocalIndex.seriesKnown(seriesImdb)) return@LaunchedEffect
        filling = true
        try {
            if (ImdbRatingsCoordinator.ensureSeries(seriesImdb)) revision++
        } finally {
            filling = false
        }
    }

    val grid = remember(episodes, seriesImdb, revision, cacheRevision) {
        EpisodeGrid.build(episodes) { season, number ->
            ImdbRatingsCache.episode(seriesImdb, season, number)?.rating
        }
    }

    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        when {
            grid.seasons.isEmpty() && loading ->
                Text("Loading episodes…", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = StakTextMuted)
            grid.seasons.isEmpty() ->
                Text("No episodes available for this series yet.", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = StakTextMuted)
            !grid.hasRatings() -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    if (filling) "Reading the daily IMDb scores…" else "No episode scores yet.",
                    fontFamily = SpaceMonoFont, fontSize = 11.sp, color = StakTextMuted
                )
                if (!filling) StakButton("Ratings settings", onOpenSettings, compact = true, variant = StakButtonVariant.Ghost)
            }
            else -> RatingGridBody(grid)
        }
    }
}

@Composable private fun RatingGridBody(grid: EpisodeGrid) {
    val vertical = rememberScrollState()
    val horizontal = rememberScrollState()
    val cellWidth = 40.dp
    val cellHeight = 27.dp

    Box(Modifier.fillMaxWidth().heightIn(max = 430.dp).verticalScroll(vertical)) {
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.width(32.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Spacer(Modifier.height(16.dp))
                for (number in 1..grid.maxEpisodes) {
                    Box(Modifier.height(cellHeight).fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                        Text("E$number", fontFamily = SpaceMonoFont, fontSize = 9.sp, color = StakTextMuted, modifier = Modifier.padding(end = 4.dp))
                    }
                }
                Box(Modifier.height(20.dp).fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                    Text("AVG", fontFamily = SpaceMonoFont, fontSize = 9.sp, color = StakTextMuted, modifier = Modifier.padding(end = 4.dp))
                }
            }
            Row(Modifier.horizontalScroll(horizontal), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                grid.seasons.forEach { season ->
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Box(Modifier.height(16.dp).width(cellWidth), contentAlignment = Alignment.Center) {
                            Text("S$season", fontFamily = SpaceMonoFont, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = StakTextSoft)
                        }
                        for (number in 1..grid.maxEpisodes) {
                            if (!grid.exists(season, number)) {
                                Spacer(Modifier.width(cellWidth).height(cellHeight))
                                continue
                            }
                            val rating = grid.cell(season, number)
                            val band = EpisodeRatingBands.of(rating)
                            Box(
                                Modifier.width(cellWidth).height(cellHeight)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(band?.let { Color(it.fill) } ?: Color.White.copy(alpha = .05f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    rating?.let { String.format(java.util.Locale.US, "%.1f", it) } ?: "–",
                                    fontFamily = SpaceMonoFont, fontSize = 10.sp, fontWeight = FontWeight.Medium,
                                    color = band?.let { Color(it.ink) } ?: StakTextFaint
                                )
                            }
                        }
                        Box(Modifier.height(20.dp).width(cellWidth), contentAlignment = Alignment.Center) {
                            Text(
                                grid.averages[season]?.let { String.format(java.util.Locale.US, "%.1f", it) } ?: "–",
                                fontFamily = SpaceMonoFont, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StakText
                            )
                        }
                    }
                }
            }
        }
    }
}

