package app.stak.nativeapp.data.tracking
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import app.stak.nativeapp.data.Episode

/**
 * Pure tracking maths. No Compose, no Android: the Overview, the History header
 * and the tests all agree because they come from here.
 *
 * Minutes are derived from the recorded runtime; when a runtime is missing we
 * fall back to a typical length (45 min episode / 100 min movie) and mark the
 * value as estimated so the UI can say so.
 */
data class MonthStats(
    val month: YearMonth,
    val movies: Int = 0,
    val episodes: Int = 0,
    val minutes: Int = 0,
    val estimatedMinutes: Int = 0,
    val activeDays: Int = 0,
    val bestDay: LocalDate? = null,
    val bestDayMinutes: Int = 0,
    val streak: Int = 0,
    val uniqueTitles: Int = 0,
    val bingeDays: Int = 0,
    val topGenres: List<Pair<String, Int>> = emptyList()
) {
    val totalTitles: Int get() = movies + episodes
    val hasData: Boolean get() = totalTitles > 0
}

/** Local calendar day of an entry, or null when it has no timestamp. */
fun entryDay(entry: JournalEntry): LocalDate? = runCatching {
    Instant.ofEpochMilli(entry.watchedAt ?: return null).atZone(ZoneId.systemDefault()).toLocalDate()
}.getOrNull()

/** Runtime in minutes; the second value says whether it was estimated. */
fun entryMinutes(entry: JournalEntry): Pair<Int, Boolean> {
    val raw = entry.media.runtime?.trim().orEmpty()
    val digits = raw.takeWhile { it.isDigit() }
    if (digits.isNotEmpty()) {
        val value = digits.toIntOrNull() ?: 0
        if (value > 0) {
            val minutes = if (raw.contains("h", true) && !raw.contains("min", true)) value * 60 else value
            if (minutes in 1..600) return minutes to false
        }
    }
    return (if (entry.isEpisode) 45 else 100) to true
}

fun monthStats(entries: List<JournalEntry>, month: YearMonth, today: LocalDate): MonthStats {
    val scoped = entries.filter { it.played && entryDay(it)?.let { d -> YearMonth.from(d) == month } == true }
    if (scoped.isEmpty()) return MonthStats(month = month, streak = streak(entries, today))
    val perDay = mutableMapOf<LocalDate, Int>()
    var minutes = 0
    var estimated = 0
    var movies = 0
    var episodes = 0
    val titles = mutableSetOf<String>()
    val perDayCount = mutableMapOf<LocalDate, Int>()
    val genres = mutableMapOf<String, Int>()
    scoped.forEach { entry ->
        val day = entryDay(entry) ?: return@forEach
        val (value, guess) = entryMinutes(entry)
        minutes += value
        if (guess) estimated += value
        perDay[day] = (perDay[day] ?: 0) + value
        perDayCount[day] = (perDayCount[day] ?: 0) + 1
        if (entry.isEpisode) episodes++ else movies++
        entry.media.genres.take(2).forEach { genre -> genres[genre] = (genres[genre] ?: 0) + 1 }
        titles += if (entry.isEpisode) "ep:${entry.media.name}:${entry.media.season}:${entry.media.episode}" else "title:${entry.media.name}"
    }
    val best = perDay.maxByOrNull { it.value }
    return MonthStats(
        month = month,
        movies = movies,
        episodes = episodes,
        minutes = minutes,
        estimatedMinutes = estimated,
        activeDays = perDay.size,
        bestDay = best?.key,
        bestDayMinutes = best?.value ?: 0,
        streak = streak(entries, today),
        uniqueTitles = titles.size,
        bingeDays = perDayCount.count { it.value >= 4 },
        topGenres = genres.entries.sortedByDescending { it.value }.take(2).map { it.key to it.value }
    )
}

/** Consecutive days with a viewing, ending today (or yesterday when today is empty). */
fun streak(entries: List<JournalEntry>, today: LocalDate): Int {
    val days = entries.filter { it.played }.mapNotNull { entryDay(it) }.toSet()
    if (days.isEmpty()) return 0
    var day = if (today in days) today else today.minusDays(1)
    var run = 0
    while (day in days) {
        run++
        day = day.minusDays(1)
    }
    return run
}

/** Total minutes per local day inside a month. */
fun monthDayMinutes(entries: List<JournalEntry>, month: YearMonth): Map<LocalDate, Int> {
    val result = mutableMapOf<LocalDate, Int>()
    entries.filter { it.played }.forEach { entry ->
        val day = entryDay(entry) ?: return@forEach
        if (YearMonth.from(day) != month) return@forEach
        result[day] = (result[day] ?: 0) + entryMinutes(entry).first
    }
    return result
}

/** 0 = none, 1 = under 45 min, 2 = under 2 h, 3 = a long session. */
fun heatLevel(minutes: Int): Int = when {
    minutes <= 0 -> 0
    minutes < 45 -> 1
    minutes < 120 -> 2
    else -> 3
}

/** Minutes per month for the last [count] months ending at [end]. */
fun monthBars(entries: List<JournalEntry>, end: YearMonth, count: Int = 6): List<Pair<YearMonth, Int>> {
    val totals = mutableMapOf<YearMonth, Int>()
    entries.filter { it.played }.forEach { entry ->
        val day = entryDay(entry) ?: return@forEach
        val month = YearMonth.from(day)
        totals[month] = (totals[month] ?: 0) + entryMinutes(entry).first
    }
    return (count - 1 downTo 0).map { offset ->
        val month = end.minusMonths(offset.toLong())
        month to (totals[month] ?: 0)
    }
}

/** Minutes per weekday (Mon..Sun) inside a month. */
fun weekdayDistribution(entries: List<JournalEntry>, month: YearMonth): List<Int> {
    val result = MutableList(7) { 0 }
    monthDayMinutes(entries, month).forEach { (day, minutes) ->
        val index = day.dayOfWeek.value - 1
        result[index] = result[index] + minutes
    }
    return result
}

/** Entries of one day, newest first. */
fun dayEntries(entries: List<JournalEntry>, day: LocalDate): List<JournalEntry> =
    entries.filter { it.played && entryDay(it) == day }.sortedByDescending { it.watchedAt ?: 0L }

/** Entries of one month, newest first. */
fun monthEntries(entries: List<JournalEntry>, month: YearMonth): List<JournalEntry> =
    entries.filter { it.played && entryDay(it)?.let { d -> YearMonth.from(d) == month } == true }
        .sortedByDescending { it.watchedAt ?: 0L }

/** Days that carry more than one viewing of the same title. */
fun rewatchKeys(entries: List<JournalEntry>): Set<String> {
    val seen = mutableMapOf<String, Int>()
    entries.filter { it.played }.forEach { entry ->
        val day = entryDay(entry) ?: return@forEach
        val key = "$day:${if (entry.isEpisode) "ep:${entry.media.name}:${entry.media.season}:${entry.media.episode}" else "title:${entry.media.name}"}"
        seen[key] = (seen[key] ?: 0) + 1
    }
    return seen.filterValues { it > 1 }.keys
}
