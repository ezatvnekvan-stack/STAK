package app.stak.nativeapp.ui.screens

import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.catalog.DiscoverFilters
import app.stak.nativeapp.data.catalog.DiscoverPageResult
import app.stak.nativeapp.data.catalog.DiscoverPageSource
import app.stak.nativeapp.data.catalog.DiscoveryOption
import app.stak.nativeapp.data.catalog.KnownTitles
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class DiscoverBrowseControllerTest {
    private fun media(id: String, type: String = "series") = MediaItem(id = "tmdb:$id", type = type, name = "Title $id")

    private class FakeSource : DiscoverPageSource {
        val requests = mutableListOf<Triple<String, DiscoverFilters, Int>>()
        var lastKnown: KnownTitles? = null
        var failTypes: Set<String> = emptySet()
        var respond: suspend (String, DiscoverFilters, Int) -> DiscoverPageResult = { type, _, page ->
            DiscoverPageResult(listOf(MediaItem("tmdb:$type$page", type = type, name = "$type $page")), 3)
        }

        override suspend fun discoverPage(type: String, filters: DiscoverFilters, region: String, page: Int, known: KnownTitles): DiscoverPageResult {
            requests += Triple(type, filters, page)
            lastKnown = known
            if (type in failTypes) throw IOException("$type failed")
            return respond(type, filters, page)
        }

        override suspend fun services(region: String) = emptyList<DiscoveryOption>()
        override suspend fun regions() = emptyList<DiscoveryOption>()
        override suspend fun genres() = emptyList<DiscoveryOption>() to emptyList<DiscoveryOption>()
        override suspend fun certifications(type: String, region: String) = emptyList<String>()
    }

    private fun controller(
        source: FakeSource,
        filters: DiscoverFilters = DiscoverFilters(type = "movie"),
        locked: Set<String>? = null,
    ) = DiscoverBrowseController(
        scope = CoroutineScope(Dispatchers.Unconfined),
        source = source,
        region = { "HU" },
        defaultFilters = DiscoverFilters(type = if (locked != null) "series" else "all"),
        initialFilters = filters,
        lockedServices = locked,
    )

    @Test fun startLoadsFirstPage() {
        val source = FakeSource()
        val controller = controller(source)
        controller.start()
        val state = controller.state.value
        assertFalse(state.loading)
        assertEquals(listOf("movie 1"), state.items.map { it.name })
        assertFalse(state.done)
        assertEquals(1, source.requests.size)
        assertEquals("movie", source.requests.first().first)
        assertEquals(1, source.requests.first().third)
    }

    @Test fun allTypeInterleavesSeriesAndMovies() {
        val source = FakeSource()
        source.respond = { type, _, _ ->
            val items = if (type == "series") listOf(media("s1"), media("s2")) else listOf(media("m1", "movie"), media("m2", "movie"))
            DiscoverPageResult(items, 3)
        }
        val controller = controller(source, DiscoverFilters(type = "all"))
        controller.start()
        assertEquals(
            listOf("tmdb:s1", "tmdb:m1", "tmdb:s2", "tmdb:m2"),
            controller.state.value.items.map { it.id },
        )
        assertEquals(setOf("series", "movie"), source.requests.map { it.first }.toSet())
    }

    @Test fun emptyFilteredPagesAdvanceUntilMatchesAppear() {
        val source = FakeSource()
        source.respond = { _, _, page ->
            DiscoverPageResult(if (page == 3) listOf(media("late")) else emptyList(), 3)
        }
        val controller = controller(source)
        controller.start()
        val state = controller.state.value
        assertEquals(listOf("tmdb:late"), state.items.map { it.id })
        assertEquals(listOf(1, 2, 3), source.requests.map { it.third })
        assertTrue(state.done)
    }

    @Test fun loadMoreAppendsDedupesAndStopsAtTheEnd() {
        val source = FakeSource()
        source.respond = { _, _, page ->
            val items = if (page == 1) listOf(media("a")) else listOf(media("a"), media("b"))
            DiscoverPageResult(items, 2)
        }
        val controller = controller(source)
        controller.start()
        controller.loadMore()
        val state = controller.state.value
        assertEquals(listOf("tmdb:a", "tmdb:b"), state.items.map { it.id })
        assertTrue(state.done)
        assertEquals(2, source.requests.size)
        controller.loadMore()
        assertEquals(2, source.requests.size)
    }

    @Test fun lockedServicesForceTheServiceScopeAndSeriesType() {
        val source = FakeSource()
        val locked = setOf("8", "337")
        val controller = controller(source, DiscoverFilters(type = "all", services = setOf("8")), locked = locked)
        controller.start()
        val state = controller.state.value
        assertEquals("series", state.filters.type)
        assertEquals(locked, state.filters.services)
        assertEquals(listOf("series"), source.requests.map { it.first })
        assertEquals(locked, source.requests.first().second.services)
    }

    @Test fun lockedResetKeepsTheProviderScope() {
        val source = FakeSource()
        val locked = setOf("8")
        val controller = controller(source, DiscoverFilters(type = "series", services = locked), locked = locked)
        controller.start()
        controller.apply(DiscoverFilters(type = "movie", services = locked, imdbMin = "8"))
        controller.reset()
        assertEquals(locked, controller.state.value.filters.services)
        assertEquals("series", controller.state.value.filters.type)
        assertEquals("", controller.state.value.filters.imdbMin)
    }

    @Test fun clearFilterAndResetUpdateTheState() {
        val source = FakeSource()
        val controller = controller(source)
        controller.start()
        controller.apply(DiscoverFilters(type = "movie", imdbMin = "8", sort = "top"))
        assertEquals("8", controller.state.value.filters.imdbMin)
        controller.clearFilter("imdb")
        assertEquals("", controller.state.value.filters.imdbMin)
        assertEquals("top", controller.state.value.filters.sort)
        controller.reset()
        assertEquals(DiscoverFilters(type = "all"), controller.state.value.filters)
    }

    @Test fun oneFailedTypeKeepsTheOtherAndReportsPartial() {
        val source = FakeSource()
        source.failTypes = setOf("movie")
        val controller = controller(source, DiscoverFilters(type = "all"))
        controller.start()
        val state = controller.state.value
        assertEquals(listOf("series"), state.items.map { it.type })
        assertEquals(listOf("Some titles could not load."), state.partialErrors)
        assertNull(state.error)
    }

    @Test fun allTypesFailingSurfacesTheError() {
        val source = FakeSource()
        source.failTypes = setOf("movie")
        val controller = controller(source)
        controller.start()
        val state = controller.state.value
        assertTrue(state.items.isEmpty())
        assertNotNull(state.error)
        assertTrue(state.error!!.contains("movie failed"))
        assertFalse(state.loading)
    }

    @Test fun knownTitlesOnlyTriggerAReloadWhenAHideFilterIsActive() {
        val source = FakeSource()
        val controller = controller(source)
        controller.start()
        controller.setKnownTitles(KnownTitles(watched = setOf("x")))
        assertEquals(1, source.requests.size)
        controller.apply(DiscoverFilters(type = "movie", hideWatched = true))
        assertEquals(2, source.requests.size)
        assertEquals(setOf("x"), source.lastKnown?.watched)
        controller.setKnownTitles(KnownTitles(watched = setOf("x", "y")))
        assertEquals(3, source.requests.size)
        assertEquals(setOf("x", "y"), source.lastKnown?.watched)
    }

    @Test fun staleResponsesDoNotOverwriteNewerSelections() {
        val source = FakeSource()
        val first = CompletableDeferred<DiscoverPageResult>()
        val second = CompletableDeferred<DiscoverPageResult>()
        var call = 0
        source.respond = { _, _, _ ->
            call++
            if (call == 1) first.await() else second.await()
        }
        val controller = controller(source)
        controller.start()
        controller.apply(DiscoverFilters(type = "movie", sort = "top"))
        second.complete(DiscoverPageResult(listOf(media("new")), 1))
        assertEquals(listOf("tmdb:new"), controller.state.value.items.map { it.id })
        first.complete(DiscoverPageResult(listOf(media("old")), 1))
        assertEquals(listOf("tmdb:new"), controller.state.value.items.map { it.id })
    }
}
