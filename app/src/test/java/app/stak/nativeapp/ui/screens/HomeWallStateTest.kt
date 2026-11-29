package app.stak.nativeapp.ui.screens

import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.catalog.ReleaseEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HomeWallStateTest {
    private val day = 86_400_000L
    private val now = 1_800_000_000_000L

    private fun item(
        name: String,
        addedDaysAgo: Int = 40,
        watched: Boolean = false,
        playedDaysAgo: Int = 0,
        height: Int? = 2160,
        year: String? = "2024",
        season: Int? = null
    ) = MediaItem(
        id = name,
        name = name,
        year = year,
        type = if (season != null) "series" else "movie",
        watched = watched,
        addedAt = if (addedDaysAgo >= 0) now - addedDaysAgo * day else 0,
        lastPlayedAt = if (playedDaysAgo > 0) now - playedDaysAgo * day else 0,
        jellyfinVideoHeight = height,
        season = season
    )

    private fun coming(title: String = "Avengers") = ReleaseEvent(
        media = item(title),
        date = LocalDate.of(2026, 12, 18),
        title = title
    )

    @Test fun freshTitlesLeadTheWall() {
        val order = wallOrder(listOf(item("old"), item("fresh", addedDaysAgo = 2), item("older", addedDaysAgo = 60)), now)
        assertEquals("fresh", order.first().name)
    }

    @Test fun unwatchedComesBeforeWatched() {
        val order = wallOrder(listOf(item("watched", watched = true), item("unwatched")), now)
        assertEquals(listOf("unwatched", "watched"), order.map { it.name })
    }

    @Test fun lastPlayedBreaksTiesInsideAGroup() {
        val order = wallOrder(
            listOf(item("recent", playedDaysAgo = 2), item("stale", playedDaysAgo = 9), item("never")),
            now
        )
        assertEquals(listOf("recent", "stale", "never"), order.map { it.name })
    }

    @Test fun orderingIsStableForIdenticalTimestamps() {
        val first = wallOrder(listOf(item("b"), item("a")), now).map { it.name }
        val second = wallOrder(listOf(item("a"), item("b")), now).map { it.name }
        assertEquals(first, second)
    }

    @Test fun anEmptyLibraryIsOneAddTile() {
        val cells = wallCells(emptyList(), null, null, now)
        assertEquals(listOf<WallCell>(WallCell.Add), cells)
    }

    @Test fun theContinueInsertSitsFirst() {
        val cells = wallCells(listOf(item("a")), item("resume"), null, now)
        assertTrue(cells.first() is WallCell.Continue)
    }

    @Test fun theComingBandFollowsTheThirdRow() {
        val items = (1..12).map { item("t$it") }
        val cells = wallCells(items, null, coming(), now)
        val comingIndex = cells.indexOfFirst { it is WallCell.Coming }
        // 9 tiles before the band (three rows of three), the continue insert is absent here.
        assertEquals(9, comingIndex)
    }

    @Test fun aShortLibraryStillGetsTheBandAfterItsLastTile() {
        val cells = wallCells(listOf(item("a"), item("b")), null, coming(), now)
        assertEquals(2, cells.indexOfFirst { it is WallCell.Coming })
    }

    @Test fun withoutAComingEventThereIsNoBand() {
        val cells = wallCells(listOf(item("a")), null, null, now)
        assertTrue(cells.none { it is WallCell.Coming })
    }

    @Test fun theEndRowAlwaysClosesAWallWithItems() {
        val cells = wallCells(listOf(item("a")), null, null, now)
        assertEquals(WallCell.End, cells.last())
    }

    @Test fun theMetaLineIsYearAndOneFact() {
        assertEquals("2024 · 4K", wallMeta(item("a")))
        assertEquals("2024 · S02", wallMeta(item("b", season = 2)))
        assertEquals("4K", wallMeta(item("c", year = null)))
    }

    @Test fun anUnknownHeightProducesNoQualityAndNoStamp() {
        assertNull(wallStamp(item("a", height = null)))
        assertNull(wallQuality(item("a", height = null)))
        assertEquals("1080p", wallQuality(item("a", height = 1080)))
        assertEquals("1080P", wallStamp(item("a", height = 1080)))
    }

    @Test fun theCountLineNeverShowsAZeroPlaceholder() {
        assertEquals("ÜRES KÖNYVTÁR", wallCountLine(0))
        assertEquals("1 CÍM · KÖNYVTÁR", wallCountLine(1))
        assertEquals("24 CÍM · KÖNYVTÁR", wallCountLine(24))
    }

    @Test fun unknownHomeStylesFallBackToTheWall() {
        assertEquals("wall", parseHomeStyle(null))
        assertEquals("wall", parseHomeStyle("something"))
        assertEquals("classic", parseHomeStyle("classic"))
        assertEquals("wall", parseHomeStyle("wall"))
    }

    @Test fun theComingDateBlockSplitsIntoWeekdayDayMonth() {
        val (weekday, dayOfMonth, month) = comingDateParts(LocalDate.of(2026, 12, 18))
        assertEquals("PÉ", weekday)
        assertEquals("18", dayOfMonth)
        assertEquals("DEC", month)
    }
}
