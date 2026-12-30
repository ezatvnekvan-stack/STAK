package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.catalog.CinematicArtwork
import app.stak.nativeapp.data.catalog.ReleaseEvent
import app.stak.nativeapp.ui.components.StakArtwork
import app.stak.nativeapp.ui.components.TintedStakArtwork
import app.stak.nativeapp.ui.components.StakSectionHeader
import app.stak.nativeapp.ui.theme.DisplayFont
import app.stak.nativeapp.ui.theme.TextFont
import app.stak.nativeapp.ui.theme.StakAccent
import app.stak.nativeapp.ui.theme.StakSurface
import app.stak.nativeapp.ui.theme.StakText
import app.stak.nativeapp.ui.theme.StakTextMuted
import app.stak.nativeapp.ui.theme.StakTextSoft
import coil.compose.AsyncImage
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val stillWidth = 180.dp
private val stillHeight = 101.dp

/**
 * Coming Up is a month-grouped programme: the release date lives on a spine in the left margin, the
 * titled 16:9 still sits in the middle of the row, and its title and code sit underneath it. The
 * date never sits on the artwork. Every Auto-add title has a row (undated rows go to a TBA group),
 * so the Home set matches the Auto-add set.
 */
@Composable
internal fun ComingUpShelf(
    titles: List<MediaItem>,
    events: List<ReleaseEvent>,
    today: LocalDate,
    loading: Boolean,
    error: String?,
    retry: () -> Unit,
    onOpen: (MediaItem) -> Unit
) {
    val items = remember(titles, events) { comingItems(titles, events) }
    if (items.isEmpty()) return
    // A failed calendar fetch is not an error while the Auto-add titles are still listed: those
    // rows are simply TBA. Only a shelf with no date at all offers the quiet RETRY in the header.
    val retryFromHeader = error != null && !loading && items.all { it.date == null }
    val groups = remember(items) { items.groupBy { it.date?.let(YearMonth::from) } }
    val nextKey = remember(items) { items.firstOrNull { it.date != null }?.media?.mediaKey }
    Column(Modifier.fillMaxWidth().testTag("coming-up-programme")) {
        StakSectionHeader(
            "Coming up",
            subtitle = "Auto-add · ${items.size} ${if (items.size == 1) "release" else "releases"}",
            actionLabel = if (retryFromHeader) "RETRY" else null,
            onAction = if (retryFromHeader) retry else null
        )
        Spacer(Modifier.height(2.dp))
        groups.forEach { (month, group) ->
            MonthHeader(month)
            group.forEach { item ->
                ComingRow(item, today, item.media.mediaKey == nextKey, onOpen)
            }
        }
    }
}

@Composable
private fun MonthHeader(month: YearMonth?) {
    Text(
        (month?.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)) ?: "TBA")
            .uppercase(Locale.ENGLISH),
        fontFamily = TextFont, fontSize = 9.5.sp, lineHeight = 13.sp, letterSpacing = 1.7.sp,
        color = StakTextSoft,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp)
    )
    Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .08f)))
}

