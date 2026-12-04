package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.UpcomingRelease
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import app.stak.nativeapp.data.net.text

/** The global release board: Trakt's anticipated list, TMDb dates where known. */
@Composable
internal fun MostAnticipatedRow(
    movies: List<UpcomingRelease>,
    series: List<UpcomingRelease>,
    type: String,
    loading: Boolean,
    today: LocalDate,
    onType: (String) -> Unit,
    onSeeAll: () -> Unit,
    onOpen: (MediaItem) -> Unit
) {
    val shown = if (type == "series") series else movies
    if (!loading && shown.isEmpty()) return
    Column(Modifier.fillMaxWidth()) {
        StakSectionHeader("Most anticipated", actionLabel = "See all", onAction = onSeeAll)
        Spacer(Modifier.height(12.dp))
        StakSegments(
            listOf("movie" to "MOVIES", "series" to "SERIES"),
            type, onType, Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        if (loading && shown.isEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(4) { ShimmerBox(Modifier.width(120.dp).height(180.dp), corner = 3) }
            }
        } else {
            key(type) {
                val railState = rememberRailState()
                LazyRow(
                    state = railState,
                    flingBehavior = rememberRailFling(railState),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(shown, key = { _, item -> item.media.mediaKey }) { _, release ->
                        AnticipatedCard(release, release.date == today) { onOpen(release.media) }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnticipatedCard(release: UpcomingRelease, isToday: Boolean, onClick: () -> Unit) {
    val media = release.media
    Column(Modifier.width(120.dp)) {
        Box(
            Modifier.width(120.dp).height(180.dp)
                .clip(RoundedCornerShape(3.dp)).background(StakSurface)
                .border(1.dp, Color.White.copy(alpha = .10f), RoundedCornerShape(3.dp))
        ) {
            StakArtwork(media.poster, media.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(
                Modifier.matchParentSize().background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = .42f), Color.Transparent, Color.Black.copy(alpha = .70f))
                    )
                )
            )
            release.date?.let { date ->
                // Same corner tab as the ranked posters, so the date reads as a stamp.
                Box(Modifier.align(Alignment.TopStart).padding(7.dp)
                    .clip(RoundedCornerShape(3.dp)).background(Color.Black.copy(alpha = .60f))
                    .border(1.dp, Color.White.copy(alpha = .22f), RoundedCornerShape(3.dp))
                    .padding(horizontal = 5.dp, vertical = 2.dp)) {
                    Text(
                        date.format(DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)).uppercase(Locale.ENGLISH),
                        fontFamily = TextFont, fontSize = 7.5.sp, letterSpacing = .8.sp,
                        color = if (isToday) StakAccentInk else StakText
                    )
                }
            }
            Box(Modifier.fillMaxSize().clickable(onClick = onClick))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            media.name, fontFamily = TextFont, fontSize = 11.sp, lineHeight = 15.sp, color = StakText,
            maxLines = 2, overflow = TextOverflow.Ellipsis
        )
        media.year?.let {
            Text(it, fontFamily = TextFont, fontSize = 9.sp, color = StakTextMuted, maxLines = 1)
        }
    }
}

/** Jellyfin's newest library arrivals, straight from the library list. */
@Composable
internal fun RecentlyAddedRow(
    items: List<MediaItem>,
    onOpen: (MediaItem) -> Unit,
    onSeeAll: () -> Unit
) {
    if (items.isEmpty()) return
    Column(Modifier.fillMaxWidth()) {
        StakSectionHeader(
            "Recently added",
            subtitle = "Jellyfin",
            actionLabel = "See all",
            onAction = onSeeAll
        )
        Spacer(Modifier.height(12.dp))
        val railState = rememberRailState()
        LazyRow(
            state = railState,
            flingBehavior = rememberRailFling(railState),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(items, key = { it.mediaKey }) { media ->
                Column(Modifier.width(120.dp)) {
                    Box(Modifier.width(120.dp).height(180.dp).clip(RoundedCornerShape(3.dp)).background(StakSurface)) {
                        StakArtwork(media.poster, media.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        Box(Modifier.fillMaxSize().clickable { onOpen(media) })
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        media.name, fontFamily = TextFont, fontSize = 11.5.sp, lineHeight = 15.sp,
                        color = StakText, maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                    media.year?.let {
                        Text(it, fontFamily = TextFont, fontSize = 9.5.sp, color = StakTextMuted, maxLines = 1)
                    }
                }
            }
        }
    }
}
