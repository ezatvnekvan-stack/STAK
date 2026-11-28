package app.stak.nativeapp.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.*
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.net.text
import app.stak.nativeapp.data.settings.summary
import app.stak.nativeapp.data.tracking.dayEntries
import app.stak.nativeapp.data.tracking.entryDay
import app.stak.nativeapp.data.tracking.entryMinutes
import app.stak.nativeapp.data.tracking.heatLevel
import app.stak.nativeapp.data.tracking.JournalEntry
import app.stak.nativeapp.data.tracking.monthBars
import app.stak.nativeapp.data.tracking.monthDayMinutes
import app.stak.nativeapp.data.tracking.monthEntries
import app.stak.nativeapp.data.tracking.MonthStats
import app.stak.nativeapp.data.Episode
import app.stak.nativeapp.data.tracking.monthStats

/**
 * Tracking overview, month by month. The month is the unit: four numbers, a
 * Github-style heatmap, six monthly bars, and the chosen day's entries below.
 * Everything here is interactive; every value comes from `TrackingStats`.
 */
@Composable internal fun TrackingOverview(
    entries: List<JournalEntry>,
    today: LocalDate,
    month: YearMonth,
    onMonth: (YearMonth) -> Unit,
    selectedDay: LocalDate?,
    onSelectDay: (LocalDate?) -> Unit,
    onOpenTitle: (MediaItem) -> Unit,
    onHistory: () -> Unit,
    onConnect: (() -> Unit)?,
    hasJellyfin: Boolean
) {
    val stats = remember(entries, month, today) { monthStats(entries, month, today) }
    val previous = remember(entries, month) { monthStats(entries, month.minusMonths(1), today) }
    val dayMinutes = remember(entries, month) { monthDayMinutes(entries, month) }
    val bars = remember(entries, month) { monthBars(entries, month, 6) }
    var sheetDay by remember { mutableStateOf<LocalDate?>(null) }

    Column(Modifier.fillMaxWidth()) {
        MonthHeader(month, onMonth, today)
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(RoundedCornerShape(11.dp))
                .border(1.dp, Color.White.copy(alpha = .10f), RoundedCornerShape(11.dp))
        ) {
            StatCell(stats.movies.toString(), "MOVIES", Modifier.weight(1f))
            StatDivider()
            StatCell(stats.episodes.toString(), "EPISODES", Modifier.weight(1f))
            StatDivider()
            TimeStatCell(stats.minutes, Modifier.weight(1f))
            StatDivider()
            StatCell(stats.activeDays.toString(), "ACTIVE DAYS", Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        DeltaLine(stats, previous)
        InsightLine(stats)
        Spacer(Modifier.height(16.dp))
        Heatmap(month, dayMinutes, selectedDay, today, onSelectDay) { day -> sheetDay = day }
        Spacer(Modifier.height(16.dp))
        MonthBars(bars, month, onMonth)
        Spacer(Modifier.height(18.dp))

        val listDay = selectedDay
        val listEntries = remember(entries, month, listDay) {
            if (listDay != null) dayEntries(entries, listDay) else monthEntries(entries, month).take(6)
        }
        SectionRow(if (listDay != null) dayTitle(listDay) else "RECENT") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (listDay != null) Text("CLEAR", fontFamily = SpaceMonoFont, fontSize = 9.sp, letterSpacing = .8.sp, color = StakTextMuted, modifier = Modifier.clickable { onSelectDay(null) })
                Text("VIEW ALL", fontFamily = SpaceMonoFont, fontSize = 9.sp, letterSpacing = .8.sp, color = StakTextMuted, modifier = Modifier.clickable { onHistory() })
            }
        }
        if (listEntries.isEmpty()) {
            Text(
                if (listDay != null) "Nothing watched on this day." else "No viewings in ${month.month.name.lowercase(Locale.ENGLISH).replaceFirstChar { it.uppercase() }}.",
                fontFamily = SpaceMonoFont, fontSize = 11.5.sp, color = StakTextSoft, modifier = Modifier.padding(top = 8.dp)
            )
            if (!hasJellyfin && onConnect != null) StakButton("Connect Jellyfin", onConnect, compact = true, modifier = Modifier.padding(top = 8.dp))
        } else {
            listEntries.forEach { entry -> RecentRow(entry, today) { onOpenTitle(entry.media) } }
        }
        Spacer(Modifier.height(8.dp))
    }
    sheetDay?.let { day -> DaySummary(day, entries, today, onOpenTitle) { sheetDay = null } }
}