@Composable
private fun ComingRow(item: ComingItem, today: LocalDate, isNext: Boolean, onOpen: (MediaItem) -> Unit) {
    val date = item.date
    val isToday = date == today
    val spokenDate = date?.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH)) ?: "date TBA"
    val timing = comingWhen(date, today)
    val description = buildString {
        append("Coming up ").append(item.media.name).append(", ").append(spokenDate)
        append(", ").append(comingLabel(item)).append(", ").append(comingSpec(item))
        timing?.let { append(", ").append(it.lowercase(Locale.ENGLISH)) }
    }
    Box(
        Modifier.fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = description }
            .clickable { onOpen(item.media) }
            .padding(vertical = 6.dp)
    ) {
        Row(Modifier.align(Alignment.TopStart), verticalAlignment = Alignment.CenterVertically) {
            ComingDate(date, isToday)
            Spacer(Modifier.width(9.dp))
            ComingSpine(isNext)
        }
        Column(
            Modifier.align(Alignment.Center).width(stillWidth),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ComingThumb(item)
            Spacer(Modifier.height(5.dp))
            // One line keeps the shelf low: the title carries the weight and the code follows as a
            // quieter span. The countdown stays in the accessibility description only — the date
            // already sits on the left and the full line no longer fits 180 dp.
            Text(
                buildAnnotatedString {
                    append(item.media.name)
                    withStyle(SpanStyle(color = StakTextMuted, fontSize = 8.sp)) {
                        append(" · ")
                        append(comingSpec(item))
                    }
                },
                fontFamily = TextFont, fontSize = 9.5.sp, lineHeight = 13.sp,
                color = StakText, textAlign = TextAlign.Center,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Whole days until the release, in the shelf's own words. */
private fun comingWhen(date: LocalDate?, today: LocalDate): String? {
    if (date == null) return null
    val days = java.time.temporal.ChronoUnit.DAYS.between(today, date)
    return when {
        days < 0 -> null
        days == 0L -> "TODAY"
        days == 1L -> "TOMORROW"
        else -> "IN $days DAYS"
    }
}

@Composable
private fun ComingDate(date: LocalDate?, isToday: Boolean) {
    Column(Modifier.width(46.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (date == null) {
            Text(
                "TBA",
                fontFamily = TextFont, fontSize = 7.sp, letterSpacing = 1.1.sp,
                color = StakTextMuted
            )
        } else {
            Text(
                if (isToday) "TODAY" else date.format(DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)).uppercase(Locale.ENGLISH),
                fontFamily = TextFont, fontSize = 6.5.sp, lineHeight = 8.sp, letterSpacing = 1.1.sp,
                color = if (isToday) StakAccent else StakTextMuted, maxLines = 1
            )
            Text(
                date.dayOfMonth.toString(),
                fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold,
                fontSize = 22.sp, lineHeight = 20.sp, color = StakText
            )
            Text(
                date.format(DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)).uppercase(Locale.ENGLISH),
                fontFamily = TextFont, fontSize = 6.5.sp, lineHeight = 8.sp, letterSpacing = 1.1.sp,
                color = StakTextMuted, maxLines = 1
            )
        }
    }
}

@Composable
private fun ComingSpine(isNext: Boolean) {
    Box(Modifier.width(9.dp).height(stillHeight), contentAlignment = Alignment.Center) {
        Box(Modifier.width(1.dp).fillMaxHeight().background(Color.White.copy(alpha = .13f)))
        Box(
            Modifier.size(6.dp).clip(CircleShape)
                .background(if (isNext) StakAccent else Color.White.copy(alpha = .30f))
        )
    }
}

@Composable
private fun ComingThumb(item: ComingItem) {
    val media = item.media
    val logo = app.stak.nativeapp.data.artwork.artworkLogo(media.mediaKey, CinematicArtwork.metahubLogo(media.imdbId))
    var failed by remember(logo) { mutableStateOf(false) }
    Box(
        Modifier.width(stillWidth).height(stillHeight)
            .clip(RoundedCornerShape(3.dp)).background(StakSurface)
            .border(1.dp, Color.White.copy(alpha = .10f), RoundedCornerShape(3.dp))
    ) {
        TintedStakArtwork(
            CinematicArtwork.original(item.event?.artwork ?: media.background ?: media.poster),
            null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
            fallbackModel = CinematicArtwork.original(media.poster)
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    .42f to Color.Transparent,
                    1f to Color.Black.copy(alpha = .74f)
                )
            )
        )
        if (logo != null && !failed) {
            AsyncImage(
                CinematicArtwork.original(logo), null,
                Modifier.align(Alignment.BottomStart).padding(8.dp)
                    .fillMaxWidth(.70f).height(24.dp)
                    .testTag("coming-logo"),
                contentScale = ContentScale.Fit,
                alignment = Alignment.BottomStart,
                onError = { failed = true }
            )
        } else {
            Text(
                media.name.uppercase(),
                Modifier.align(Alignment.BottomStart).padding(8.dp).fillMaxWidth(.9f),
                fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold,
                fontSize = 9.sp, lineHeight = 11.sp, letterSpacing = .3.sp, color = Color.White,
                maxLines = 2, overflow = TextOverflow.Ellipsis
            )
        }
    }
}
