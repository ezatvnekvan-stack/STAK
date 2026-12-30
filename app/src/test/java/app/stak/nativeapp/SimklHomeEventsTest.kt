package app.stak.nativeapp

import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.autoAddSimklIds
import app.stak.nativeapp.data.followingMedia
import app.stak.nativeapp.data.followingSimklEvents
import app.stak.nativeapp.data.rules.WatchRuleModel
import app.stak.nativeapp.data.simkl.SimklCalendarEntry
import app.stak.nativeapp.data.simkl.SimklIds
import app.stak.nativeapp.data.simkl.SimklItem
import app.stak.nativeapp.data.simkl.SimklKind
import app.stak.nativeapp.ui.screens.comingItems
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class SimklHomeEventsTest {
    private val today = LocalDate.of(2027, 1, 1)

    private fun rule(
        id: String,
        kind: String = "series",
        imdb: String? = null,
        tmdb: String? = null,
        name: String = "Show",
        enabled: Boolean = true,
        pendingAction: String? = null,
    ) = WatchRuleModel(
        ruleId = id, kind = kind, seriesImdb = imdb, seriesTmdb = tmdb, seriesName = name,
        enabled = enabled, pendingAction = pendingAction,
    )

    private fun item(
        id: Long,
        kind: SimklKind = SimklKind.TV,
        imdb: String? = null,
        tmdb: String? = null,
        status: String = "watching",
        title: String = "Show",
    ) = SimklItem(
        simklId = id, kind = kind, title = title, status = status,
        ids = SimklIds(simkl = id, imdb = imdb, tmdb = tmdb),
    )

    private fun entry(
        id: Long,
        date: LocalDate,
        kind: SimklKind = SimklKind.TV,
        season: Int? = 1,
        episode: Int? = 2,
        title: String = "Dirt",
    ) = SimklCalendarEntry(
        simklId = id, kind = kind,
        dateMillis = date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
        hasTime = true, season = season, episode = episode, episodeTitle = title,
        showTitle = "Sharp Objects", posterUrl = "poster", finaleType = null,
    )

    @Test fun autoAddSimklIdsMatchActiveRulesByImdbAndTmdbOnly() {
        val rules = listOf(
            rule("s1", imdb = "tt2649356", name = "Sharp Objects"),
            rule("m1", kind = "movie", tmdb = "123", name = "Movie"),
            rule("off", imdb = "tt9999999", name = "Off", enabled = false),
            rule("pending", imdb = "tt8888888", name = "Pending", pendingAction = "off"),
        )
        val items = listOf(
            item(10, SimklKind.TV, imdb = "tt2649356"),
            item(20, SimklKind.MOVIE, tmdb = "123"),
            item(30, SimklKind.TV, imdb = "tt9999999"),
            item(40, SimklKind.TV, imdb = "tt8888888"),
            item(50, SimklKind.TV, imdb = "tt7777777"),
        )
        assertEquals(setOf(10L, 20L), autoAddSimklIds(rules, items))
    }

    @Test fun simklCalendarEventsUseAutoAddIdentityAndKeepTheDate() {
        val rules = listOf(rule("s1", imdb = "tt2649356", name = "Sharp Objects"))
        val items = listOf(item(10, imdb = "tt2649356", title = "Sharp Objects"))
        val entries = listOf(
            entry(10, today.plusDays(9), episode = 2, title = "Dirt"),
            entry(50, today.plusDays(5), title = "Not Auto-add"),
            entry(10, today.minusDays(1), episode = 1, title = "Old"),
        )
        val events = followingSimklEvents(entries, items, rules, today)
        assertEquals(1, events.size)
        val event = events.single()
        assertEquals("tt2649356", event.media.mediaKey)
        assertEquals("series", event.media.type)
        assertEquals(today.plusDays(9), event.date)
        assertEquals(1, event.season)
        assertEquals(2, event.episode)
        assertEquals("Dirt", event.title)
        assertEquals("poster", event.artwork)
    }

    @Test fun comingUpListsOnlyAutoAddTitlesAndShowsRealDatesInsteadOfTba() {
        val rules = listOf(
            rule("s1", imdb = "tt2649356", name = "Sharp Objects"),
            rule("s2", imdb = "tt1111111", name = "No Date Show"),
        )
        val items = listOf(
            item(10, imdb = "tt2649356", title = "Sharp Objects"),
            item(50, imdb = "tt5555555", title = "Simkl Only Show"),
        )
        val entries = listOf(entry(10, today.plusDays(9), episode = 2, title = "Dirt"))
        val titles = followingMedia(rules)
        val events = followingSimklEvents(entries, items, rules, today)
        val rows = comingItems(titles, events)
        assertEquals(listOf("Sharp Objects", "No Date Show"), rows.map { it.media.name })
        assertEquals(today.plusDays(9), rows[0].date)
        assertEquals("tt2649356", rows[0].event?.media?.mediaKey)
        assertNull(rows[1].date)
        assertTrue(rows.none { it.media.name == "Simkl Only Show" })
    }

    @Test fun movieRuleAndSpecialsFollowTheExistingWindowRules() {
        val rules = listOf(
            rule("m", kind = "movie", imdb = "tt1", name = "Movie"),
            rule("s", imdb = "tt2", name = "Show"),
        )
        val items = listOf(
            item(1, SimklKind.MOVIE, imdb = "tt1", title = "Movie"),
            item(2, SimklKind.TV, imdb = "tt2", title = "Show"),
        )
        val entries = listOf(
            entry(1, today.plusDays(3), kind = SimklKind.MOVIE, season = null, episode = null, title = "Movie"),
            entry(2, today.plusDays(4), season = 0, episode = 1, title = "Special"),
            entry(2, today.plusYears(4), season = 1, episode = 1, title = "Too Far"),
        )
        val events = followingSimklEvents(entries, items, rules, today)
        assertEquals(listOf("Movie"), events.map { it.media.name })
        assertEquals("movie", events.single().media.type)
    }

    @Test fun duplicateWatchedStatusIsHiddenOnlyInSimklMode() {
        assertEquals(false, app.stak.nativeapp.ui.screens.showMovieProgressBlock(true, true))
        assertEquals(true, app.stak.nativeapp.ui.screens.showMovieProgressBlock(true, false))
        assertEquals(true, app.stak.nativeapp.ui.screens.showMovieProgressBlock(false, true))
    }
}