/** A second, quieter insight line: binge days and the month's dominant genre. */
@Composable private fun InsightLine(stats: MonthStats) {
    val parts = buildList {
        if (stats.bingeDays > 0) add("${stats.bingeDays} ${if (stats.bingeDays == 1) "binge day" else "binge days"}")
        stats.topGenres.firstOrNull()?.let { (genre, _) -> add("mainly $genre") }
    }
    if (parts.isEmpty()) return
    Text(
        parts.joinToString(" · "),
        fontFamily = SpaceMonoFont, fontSize = 9.sp, letterSpacing = .8.sp, color = StakTextMuted,
        modifier = Modifier.padding(top = 4.dp)
    )
}

/** Long-press on a day opens this: what was watched and for how long. */
@Composable private fun DaySummary(day: LocalDate, entries: List<JournalEntry>, today: LocalDate, onOpenTitle: (MediaItem) -> Unit, onDismiss: () -> Unit) {
    val rows = remember(entries, day) { dayEntries(entries, day) }
    val minutes = rows.sumOf { entryMinutes(it).first }
    PopupCard(onDismiss = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(dayTitle(day), fontFamily = DotoFont, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = StakText)
                    Text(
                        "${rows.size} ${if (rows.size == 1) "entry" else "entries"} · ${formatMinutes(minutes)}",
                        fontFamily = SpaceMonoFont, fontSize = 9.5.sp, letterSpacing = .6.sp, color = StakTextMuted
                    )
                }
                StakIconButton(onDismiss) { Icon(Lucide.X, "Close day summary", tint = Color.White, modifier = Modifier.size(18.dp)) }
            }
            if (rows.isEmpty()) {
                Text("Nothing watched on this day.", fontFamily = SpaceMonoFont, fontSize = 11.5.sp, color = StakTextSoft)
            } else {
                rows.forEach { entry ->
                    val code = if (entry.isEpisode) "S${entry.media.season}E${entry.media.episode} · " else ""
                    Row(
                        Modifier.fillMaxWidth().clickable { onDismiss(); onOpenTitle(entry.media) }.padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LibraryArtwork(entry.media.poster, entry.media.name, Modifier.width(22.dp).height(30.dp))
                        Column(Modifier.weight(1f)) {
                            Text(entry.media.name, fontFamily = SpaceMonoFont, fontSize = 11.sp, color = StakText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("$code${entryMinutes(entry).first} min", fontFamily = SpaceMonoFont, fontSize = 9.sp, color = StakTextMuted)
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun MonthHeader(month: YearMonth, onMonth: (YearMonth) -> Unit, today: LocalDate) {
    val formatter = remember { DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH) }
    val reduced = LocalReducedMotion.current
    var direction by remember { mutableStateOf(1) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("‹", fontFamily = SpaceMonoFont, fontSize = 18.sp, color = StakTextMuted,
            modifier = Modifier.clickable { direction = -1; onMonth(month.minusMonths(1)) }.padding(horizontal = 10.dp, vertical = 2.dp))
        AnimatedContent(
            targetState = month,
            transitionSpec = {
                if (reduced) fadeIn() togetherWith fadeOut()
                else (slideInHorizontally { it / 4 * direction } + fadeIn()) togetherWith (slideOutHorizontally { -it / 4 * direction } + fadeOut())
            },
            modifier = Modifier.weight(1f),
            label = "month-title"
        ) { value ->
            Text(
                value.format(formatter).uppercase(Locale.ENGLISH),
                fontFamily = DotoFont, fontWeight = FontWeight.Bold, fontSize = 17.sp, letterSpacing = 1.sp, color = StakText
            )
        }
        Text("›", fontFamily = SpaceMonoFont, fontSize = 18.sp, color = StakTextMuted,
            modifier = Modifier.clickable { direction = 1; onMonth(month.plusMonths(1)) }.padding(horizontal = 10.dp, vertical = 2.dp))
        Text(TODAY_LABEL, fontFamily = SpaceMonoFont, fontSize = 8.sp, letterSpacing = 1.sp, color = StakAccent,
            modifier = Modifier.clickable { onMonth(YearMonth.from(today)) }.padding(8.dp))
    }
}

private const val TODAY_LABEL = "TODAY"

@Composable private fun StatCell(value: String, label: String, modifier: Modifier = Modifier, accent: Boolean = false) {
    Column(modifier.padding(horizontal = 10.dp, vertical = 11.dp)) {
        Text(value, fontFamily = DotoFont, fontWeight = FontWeight.Bold, fontSize = 19.sp, letterSpacing = .4.sp,
            color = if (accent) StakAccent else StakText, maxLines = 1)
        Text(label, fontFamily = SpaceMonoFont, fontSize = 7.5.sp, letterSpacing = .9.sp, color = StakTextMuted, maxLines = 1)
    }
}

@Composable private fun TimeStatCell(minutes: Int, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 10.dp, vertical = 11.dp)) {
        val reduced = LocalReducedMotion.current
        var started by remember { mutableStateOf(false) }
        val value by animateFloatAsState(
            targetValue = if (started) minutes.toFloat() else 0f,
            animationSpec = if (reduced) snap() else tween(700, easing = FastOutSlowInEasing),
            label = "count-up-time"
        )
        LaunchedEffect(minutes) { started = true }
        Text(formatMinutes(value.roundToInt()), fontFamily = DotoFont, fontWeight = FontWeight.Bold, fontSize = 19.sp, letterSpacing = .4.sp, color = StakText, maxLines = 1)
        Text("WATCHED", fontFamily = SpaceMonoFont, fontSize = 7.5.sp, letterSpacing = .9.sp, color = StakTextMuted, maxLines = 1)
    }
}

@Composable private fun StatDivider() {
    Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 10.dp).background(Color.White.copy(alpha = .10f)))
}

