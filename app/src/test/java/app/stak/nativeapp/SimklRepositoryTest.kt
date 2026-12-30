package app.stak.nativeapp

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.db.SimklDatabase
import app.stak.nativeapp.data.net.SimklClient
import app.stak.nativeapp.data.net.SimklHttp
import app.stak.nativeapp.data.net.SimklHttpResult
import app.stak.nativeapp.data.simkl.SimklPlan
import app.stak.nativeapp.data.simkl.SimklRepository
import app.stak.nativeapp.data.simkl.SimklSettings
import app.stak.nativeapp.data.tracking.JournalEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SimklRepositoryTest {
    private class MemorySettings : SimklSettings {
        var access: String? = "simkl_at_test"
        var refresh: String? = "simkl_rt_test"
        var expires: Long = Long.MAX_VALUE / 2
        var scope: String? = "media:read media:write"
        override fun accessToken(): String? = access
        override fun refreshToken(): String? = refresh
        override fun tokenExpiresAt(): Long = expires
        override fun tokenScope(): String? = scope
        override fun saveTokens(accessToken: String, refreshToken: String, expiresAt: Long, scope: String) {
            access = accessToken; refresh = refreshToken; expires = expiresAt; this.scope = scope
        }
        override fun clearTokens() { access = null; refresh = null; expires = 0; scope = null }
        override var rewatchEnabled: Boolean = false
        override var lastSyncAttempt: Long = 0
        override var backfillState: String? = null
        override var jellyfinMirrorCheckpoint: Long = 0
        override var unwatchTombstones: String? = null
    }

    private class FakeHttp : SimklHttp {
        val requests = mutableListOf<Pair<String, String?>>()
        var failHistory = false
        var failAddToList = false
        var activitiesAll = "t1"
        var deltaJson: String? = null
        var playbackJson = "[]"
        var historyAdded = """{"added":{"movies":1,"shows":0,"episodes":0,"statuses":[]},"not_found":{"movies":[],"shows":[],"episodes":[]}}"""
        override suspend fun execute(method: String, url: String, headers: Map<String, String>, body: String?, contentType: String?): SimklHttpResult {
            requests += url to body
            return when {
                url.contains("/sync/activities") -> SimklHttpResult(200, """{"all":"$activitiesAll","tv_shows":{"all":"s1","removed_from_list":"r1","rated_at":"x","playback":"p1"},"movies":{"all":"m-$activitiesAll","removed_from_list":"rm1","rated_at":"y","playback":"p2"},"anime":{"all":"a1","removed_from_list":"ra1","rated_at":"z","playback":"p3"},"settings":{"all":"set1"},"custom_lists":{"lists":{"all":"c1"}}}""")
                url.contains("/users/settings") -> SimklHttpResult(200, """{"user":{"name":"tester"},"account":{"id":77,"timezone":"UTC","type":"free","anime_title_language":"en"},"preferences":{"hide_anime":false}}""")
                url.contains("/sync/all-items") && url.contains("date_from") && deltaJson != null -> SimklHttpResult(200, deltaJson!!)
                url.contains("/sync/all-items/shows") -> SimklHttpResult(200, """{"shows":[{"status":"watching","watched_episodes_count":1,"total_episodes_count":3,"last_watched_at":"2026-05-01T20:00:00Z","next_to_watch":"S01E02","show":{"title":"Test Show","year":2024,"ids":{"simkl":123,"imdb":"tt1234567"}},"seasons":[{"number":1,"episodes":[{"number":1,"watched_at":"2026-05-01T20:00:00Z"}]}]}],"movies":[],"anime":[]}""")
                url.contains("/sync/all-items/movies") -> SimklHttpResult(200, """{"shows":[],"movies":[{"status":"plantowatch","movie":{"title":"Test Movie","year":2021,"ids":{"simkl":55,"imdb":"tt7654321"}}}],"anime":[]}""")
                url.contains("/sync/all-items/anime") -> SimklHttpResult(200, """{"shows":[],"movies":[],"anime":[]}""")
                url.contains("/sync/playback") && method == "DELETE" -> SimklHttpResult(404, """{"error":"not_found"}""")
                url.contains("/sync/playback") -> SimklHttpResult(200, playbackJson)
                url.contains("/sync/history") -> if (failHistory) SimklHttpResult(500, """{"error":"internal"}""") else SimklHttpResult(201, historyAdded)
                url.contains("/sync/add-to-list") -> if (failAddToList) SimklHttpResult(500, """{"error":"internal"}""") else SimklHttpResult(201, """{"added":{"movies":1,"shows":1,"statuses":[]},"not_found":{"movies":[],"shows":[],"episodes":[]}}""")
                else -> SimklHttpResult(200, "{}")
            }
        }
    }

    private lateinit var database: SimklDatabase
    private lateinit var http: FakeHttp
    private lateinit var settings: MemorySettings
    private var history: List<JournalEntry> = emptyList()
    private var localWatchlist: List<MediaItem> = emptyList()

    @Before fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, SimklDatabase::class.java).allowMainThreadQueries().build()
        http = FakeHttp()
        settings = MemorySettings()
    }

    @After fun tearDown() { database.close() }

    private var recentLoader: (suspend (Long) -> List<JournalEntry>)? = null
    private var jellyfinOn = false
    private var fakeNow: (() -> Long)? = null

    private fun repository(): SimklRepository = SimklRepository(
        client = SimklClient(http, "client", "stak", "1.0"),
        settings = settings,
        dao = database.simklDao(),
        historyLoader = { history },
        localWatchlistLoader = { localWatchlist },
        sleeper = { },
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
        jellyfinRecentLoader = recentLoader ?: { emptyList() },
        jellyfinConnected = { jellyfinOn },
        clock = fakeNow ?: { System.currentTimeMillis() },
    )

    @Test fun initialSyncStoresItemsEpisodesAndProfile() = runBlocking {
        val repo = repository()
        repo.performSyncInternal(true)
        val state = repo.state.value
        assertFalse(state.syncing)
        assertEquals(null, state.syncError)
        assertEquals(SimklPlan.FREE, state.profile?.plan)
        val items = repo.items.first()
        assertEquals(setOf(55L, 123L), items.map { it.simklId }.toSet())
        val show = items.first { it.simklId == 123L }
        assertEquals("S01E02", show.nextToWatch)
        val episodes = repo.episodes.first()
        assertEquals(1, episodes.size)
        assertEquals(1, episodes[0].season)
        assertTrue(episodes[0].watchedAt != null)
    }

    @Test fun writeAppliesOptimisticallyAndClearsOutbox() = runBlocking {
        val repo = repository()
        repo.performSyncInternal(true)
        val movie = MediaItem(id = "tt7654321", imdbId = "tt7654321", type = "movie", name = "Test Movie", year = "2021")
        val ok = repo.setMovieWatched(movie, true)
        assertTrue(ok)
        val items = repo.items.first()
        assertEquals("completed", items.first { it.simklId == 55L }.status)
        assertTrue(database.simklDao().outbox().isEmpty())
        val historyCall = http.requests.lastOrNull { it.first.contains("/sync/history") && !it.first.contains("remove") }
        assertTrue(historyCall?.first.orEmpty().contains("skip_auto_watching=yes"))
        assertTrue(historyCall?.second.orEmpty().contains("\"movies\""))
        // A Plan to Watch title marked watched explicitly leaves Plan to Watch on Simkl.
        val statusCall = http.requests.lastOrNull { it.first.contains("/sync/add-to-list") }
        assertTrue(statusCall?.second.orEmpty().contains("\"to\":\"completed\""))
        assertTrue(statusCall?.second.orEmpty().contains("Test Movie"))
    }

    @Test fun planToWatchListOnlyKeepsUnwatchedSavedTitles() {
        val items = listOf(
            app.stak.nativeapp.data.simkl.SimklItem(1, app.stak.nativeapp.data.simkl.SimklKind.MOVIE, title = "Plan", status = "plantowatch"),
            app.stak.nativeapp.data.simkl.SimklItem(2, app.stak.nativeapp.data.simkl.SimklKind.MOVIE, title = "Watched", status = "completed"),
            app.stak.nativeapp.data.simkl.SimklItem(3, app.stak.nativeapp.data.simkl.SimklKind.TV, title = "Watching", status = "watching"),
            app.stak.nativeapp.data.simkl.SimklItem(4, app.stak.nativeapp.data.simkl.SimklKind.TV, title = "Hold", status = "hold"),
            app.stak.nativeapp.data.simkl.SimklItem(5, app.stak.nativeapp.data.simkl.SimklKind.MOVIE, title = "Dropped", status = "dropped"),
        )
        assertEquals(listOf("Plan"), app.stak.nativeapp.data.simkl.planToWatchItems(items).map { it.title })
    }

    @Test fun failedWriteRollsBackOptimisticStatus() = runBlocking {
        val repo = repository()
        repo.performSyncInternal(true)
        http.failHistory = true
        val movie = MediaItem(id = "tt7654321", imdbId = "tt7654321", type = "movie", name = "Test Movie", year = "2021")
        val ok = repo.setMovieWatched(movie, true)
        assertFalse(ok)
        val item = repo.items.first().first { it.simklId == 55L }
        assertEquals("plantowatch", item.status)
        assertTrue(repo.state.value.syncError != null)
        assertEquals(1, database.simklDao().outbox().count { it.state == "failed" })
    }

    @Test fun addingAnUntrackedTitleCreatesAnOptimisticPlaceholderAndReconcilesQuietly() = runBlocking {
        val repo = repository()
        repo.performSyncInternal(true)
        val newMovie = MediaItem(id = "tt7777777", imdbId = "tt7777777", type = "movie", name = "Brand New", year = "2024")
        assertTrue(repo.setStatus(newMovie, "plantowatch"))
        val optimistic = repo.items.first().first { it.title == "Brand New" }
        assertEquals("plantowatch", optimistic.status)
        assertTrue(optimistic.simklId < 0)
        // The follow-up quiet sync does not flip the visible syncing state.
        assertFalse(repo.state.value.syncing)
        // A real delta response replaces the placeholder with the canonical Simkl row.
        http.activitiesAll = "t2"
        http.deltaJson = """{"shows":[],"movies":[{"status":"plantowatch","movie":{"title":"Brand New","year":2024,"ids":{"simkl":77,"imdb":"tt7777777"}}}],"anime":[]}"""
        repo.performSyncInternal(true, quiet = true)
        val reconciled = repo.items.first()
        assertEquals("plantowatch", reconciled.first { it.title == "Brand New" }.status)
        assertTrue(reconciled.first { it.title == "Brand New" }.simklId == 77L)
        assertTrue(reconciled.none { it.title == "Brand New" && it.simklId < 0 })
    }

    @Test fun failedStatusWriteRemovesTheOptimisticPlaceholder() = runBlocking {
        val repo = repository()
        repo.performSyncInternal(true)
        http.failAddToList = true
        val newMovie = MediaItem(id = "tt7777778", imdbId = "tt7777778", type = "movie", name = "Brand New 2", year = "2024")
        assertFalse(repo.setStatus(newMovie, "plantowatch"))
        assertTrue(repo.items.first().none { it.title == "Brand New 2" })
    }

    @Test fun clearingShowWatchedUsesStoredWatchedEpisodes() = runBlocking {
        val repo = repository()
        repo.performSyncInternal(true)
        val show = MediaItem(id = "tt1234567", imdbId = "tt1234567", type = "series", name = "Test Show", year = "2024")
        val ok = repo.setShowWatched(show, false)
        assertTrue(ok)
        assertEquals(null, repo.state.value.syncError)
        val remove = http.requests.lastOrNull { it.first.contains("/sync/history/remove") }
        assertTrue(remove?.second.orEmpty().contains("\"number\":1"))
    }

    @Test fun removingFromLibraryAlsoClearsMatchingPausedPlayback() = runBlocking {
        val repo = repository()
        http.playbackJson = """[{"id":999,"progress":12.5,"paused_at":"2026-05-01T20:00:00Z","show":{"title":"Test Show","year":2024,"ids":{"simkl":123,"imdb":"tt1234567"}},"episode":{"season":1,"number":2}}]"""
        repo.performSyncInternal(true)
        assertEquals(1, repo.playback.first().size)
        val show = MediaItem(id = "tt1234567", imdbId = "tt1234567", type = "series", name = "Test Show", year = "2024")
        http.playbackJson = "[]"
        val ok = repo.removeFromLibrary(show)
        assertTrue(ok)
        assertTrue(repo.items.first().none { it.simklId == 123L })
        assertTrue(repo.playback.first().isEmpty())
        assertTrue(http.requests.any { it.first.contains("/sync/playback/999") })
        assertEquals(null, repo.state.value.syncError)
    }

    @Test fun episodeWatchedUpdatesNextToWatchOptimistically() = runBlocking {
        val repo = repository()
        repo.performSyncInternal(true)
        val show = MediaItem(id = "tt1234567", imdbId = "tt1234567", type = "series", name = "Test Show", year = "2024")
        assertTrue(repo.setEpisodeWatched(show, 1, 2, true))
        val afterWatch = repo.items.first().first { it.simklId == 123L }
        assertEquals("S01E03", afterWatch.nextToWatch)
        assertEquals(2, afterWatch.watchedEpisodes)
        assertEquals("watching", afterWatch.status)
        assertTrue(repo.episodes.first().any { it.simklId == 123L && it.season == 1 && it.episode == 2 && it.watchedAt != null })

        assertTrue(repo.setEpisodeWatched(show, 1, 1, false))
        val afterUnwatch = repo.items.first().first { it.simklId == 123L }
        assertEquals("S01E01", afterUnwatch.nextToWatch)
        assertEquals(1, afterUnwatch.watchedEpisodes)
        assertTrue(repo.episodes.first().none { it.simklId == 123L && it.season == 1 && it.episode == 1 && it.watchedAt != null })
    }

    @Test fun failedEpisodeWriteRollsBackOptimisticWatchState() = runBlocking {
        val repo = repository()
        repo.performSyncInternal(true)
        val show = MediaItem(id = "tt1234567", imdbId = "tt1234567", type = "series", name = "Test Show", year = "2024")
        http.failHistory = true
        assertFalse(repo.setEpisodeWatched(show, 1, 2, true))
        val item = repo.items.first().first { it.simklId == 123L }
        assertEquals("S01E02", item.nextToWatch)
        assertEquals(1, item.watchedEpisodes)
        assertTrue(repo.episodes.first().none { it.simklId == 123L && it.season == 1 && it.episode == 2 && it.watchedAt != null })
    }

    @Test fun untrackedEpisodeWriteCreatesPlaceholderAndReconciles() = runBlocking {
        val repo = repository()
        repo.performSyncInternal(true)
        val newShow = MediaItem(id = "tt7777777", imdbId = "tt7777777", type = "series", name = "Brand New Show", year = "2024")
        assertTrue(repo.setEpisodeWatched(newShow, 1, 1, true))
        val placeholder = repo.items.first().first { it.title == "Brand New Show" }
        assertTrue(placeholder.simklId < 0)
        assertEquals("S01E02", placeholder.nextToWatch)
        assertEquals(1, placeholder.watchedEpisodes)
        assertEquals("watching", placeholder.status)
        assertTrue(repo.episodes.first().any { it.simklId == placeholder.simklId && it.season == 1 && it.episode == 1 && it.watchedAt != null })

        http.activitiesAll = "t2"
        http.deltaJson = """{"shows":[{"status":"watching","watched_episodes_count":1,"total_episodes_count":2,"next_to_watch":"S01E02","show":{"title":"Brand New Show","year":2024,"ids":{"simkl":88,"imdb":"tt7777777"}},"seasons":[{"number":1,"episodes":[{"number":1,"watched_at":"2026-05-01T20:00:00Z"}]}]}],"movies":[],"anime":[]}"""
        repo.performSyncInternal(true, quiet = true)
        val items = repo.items.first()
        assertTrue(items.any { it.simklId == 88L && it.title == "Brand New Show" })
        assertTrue(items.none { it.simklId < 0 && it.title == "Brand New Show" })
        assertTrue(repo.episodes.first().none { it.simklId < 0 })
    }

    @Test fun seasonWatchedUpdatesEpisodesAndNextOptimistically() = runBlocking {
        val repo = repository()
        repo.performSyncInternal(true)
        val show = MediaItem(id = "tt1234567", imdbId = "tt1234567", type = "series", name = "Test Show", year = "2024")
        val episodes = listOf(
            app.stak.nativeapp.data.Episode(1, 1, "One", released = "2020-01-01"),
            app.stak.nativeapp.data.Episode(1, 2, "Two", released = "2020-01-08"),
            app.stak.nativeapp.data.Episode(2, 1, "Three", released = "2020-01-15"),
        )
        assertTrue(repo.setSeasonWatched(show, 1, true, episodes))
        val watched = repo.items.first().first { it.simklId == 123L }
        assertEquals("S02E01", watched.nextToWatch)
        assertEquals(2, watched.watchedEpisodes)
        assertEquals("watching", watched.status)
        assertTrue(repo.episodes.first().any { it.simklId == 123L && it.season == 1 && it.episode == 2 && it.watchedAt != null })

        assertTrue(repo.setSeasonWatched(show, 1, false, episodes))
        val cleared = repo.items.first().first { it.simklId == 123L }
        assertEquals("S01E01", cleared.nextToWatch)
        assertEquals(0, cleared.watchedEpisodes)
        assertTrue(repo.episodes.first().none { it.simklId == 123L && it.season == 1 && it.watchedAt != null })
    }

    @Test fun markingEpisodeWatchedClearsMatchingPausedPlayback() = runBlocking {
        val repo = repository()
        http.playbackJson = """[{"id":999,"progress":40.0,"paused_at":"2026-05-01T20:00:00Z","show":{"title":"Test Show","year":2024,"ids":{"simkl":123,"imdb":"tt1234567"}},"episode":{"season":1,"number":2}}]"""
        repo.performSyncInternal(true)
        assertEquals(1, repo.playback.first().size)
        val show = MediaItem(id = "tt1234567", imdbId = "tt1234567", type = "series", name = "Test Show", year = "2024")
        http.playbackJson = "[]"
        assertTrue(repo.setEpisodeWatched(show, 1, 2, true))
        assertTrue(repo.playback.first().isEmpty())
        assertTrue(http.requests.any { it.first.contains("/sync/playback/999") })
        assertEquals(null, repo.state.value.syncError)
    }

    @Test fun editWatchedDateAppliesOptimisticallyToMovieAndEpisode() = runBlocking {
        val repo = repository()
        repo.performSyncInternal(true)
        val stamp = 1_700_000_000_000L
        val movie = MediaItem(id = "tt7654321", imdbId = "tt7654321", type = "movie", name = "Test Movie", year = "2021")
        assertTrue(repo.editWatchedDate(movie, null, stamp))
        assertEquals(stamp, repo.items.first().first { it.simklId == 55L }.lastWatchedAt)
        val show = MediaItem(id = "tt1234567", imdbId = "tt1234567", type = "series", name = "Test Show", year = "2024")
        val episode = app.stak.nativeapp.data.Episode(1, 1, "Pilot")
        assertTrue(repo.editWatchedDate(show, episode, stamp + 5_000L))
        assertEquals(stamp + 5_000L, repo.episodes.first().first { it.simklId == 123L && it.season == 1 && it.episode == 1 }.watchedAt)
    }

    @Test fun explicitWatchDatesAreSentForMovieEpisodeSeasonAndShow() = runBlocking {
        val repo = repository()
        repo.performSyncInternal(true)
        val stamp = 1_700_000_000_000L
        val iso = app.stak.nativeapp.data.simkl.SimklTime.iso(stamp)!!
        val movie = MediaItem(id = "tt7654321", imdbId = "tt7654321", type = "movie", name = "Test Movie", year = "2021")
        assertTrue(repo.setMovieWatched(movie, true, watchedAt = stamp))
        val movieBody = http.requests.last { it.first.contains("/sync/history") && it.second.orEmpty().contains("Test Movie") }.second.orEmpty()
        assertTrue(movieBody.contains("\"watched_at\":\"$iso\""))
        assertTrue(repo.items.first().first { it.simklId == 55L }.lastWatchedAt == stamp)

        val show = MediaItem(id = "tt1234567", imdbId = "tt1234567", type = "series", name = "Test Show", year = "2024")
        val episodeStamp = stamp + 86_400_000L
        assertTrue(repo.setEpisodeWatched(show, 1, 2, true, watchedAt = episodeStamp))
        val episodeBody = http.requests.last { it.first.contains("/sync/history") && it.second.orEmpty().contains("Test Show") }.second.orEmpty()
        assertTrue(episodeBody.contains(app.stak.nativeapp.data.simkl.SimklTime.iso(episodeStamp)!!))
        assertEquals(episodeStamp, repo.episodes.first().first { it.simklId == 123L && it.season == 1 && it.episode == 2 }.watchedAt)

        val seasonStamp = stamp + 172_800_000L
        assertTrue(repo.setSeasonWatched(show, 1, true, emptyList(), watchedAt = seasonStamp))
        val seasonBody = http.requests.last { it.first.contains("/sync/history") && it.second.orEmpty().contains("\"seasons\"") }.second.orEmpty()
        assertTrue(seasonBody.contains(app.stak.nativeapp.data.simkl.SimklTime.iso(seasonStamp)!!))
        assertEquals(seasonStamp, repo.episodes.first().first { it.simklId == 123L && it.season == 1 && it.episode == 1 }.watchedAt)

        val showStamp = stamp + 259_200_000L
        assertTrue(repo.setShowWatched(show, true, watchedAt = showStamp))
        val showBody = http.requests.last { it.first.contains("/sync/history") && it.second.orEmpty().contains("\"status\":\"completed\"") }.second.orEmpty()
        assertTrue(showBody.contains(app.stak.nativeapp.data.simkl.SimklTime.iso(showStamp)!!))
        assertEquals(showStamp, repo.items.first().first { it.simklId == 123L }.lastWatchedAt)
    }

    @Test fun recentJellyfinCatchUpImportsMissedEpisodesOnce() = runBlocking {
        jellyfinOn = true
        val base = 1_800_000_000_000L
        fakeNow = { base }
        val entries = listOf(
            JournalEntry(MediaItem(id = "tt1234567", imdbId = "tt1234567", type = "series", name = "Test Show", season = 1, episode = 2), base - 20_000L, true, "Jellyfin"),
            JournalEntry(MediaItem(id = "tt1234567", imdbId = "tt1234567", type = "series", name = "Test Show", season = 1, episode = 1), base - 30_000L, true, "Jellyfin"),
        )
        recentLoader = { after -> entries.filter { (it.watchedAt ?: 0L) > after } }
        val repo = repository()
        repo.performSyncInternal(true)
        val imported = repo.reconcileRecentJellyfinWatched(base)
        assertEquals(1, imported) // episode 1 was already watched, episode 2 is new
        val watched = repo.episodes.first().filter { it.simklId == 123L && it.watchedAt != null }.map { it.season to it.episode }.toSet()
        assertEquals(setOf(1 to 1, 1 to 2), watched)
        assertEquals("S01E03", repo.items.first().first { it.simklId == 123L }.nextToWatch)
        assertTrue(settings.jellyfinMirrorCheckpoint > 0L)
        // The same Jellyfin play is not imported twice.
        assertEquals(0, repo.reconcileRecentJellyfinWatched(base + 120_000L))
    }

    @Test fun recentJellyfinCatchUpRespectsUnwatchTombstonesUntilJellyfinPlaysAgain() = runBlocking {
        jellyfinOn = true
        var now = 1_800_000_000_000L
        fakeNow = { now }
        var jfWatchedAt = now - 60_000L
        recentLoader = { after ->
            listOf(JournalEntry(MediaItem(id = "tt1234567", imdbId = "tt1234567", type = "series", name = "Test Show", season = 1, episode = 1), jfWatchedAt, true, "Jellyfin"))
                .filter { (it.watchedAt ?: 0L) > after }
        }
        val repo = repository()
        repo.performSyncInternal(true)
        val show = MediaItem(id = "tt1234567", imdbId = "tt1234567", type = "series", name = "Test Show", year = "2024")
        assertTrue(repo.setEpisodeWatched(show, 1, 1, false))
        // The old Jellyfin play is older than the app unwatch tombstone: do not bring it back.
        now += 5_000L
        assertEquals(0, repo.reconcileRecentJellyfinWatched(now))
        assertTrue(repo.episodes.first().none { it.simklId == 123L && it.season == 1 && it.episode == 1 && it.watchedAt != null })
        // A newer Jellyfin play (after the tombstone) is imported again.
        now += 120_000L
        jfWatchedAt = now - 1_000L
        assertEquals(1, repo.reconcileRecentJellyfinWatched(now))
        assertTrue(repo.episodes.first().any { it.simklId == 123L && it.season == 1 && it.episode == 1 && it.watchedAt != null })
    }

    @Test fun backfillSendsOnlyMissingHistoryAndWatchlist() = runBlocking {
        val repo = repository()
        repo.performSyncInternal(true)
        val existingMovie = MediaItem(id = "tt7654321", imdbId = "tt7654321", type = "movie", name = "Test Movie", year = "2021")
        val newMovie = MediaItem(id = "tt9999999", imdbId = "tt9999999", type = "movie", name = "New Movie", year = "2020")
        val localOnly = MediaItem(id = "tt8888888", imdbId = "tt8888888", type = "movie", name = "Local Only", year = "2019")
        history = listOf(
            JournalEntry(existingMovie, watchedAt = 1_700_000_000_000L, played = true, source = "Jellyfin"),
            JournalEntry(newMovie, watchedAt = 1_700_000_100_000L, played = true, source = "Jellyfin"),
        )
        localWatchlist = listOf(newMovie, localOnly)
        val plan = repo.previewBackfill()
        // Test Movie is only Plan to Watch on Simkl, so Jellyfin's watched state still fills it in.
        assertEquals(listOf("Test Movie", "New Movie"), plan.movies.map { it.media.name })
        assertEquals(listOf("New Movie", "Local Only"), plan.localWatchlist.map { it.name })
        val outcome = repo.runBackfill(plan)
        assertEquals(1, outcome.history.moviesAdded)
        assertEquals(2, outcome.watchlist.added) // fake add-to-list response reports one movie + one show
        val importBodies = http.requests.filter { it.first.contains("/sync/history") && it.second.orEmpty().contains("New Movie") }
        assertEquals(1, importBodies.size)
        assertTrue(importBodies[0].second.orEmpty().contains("Test Movie"))
        val watchlistBodies = http.requests.filter { it.first.contains("/sync/add-to-list") }
        assertTrue(watchlistBodies.any { it.second.orEmpty().contains("Local Only") })
        assertTrue(watchlistBodies.any { it.second.orEmpty().contains("New Movie") })
        assertTrue(settings.backfillState.orEmpty().contains("\"movies\":1"))
    }
}
