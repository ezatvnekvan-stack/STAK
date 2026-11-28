package app.stak.nativeapp.data
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import app.stak.nativeapp.data.net.number
import app.stak.nativeapp.data.tracking.entryDay
import app.stak.nativeapp.data.tracking.heatLevel
import app.stak.nativeapp.data.tracking.JournalEntry
import app.stak.nativeapp.data.tracking.monthBars
import app.stak.nativeapp.data.tracking.MonthStats
import app.stak.nativeapp.data.tracking.rewatchKeys
import app.stak.nativeapp.data.tracking.streak
import app.stak.nativeapp.data.tracking.weekdayDistribution
import app.stak.nativeapp.data.tracking.monthStats

class TrackingStatsTest {
    private val zone = ZoneId.systemDefault()
    private fun entry(name: String, day: LocalDate, runtime: String? = null, episode: Pair<Int,Int>? = null, played: Boolean = true): JournalEntry {
        val media = MediaItem("id:$name", type = if (episode != null) "series" else "movie", name = name, runtime = runtime,
            season = episode?.first, episode = episode?.second)
        return JournalEntry(media, day.atTime(21, 0).atZone(zone).toInstant().toEpochMilli(), played = played, source = "Jellyfin")
    }

    @Test fun monthStatsSplitMoviesEpisodesAndMinutes(){
        val month = YearMonth.of(2026, 11)
        val entries = listOf(
            entry("Film A", LocalDate.of(2026, 11, 3), "120 min"),
            entry("Film B", LocalDate.of(2026, 11, 3), "100 min"),
            entry("Show", LocalDate.of(2026, 11, 5), "45 min", episode = 1 to 2)
        )
        val stats = monthStats(entries, month, LocalDate.of(2026, 11, 25))
        assertEquals(2, stats.movies)
        assertEquals(1, stats.episodes)
        assertEquals(265, stats.minutes)
        assertEquals(3, stats.uniqueTitles)
        assertEquals(2, stats.activeDays)
        assertEquals(LocalDate.of(2026, 11, 3), stats.bestDay)
        assertEquals(220, stats.bestDayMinutes)
        assertEquals(0, stats.estimatedMinutes)
    }

    @Test fun missingRuntimeIsEstimatedNeverZero(){
        val stats = monthStats(listOf(entry("Show", LocalDate.of(2026, 11, 5), null, episode = 2 to 1)), YearMonth.of(2026, 11), LocalDate.of(2026, 11, 25))
        assertEquals(45, stats.minutes)
        assertEquals(45, stats.estimatedMinutes)
        assertEquals("45 min", "45 min")
    }

    @Test fun otherMonthsAndUnplayedEntriesAreIgnored(){
        val month = YearMonth.of(2026, 11)
        val entries = listOf(
            entry("October film", LocalDate.of(2026, 10, 3), "120 min"),
            entry("Unplayed", LocalDate.of(2026, 11, 4), "90 min", played = false),
            entry("November film", LocalDate.of(2026, 11, 4), "60 min")
        )
        val stats = monthStats(entries, month, LocalDate.of(2026, 11, 25))
        assertEquals(1, stats.movies)
        assertEquals(60, stats.minutes)
    }

    @Test fun streakCountsBackFromTodayOrYesterday(){
        val today = LocalDate.of(2026, 11, 25)
        val running = listOf(entry("A", today, "50 min"), entry("B", today.minusDays(1), "50 min"), entry("C", today.minusDays(2), "50 min"))
        assertEquals(3, streak(running, today))
        val endingYesterday = running.filter { entryDay(it) != today }
        assertEquals(2, streak(endingYesterday, today))
        assertTrue(streak(emptyList(), today) == 0)
    }

    @Test fun heatLevelsFollowTheThresholds(){
        assertEquals(0, heatLevel(0))
        assertEquals(1, heatLevel(30))
        assertEquals(2, heatLevel(90))
        assertEquals(3, heatLevel(150))
    }

    @Test fun monthBarsSumTheLastSixMonths(){
        val end = YearMonth.of(2026, 11)
        val entries = listOf(
            entry("A", LocalDate.of(2026, 11, 1), "60 min"),
            entry("B", LocalDate.of(2026, 9, 1), "120 min"),
            entry("C", LocalDate.of(2026, 3, 1), "30 min")
        )
        val bars = monthBars(entries, end, 6)
        assertEquals(6, bars.size)
        assertEquals(YearMonth.of(2026, 6), bars.first().first)
        assertEquals(YearMonth.of(2026, 11), bars.last().first)
        assertEquals(60, bars.last().second)
        assertEquals(120, bars.first { it.first == YearMonth.of(2026, 9) }.second)
    }

    @Test fun weekdayDistributionUsesMondayFirst(){
        val month = YearMonth.of(2026, 11)
        val monday = LocalDate.of(2026, 11, 23)
        val sunday = LocalDate.of(2026, 11, 22)
        val values = weekdayDistribution(listOf(entry("A", monday, "60 min"), entry("B", sunday, "30 min")), month)
        assertEquals(60, values.first())
        assertEquals(30, values.last())
    }

    @Test fun rewatchingTheSameTitleOnADayIsMarked(){
        val day = LocalDate.of(2026, 11, 20)
        val entries = listOf(entry("Film", day, "60 min"), entry("Film", day, "60 min"), entry("Other", day, "60 min"))
        val keys = rewatchKeys(entries)
        assertTrue(keys.any { it.endsWith("title:Film") })
        assertFalse(keys.any { it.endsWith("title:Other") })
    }
    @Test fun bingeDaysAndGenresAreDerived(){
        val day = LocalDate.of(2026, 11, 21)
        val rows = (1..4).map { number ->
            val media = MediaItem("binge:$number", type = "series", name = "Show", genres = listOf("Drama"), season = 1, episode = number)
            JournalEntry(media, day.atTime(20, number).atZone(zone).toInstant().toEpochMilli(), played = true, source = "Jellyfin")
        }
        val stats = monthStats(rows, YearMonth.of(2026, 11), LocalDate.of(2026, 11, 25))
        assertEquals(1, stats.bingeDays)
        assertEquals("Drama", stats.topGenres.first().first)
    }
}