@Composable private fun DeltaLine(stats: MonthStats, previous: MonthStats) {
    val delta = stats.minutes - previous.minutes
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (delta != 0) {
            Text(
                if (delta > 0) "+${formatMinutes(delta)}" else "-${formatMinutes(-delta)}",
                fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 9.sp,
                color = if (delta > 0) StakAccent else StakTextSoft
            )
            Text("vs ${previous.month.month.name.lowercase(Locale.ENGLISH).replaceFirstChar { it.uppercase() }}", fontFamily = SpaceMonoFont, fontSize = 9.sp, color = StakTextMuted)
        } else {
            Text("No change vs last month", fontFamily = SpaceMonoFont, fontSize = 9.sp, color = StakTextMuted)
        }
        if (stats.bestDay != null) {
            Text("·", fontFamily = SpaceMonoFont, fontSize = 9.sp, color = StakTextFaint)
            Text("best day ${formatMinutes(stats.bestDayMinutes)}", fontFamily = SpaceMonoFont, fontSize = 9.sp, color = StakTextMuted)
        }
        if (stats.estimatedMinutes > 0) {
            Text("·", fontFamily = SpaceMonoFont, fontSize = 9.sp, color = StakTextFaint)
            Text("${formatMinutes(stats.estimatedMinutes)} estimated", fontFamily = SpaceMonoFont, fontSize = 9.sp, color = StakTextFaint)
        }
    }
}

