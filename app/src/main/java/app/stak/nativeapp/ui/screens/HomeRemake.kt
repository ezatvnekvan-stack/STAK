package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
        Spacer(Modifier.height(10.dp))
        MediaTypeSelector(
            listOf("movie" to "Movies", "series" to "Series"),
            type, onType, Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        if (loading && shown.isEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(4) { ShimmerBox(Modifier.width(120.dp).height(180.dp), corner = 3) }
            }
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                itemsIndexed(shown, key = { _, item -> item.media.mediaKey }) { _, release ->
                    AnticipatedCard(release, release.date == today) { onOpen(release.media) }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun AnticipatedCard(release: UpcomingRelease, isToday: Boolean, onClick: () -> Unit) {
    val media = release.media
    Column(Modifier.width(120.dp)) {
        Box(
            Modifier.width(120.dp).height(180.dp)
                .clip(RoundedCornerShape(3.dp)).background(StakSurface)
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
                Text(
                    date.format(DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)).uppercase(Locale.ENGLISH),
                    Modifier.align(Alignment.TopStart).padding(start = 6.dp, top = 5.dp),
                    fontFamily = SpaceMonoFont, fontSize = 7.5.sp, letterSpacing = .8.sp,
                    color = if (isToday) StakAccentInk else StakText
                )
            }
            Box(Modifier.fillMaxSize().clickable(onClick = onClick))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            media.name, fontFamily = SpaceMonoFont, fontSize = 11.5.sp, lineHeight = 15.sp, color = StakText,
            maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis
        )
        media.year?.let {
            Text(it, fontFamily = SpaceMonoFont, fontSize = 9.5.sp, color = StakTextMuted, maxLines = 1)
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
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            StakSectionHeader("Recently added", Modifier.weight(1f), "See all", onSeeAll)
            Text("JELLYFIN", fontFamily = SpaceMonoFont, fontSize = 8.sp, letterSpacing = .8.sp, color = StakTextMuted)
        }
        Spacer(Modifier.height(12.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(items, key = { it.mediaKey }) { media ->
                Column(Modifier.width(120.dp)) {
                    Box(Modifier.width(120.dp).height(180.dp).clip(RoundedCornerShape(3.dp)).background(StakSurface)) {
                        StakArtwork(media.poster, media.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        Box(Modifier.fillMaxSize().clickable { onOpen(media) })
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        media.name, fontFamily = SpaceMonoFont, fontSize = 11.5.sp, lineHeight = 15.sp,
                        color = StakText, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis
                    )
                    media.year?.let {
                        Text(it, fontFamily = SpaceMonoFont, fontSize = 9.5.sp, color = StakTextMuted, maxLines = 1)
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
