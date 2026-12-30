package app.stak.nativeapp

import app.stak.nativeapp.data.simkl.SimklKind
import app.stak.nativeapp.data.simkl.SimklParser
import app.stak.nativeapp.data.simkl.SimklPlan
import app.stak.nativeapp.data.simkl.parseSimklCalendar
import app.stak.nativeapp.data.simkl.simklActivityChanges
import app.stak.nativeapp.data.simkl.toReleaseEvent
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SimklParserTest {
    private fun obj(raw: String) = JsonParser.parseString(raw).asJsonObject

    @Test fun parsesSettingsAndPlan() {
        val profile = SimklParser.parseSettings(obj("""
            {"user":{"name":"jane","avatar":"https://simkl.in/avatar.jpg"},
             "account":{"id":12345,"timezone":"Europe/Budapest","type":"pro","anime_title_language":"en"},
             "preferences":{"hide_anime":true,"spoilers":{"hide_episode_images":true}}}
        """.trimIndent()), 1000L)
        assertEquals(12345L, profile.userId)
        assertEquals("jane", profile.name)
        assertEquals(SimklPlan.PRO, profile.plan)
        assertEquals("Europe/Budapest", profile.timezone)
        assertTrue(profile.hideAnime)
        assertTrue(profile.plan.supportsRewatch)
        assertTrue(profile.plan.supportsCustomLists)
        assertFalse(SimklPlan.FREE.supportsCustomLists)
    }

    @Test fun parsesAllItemsWithEpisodesAndMemos() {
        val items = SimklParser.parseItems(obj("""
            {
              "shows":[{
                "status":"watching","watched_episodes_count":2,"total_episodes_count":10,"not_aired_episodes_count":4,
                "last_watched_at":"2026-05-15T22:30:00Z","next_to_watch":"S01E03","added_to_watchlist_at":"2026-01-01T00:00:00Z",
                "user_rating":9,"user_rated_at":"2026-05-16T10:00:00Z","memo":{"text":"Great","is_private":true},
                "show":{"title":"Severance","year":2022,"poster":"abc","ids":{"simkl":123,"imdb":"tt11280740","tmdb":"95396"}},
                "seasons":[{"number":1,"episodes":[{"number":1,"watched_at":"2026-05-14T20:00:00Z","title":"Good News"},{"number":2,"watched_at":"2026-05-15T22:30:00Z"}]}]
              }],
              "movies":[{
                "status":"completed","last_watched_at":"2026-05-01T19:00:00Z",
                "movie":{"title":"Dune","year":2021,"ids":{"simkl":55,"imdb":"tt1160419"}}
              }],
              "anime":[{
                "status":"plantowatch","anime_type":"tv",
                "anime":{"title":"Frieren","year":2023,"ids":{"simkl":99,"mal":"52991"},"anime_type":"tv"}
              }]
            }
        """.trimIndent()), firstSeenAt = 77L)
        assertEquals(3, items.size)
        val show = items.first { it.simklId == 123L }
        assertEquals(SimklKind.TV, show.kind)
        assertEquals("S01E03", show.nextToWatch)
        assertEquals(2, show.watchedEpisodes)
        assertEquals(2, show.episodes.size)
        assertEquals("Good News", show.episodes.first().title)
        assertEquals(9, show.userRating)
        assertEquals("Great", show.memoText)
        assertTrue(show.memoPrivate)
        assertNotNull(show.lastWatchedAt)
        val movie = items.first { it.simklId == 55L }
        assertEquals(SimklKind.MOVIE, movie.kind)
        assertTrue(movie.isWatchedMovie)
        val anime = items.first { it.simklId == 99L }
        assertEquals(SimklKind.ANIME, anime.kind)
        assertEquals("tv", anime.animeType)
        assertEquals("52991", anime.ids.mal)
    }

    @Test fun parsesPlaybackAndStatsAndLists() {
        val playback = SimklParser.parsePlayback(JsonParser.parseString("""
            [{"id":901,"progress":42.5,"paused_at":"2026-06-01T10:00:00Z","type":"episode",
              "episode":{"season":2,"number":4,"title":"Handoff"},
              "show":{"title":"Fallout","year":2024,"poster":"p1","ids":{"simkl":444,"imdb":"tt12637874"}}}]
        """.trimIndent()))
        assertEquals(1, playback.size)
        assertEquals(901L, playback[0].playbackId)
        assertEquals(SimklKind.TV, playback[0].kind)
        assertEquals(2, playback[0].season)
        assertEquals(4, playback[0].episode)
        assertEquals(42.5, playback[0].progress, 0.001)

        val stats = SimklParser.parseStats(obj("""
            {"total_mins":78230,"movies":{"total_mins":18000,"completed":{"mins":18000,"count":200}},
             "tv":{"total_mins":35000,"watching":{"watched_episodes_count":23,"count":4}},
             "anime":{"total_mins":5000,"watching":{"watched_episodes_count":9,"count":2}},
             "watched_last_week":{"total_mins":320}}
        """.trimIndent()), 5L)
        assertEquals(78230, stats.totalMinutes)
        assertEquals(200, stats.moviesCompleted)
        assertEquals(23, stats.tvWatchedEpisodes)
        assertEquals(9, stats.animeWatchedEpisodes)
        assertEquals(320, stats.lastWeekMinutes)

        val lists = SimklParser.parseLists(obj("""
            {"pagination":{"page":1,"total_pages":1},"lists":[
              {"id":10,"name":"Sci-fi","media_type":"movies","type":"regular","privacy":"public","role":"owner","counts":{"items":4},"updated_at":"2026-01-01T00:00:00Z"}
            ]}
        """.trimIndent()))
        assertEquals(1, lists.size)
        assertEquals("Sci-fi", lists[0].name)
        assertEquals(4, lists[0].itemCount)
        val items = SimklParser.parseListItems(obj("""
            {"items":[{"title":"Dune","year":2021,"type":"movie","ids":{"simkl":55,"imdb":"tt1160419"},"poster":"p","position":1,"user_position":1}]}
        """.trimIndent()), 10L, "movies")
        assertEquals(1, items.size)
        assertEquals("Dune", items[0].title)
        assertNotNull(items[0].posterUrl)
    }

    @Test fun parsesCalendarAndHomeTimeZone() {
        val entries = parseSimklCalendar(obj("""
            {"calendar":[
              {"simkl_id":3437,"date":"2026-12-22T05:00:00Z","has_time":false,"finale_type":2,"episode":{"season":15,"episode":10,"title":"Propane Recall"}},
              {"simkl_id":3437,"date":"2026-07-20T04:00:00Z","has_time":true,"episode":{"season":15,"episode":1,"title":"Failure to Hard Launch"}}
             ],
             "metadata":{"3437":{"title":"King of the Hill","poster":"abc","ids":{"simkl_id":3437}}}}
        """.trimIndent()), SimklKind.TV)
        assertEquals(2, entries.size)
        val dayOnly = entries.first { !it.hasTime }
        assertEquals(15, dayOnly.season)
        assertEquals(10, dayOnly.episode)
        assertEquals(2, dayOnly.finaleType)
        assertEquals("King of the Hill", dayOnly.showTitle)
        // 05:00Z is still Dec 22 in America/New_York, the home timezone for TV day-only entries.
        val event = dayOnly.toReleaseEvent()
        assertEquals("2026-12-22", event.date.toString())
        assertEquals(15, event.season)
        assertEquals(10, event.episode)
    }

    @Test fun parsesRatingsDeltaWithRemoval() {
        val rows = SimklParser.parseRatings(obj("""
            {"movies":[{"movie":{"ids":{"simkl":55}},"user_rating":8},{"movie":{"ids":{"simkl":56}},"user_rating":null}]}
        """.trimIndent()))
        assertEquals(2, rows.size)
        assertEquals(55L, rows[0].first.simkl)
        assertEquals(8, rows[0].second)
        assertNull(rows[1].second)
    }

    @Test fun activityChangesRouteOnlyMovedBuckets() {
        val base = """{"all":"2026-01-01T00:00:00Z","tv_shows":{"all":"a","removed_from_list":"r1","rated_at":"x","playback":"p1"},"movies":{"all":"m1","removed_from_list":"rm1","rated_at":"y","playback":"p2"},"anime":{"all":"an","removed_from_list":"ra1","rated_at":"z","playback":"p3"},"settings":{"all":"s1"},"custom_lists":{"lists":{"all":"c1"}}}"""
        val same = simklActivityChanges(base, obj(base))
        assertFalse(same.watchlist); assertFalse(same.removedFromList); assertFalse(same.ratings); assertFalse(same.playback); assertFalse(same.settings); assertFalse(same.customLists)

        val moved = simklActivityChanges(base, obj(base.replace("\"playback\":\"p1\"", "\"playback\":\"p9\"")))
        assertTrue(moved.playback)
        assertFalse(moved.watchlist)
        assertFalse(moved.ratings)

        val removed = simklActivityChanges(base, obj(base.replace("\"removed_from_list\":\"rm1\"", "\"removed_from_list\":\"rm2\"")))
        assertTrue(removed.removedFromList)
        assertFalse(removed.playback)

        val initial = simklActivityChanges(null, obj(base))
        assertTrue(initial.initial)
        assertTrue(initial.watchlist && initial.removedFromList && initial.ratings && initial.playback && initial.settings)
    }
}