/** Compact month grid: numbers always visible, heat as the background. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable private fun Heatmap(
    month: YearMonth,
    dayMinutes: Map<LocalDate, Int>,
    selectedDay: LocalDate?,
    today: LocalDate,
    onSelectDay: (LocalDate?) -> Unit,
    onLongPress: (LocalDate) -> Unit
) {
    val reduced = LocalReducedMotion.current
    val first = month.atDay(1)
    val leading = first.dayOfWeek.value - 1
    val length = month.lengthOfMonth()
    val cells = remember(month) {
        buildList<LocalDate?> {
            repeat(leading) { add(null) }
            (1..length).forEach { add(month.atDay(it)) }
            while (size % 7 != 0) add(null)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach { label ->
                Text(
                    label, Modifier.weight(1f),
                    fontFamily = SpaceMonoFont, fontSize = 8.5.sp, letterSpacing = .4.sp,
                    color = StakTextMuted, textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
        cells.chunked(7).forEachIndexed { rowIndex, week ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                week.forEachIndexed { columnIndex, day ->
                    val index = rowIndex * 7 + columnIndex
                    val appear = remember(month) { Animatable(if (reduced) 1f else 0f) }
                    LaunchedEffect(month, reduced) {
                        if (!reduced) { delay(index * 6L); appear.animateTo(1f, tween(180)) }
                    }
                    val minutes = day?.let { dayMinutes[it] ?: 0 } ?: 0
                    val level = heatLevel(minutes)
                    val selected = day != null && day == selectedDay
                    val isToday = day == today
                    val numberColor = when {
                        selected -> Color.White
                        isToday -> StakAccent
                        day != null -> StakText
                        else -> Color.Transparent
                    }
                    Box(
                        Modifier.weight(1f).height(24.dp)
                            .graphicsLayer { alpha = appear.value }
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (selected) StakAccent else Color.Transparent)
                            .then(if (isToday && !selected) Modifier.border(1.dp, StakAccent, RoundedCornerShape(2.dp)) else Modifier)
                            .then(if (day != null) Modifier.combinedClickable(
                                onClick = { if (selectedDay == day) onSelectDay(null) else onSelectDay(day) },
                                onLongClick = { onLongPress(day) }
                            ) else Modifier),
                        contentAlignment = Alignment.Center
                    ) {
                        if (day != null) Text(
                            "${day.dayOfMonth}",
                            fontFamily = SpaceMonoFont, fontSize = 9.sp, letterSpacing = 0.sp,
                            color = numberColor, maxLines = 1
                        )
                        if (!selected && level > 0) Box(
                            Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp)
                                .width(when (level) { 1 -> 8.dp; 2 -> 11.dp; else -> 14.dp }).height(2.dp)
                                .clip(RoundedCornerShape(1.dp))
                                .background(
                                    StakText.copy(alpha = when (level) {
                                        1 -> .4f
                                        2 -> .65f
                                        else -> 1f
                                    })
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable private fun MonthBars(bars: List<Pair<YearMonth, Int>>, selected: YearMonth, onMonth: (YearMonth) -> Unit) {
    val max = bars.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
    val reduced = LocalReducedMotion.current
    Row(Modifier.fillMaxWidth().height(46.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        bars.forEach { (month, minutes) ->
            val target = (minutes.toFloat() / max).coerceIn(0f, 1f)
            val grow by animateFloatAsState(if (reduced) target else target, tween(500, easing = FastOutSlowInEasing), label = "bar-$month")
            val on = month == selected
            Column(
                Modifier.weight(1f).fillMaxHeight().clickable { onMonth(month) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                Box(
                    Modifier.width(8.dp).fillMaxHeight(.86f * grow.coerceAtLeast(.04f))
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (on) StakAccent else StakText.copy(alpha = .35f))
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    month.month.name.take(3).uppercase(Locale.ENGLISH),
                    fontFamily = SpaceMonoFont, fontSize = 7.sp, letterSpacing = .6.sp,
                    color = if (on) StakText else StakTextFaint
                )
            }
        }
    }
}

@Composable private fun SectionRow(title: String, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontFamily = SpaceMonoFont, fontSize = 9.5.sp, letterSpacing = 1.2.sp, color = StakTextMuted)
        Spacer(Modifier.weight(1f))
        trailing()
    }
}

@Composable private fun RecentRow(entry: JournalEntry, today: LocalDate, onOpen: () -> Unit) {
    val day = entryDay(entry)
    val dayLabel = when (day) {
        today -> "TODAY"
        today.minusDays(1) -> "YESTERDAY"
        else -> day?.format(DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH))?.uppercase(Locale.ENGLISH) ?: ""
    }
    val code = if (entry.isEpisode) "S${entry.media.season}E${entry.media.episode} · " else ""
    val minutes = entryMinutes(entry).first
    Row(
        Modifier.fillMaxWidth().heightIn(min = 46.dp).clickable(onClick = onOpen).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        LibraryArtwork(entry.media.poster, entry.media.name, Modifier.width(26.dp).height(36.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(entry.media.name, fontFamily = SpaceMonoFont, fontSize = 11.5.sp, color = StakText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("$code$minutes min · $dayLabel", fontFamily = SpaceMonoFont, fontSize = 9.sp, color = if (day == today) StakAccent else StakTextMuted, maxLines = 1)
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .06f)))
}

private fun dayTitle(day: LocalDate): String =
    day.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)).uppercase(Locale.ENGLISH)

internal fun formatMinutes(total: Int): String {
    if (total <= 0) return "0m"
    val hours = total / 60
    val minutes = total % 60
    return if (hours > 0) "${hours}h${minutes.toString().padStart(2, '0')}" else "${minutes}m"
}
