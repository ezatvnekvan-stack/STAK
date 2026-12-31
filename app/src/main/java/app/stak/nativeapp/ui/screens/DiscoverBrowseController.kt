package app.stak.nativeapp.ui.screens

import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.catalog.DiscoverFilters
import app.stak.nativeapp.data.catalog.DiscoverPageSource
import app.stak.nativeapp.data.catalog.KnownTitles
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DiscoverBrowseState(
    val filters: DiscoverFilters = DiscoverFilters(),
    val items: List<MediaItem> = emptyList(),
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val partialErrors: List<String> = emptyList(),
    val done: Boolean = false,
)

internal fun interleaveMedia(lists: List<List<MediaItem>>): List<MediaItem> {
    if (lists.isEmpty()) return emptyList()
    val result = ArrayList<MediaItem>()
    val seen = HashSet<String>()
    val longest = lists.maxOf { it.size }
    for (index in 0 until longest) {
        for (list in lists) {
            val item = list.getOrNull(index) ?: continue
            val key = "${item.type}:${item.mediaKey}"
            if (seen.add(key)) result += item
        }
    }
    return result
}

internal fun mergeMedia(existing: List<MediaItem>, added: List<MediaItem>): List<MediaItem> {
    if (added.isEmpty()) return existing
    val seen = existing.mapTo(HashSet()) { "${it.type}:${it.mediaKey}" }
    return existing + added.filter { seen.add("${it.type}:${it.mediaKey}") }
}

/**
 * Paging and filter state for a Discover result set (the full browse grid and
 * any service page). Uses one [DiscoverPageSource]; when the filters include
 * checks that can empty a raw page (IMDb, seasons, episodes), it walks up to
 * three extra pages so the screen never stops on a blank page while more data
 * exists.
 */
class DiscoverBrowseController(
    private val scope: CoroutineScope,
    private val source: DiscoverPageSource,
    private val region: () -> String,
    private val defaultFilters: DiscoverFilters,
    initialFilters: DiscoverFilters = defaultFilters,
    private val lockedServices: Set<String>? = null,
    private val onFiltersChanged: (DiscoverFilters) -> Unit = {},
) {
    private val _state = MutableStateFlow(DiscoverBrowseState(filters = lock(initialFilters)))
    val state: StateFlow<DiscoverBrowseState> = _state

    private var known = KnownTitles()
    private var job: Job? = null
    private var generation = 0
    private var started = false
    private var nextPage = 1

    private fun lock(filters: DiscoverFilters): DiscoverFilters =
        if (lockedServices == null) filters
        else filters.copy(type = if (filters.type == "all") "series" else filters.type, services = lockedServices)

    fun start() {
        if (started) return
        started = true
        reload()
    }

    fun apply(filters: DiscoverFilters) {
        val clean = lock(filters)
        if (clean.validationError() != null) return
        started = true
        _state.update { it.copy(filters = clean) }
        onFiltersChanged(clean)
        reload()
    }

    fun clearFilter(key: String) {
        val current = _state.value.filters
        apply(current.without(key))
    }

    fun reset() = apply(defaultFilters)

    fun refreshIfStarted() {
        if (started) reload()
    }

    fun setKnownTitles(value: KnownTitles) {
        val old = known
        if (old == value) return
        known = value
        val filters = _state.value.filters
        val affected = (filters.hideWatched && old.watched != value.watched) ||
            (filters.hideLibrary && old.library != value.library) ||
            (filters.hideWatchlist && old.watchlist != value.watchlist)
        if (affected && started) reload()
    }

    fun reload() {
        val token = ++generation
        job?.cancel()
        nextPage = 1
        _state.update { it.copy(loading = true, loadingMore = false, error = null, partialErrors = emptyList(), items = emptyList(), done = false) }
        job = scope.launch {
            try {
                var rawPage = 1
                var collected = emptyList<MediaItem>()
                var partial = emptyList<String>()
                var hasMore = false
                var attempts = 0
                while (true) {
                    val fetched = fetch(rawPage)
                    if (token != generation) return@launch
                    collected = mergeMedia(collected, fetched.items)
                    partial = fetched.partial
                    hasMore = fetched.hasMore
                    attempts++
                    if (collected.isNotEmpty() || !hasMore || attempts >= 4) break
                    rawPage++
                }
                if (token != generation) return@launch
                nextPage = rawPage + 1
                _state.update { it.copy(loading = false, items = collected, done = !hasMore, partialErrors = partial, error = null) }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) {
                if (token == generation) _state.update { it.copy(loading = false, error = friendly(error)) }
            }
        }
    }

    fun loadMore() {
        val current = _state.value
        if (current.loading || current.loadingMore || current.done) return
        val token = generation
        val firstPage = nextPage
        _state.update { it.copy(loadingMore = true, error = null) }
        job = scope.launch {
            try {
                var rawPage = firstPage
                var collected = emptyList<MediaItem>()
                var partial = emptyList<String>()
                var hasMore = false
                var attempts = 0
                while (true) {
                    val fetched = fetch(rawPage)
                    if (token != generation) return@launch
                    collected = mergeMedia(collected, fetched.items)
                    partial = fetched.partial
                    hasMore = fetched.hasMore
                    attempts++
                    if (collected.isNotEmpty() || !hasMore || attempts >= 4) break
                    rawPage++
                }
                if (token != generation) return@launch
                nextPage = rawPage + 1
                _state.update {
                    it.copy(loadingMore = false, items = mergeMedia(it.items, collected), done = !hasMore, partialErrors = partial)
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) {
                if (token == generation) _state.update { it.copy(loadingMore = false, error = friendly(error)) }
            }
        }
    }

    fun retry() {
        if (_state.value.items.isEmpty()) reload() else loadMore()
    }

    private data class Fetched(val items: List<MediaItem>, val hasMore: Boolean, val partial: List<String>)

    private suspend fun fetch(page: Int): Fetched = coroutineScope {
        val filters = _state.value.filters
        val types = if (filters.type == "all") listOf("series", "movie") else listOf(filters.type)
        val results = types.map { type ->
            async { runCatching { source.discoverPage(type, filters, region(), page, known) } }
        }.awaitAll()
        val successes = results.mapNotNull { it.getOrNull() }
        if (successes.isEmpty()) {
            throw results.firstNotNullOfOrNull { it.exceptionOrNull() } ?: IllegalStateException("Could not load titles. Please retry.")
        }
        val partial = if (successes.size < results.size) listOf("Some titles could not load.") else emptyList()
        Fetched(
            items = interleaveMedia(successes.map { it.items }),
            hasMore = successes.any { it.totalPages > page },
            partial = partial,
        )
    }

    private fun friendly(error: Exception): String =
        error.message?.takeIf { it.isNotBlank() } ?: "Could not load titles. Please retry."
}
