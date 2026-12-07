package app.stak.nativeapp.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.stak.nativeapp.data.*
import com.google.gson.Gson
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import app.stak.nativeapp.data.catalog.correctedQuery
import app.stak.nativeapp.data.catalog.discoveryCategories
import app.stak.nativeapp.data.catalog.DiscoveryFilters
import app.stak.nativeapp.data.catalog.DiscoveryOption
import app.stak.nativeapp.data.catalog.DiscoveryState
import app.stak.nativeapp.data.catalog.HomeSection
import app.stak.nativeapp.data.catalog.MediaRepository
import app.stak.nativeapp.data.catalog.normalizedSearch
import app.stak.nativeapp.data.catalog.PersonSummary
import app.stak.nativeapp.data.catalog.rankedSearch
import app.stak.nativeapp.data.catalog.SearchIndex
import app.stak.nativeapp.data.catalog.searchScore
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.net.DirectDiscovery
import app.stak.nativeapp.data.net.DirectServices

class DiscoverViewModel(private val repository: MediaRepository = MediaRepository()) : ViewModel() {
    private val saved = readSaved()
    private val _items = MutableStateFlow<List<MediaItem>>(emptyList())
    val items: StateFlow<List<MediaItem>> = _items
    private var allItems = emptyList<MediaItem>()
    private var localOnly = emptyList<MediaItem>()
    private var carryItems = emptyList<MediaItem>()
    /** The query the current [allItems] belongs to, so a newer term can hide them. */
    private var providerTerm = ""
    private var localJob: Job? = null
    private var cursor: Map<String,Int>? = null
    private var explicitBrowse = false
    private val _browsing = MutableStateFlow(true)
    val browsing: StateFlow<Boolean> = _browsing
    private val _partialErrors = MutableStateFlow<List<String>>(emptyList())
    val partialErrors: StateFlow<List<String>> = _partialErrors
    private var watched = emptySet<String>()
    private var library = emptySet<String>()
    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading
    private val _loadingMore = MutableStateFlow(false)
    val loadingMore: StateFlow<Boolean> = _loadingMore
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error
    private val _offline = MutableStateFlow(false)
    val offline: StateFlow<Boolean> = _offline
    private val _type = MutableStateFlow(saved.type)
    val type: StateFlow<String> = _type
    private val _category = MutableStateFlow(saved.category)
    val category: StateFlow<String> = _category
    private val _region = MutableStateFlow(saved.region)
    val region: StateFlow<String> = _region
    private val _filters = MutableStateFlow(saved.filters)
    val filters: StateFlow<DiscoveryFilters> = _filters
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query
    private val _page = MutableStateFlow(1)
    val page: StateFlow<Int> = _page
    private val _totalPages = MutableStateFlow(1)
    val totalPages: StateFlow<Int> = _totalPages
    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice
    private val _ratingErrors = MutableStateFlow(0)
    val ratingErrors: StateFlow<Int> = _ratingErrors
    private val _verifiedImdb = MutableStateFlow(false)
    val verifiedImdb: StateFlow<Boolean> = _verifiedImdb
    private val _genres = MutableStateFlow(DirectDiscovery.fallbackGenres.map { DiscoveryOption(it,it) })
    val genres: StateFlow<List<DiscoveryOption>> = _genres
    private val _providers = MutableStateFlow<List<DiscoveryOption>>(emptyList())
    val providers: StateFlow<List<DiscoveryOption>> = _providers
    private val _regions = MutableStateFlow(listOf(DiscoveryOption(saved.region, saved.region)))
    val regions: StateFlow<List<DiscoveryOption>> = _regions
    private val _servicesLoading = MutableStateFlow(false)
    val servicesLoading: StateFlow<Boolean> = _servicesLoading
    private val _servicesError = MutableStateFlow<String?>(null)
    val servicesError: StateFlow<String?> = _servicesError
    private var job: Job? = null
    private var serviceJob: Job? = null
    private var generation = 0
    private var serviceGeneration = 0
    private var year: Int? = null
    private var requireTmdb = true

    init { load(); refreshServices() }

    private fun readSaved(): DiscoveryState = try {
        val raw = Gson().fromJson(NativeRuntime.settings.discoveryJson, DiscoveryState::class.java) ?: DiscoveryState()
        val s=if(raw.filters.sort=="vote_average.desc")raw.copy(filters=raw.filters.copy(sort=""))else raw
        if (s.type !in listOf("movie","series") || s.category !in discoveryCategories.map { it.first } || !s.region.matches(Regex("[A-Z]{2}")) || s.filters.validationError() != null) DiscoveryState() else s
    } catch (_: Exception) { DiscoveryState() }
    private fun persist() {
        if (requireTmdb) NativeRuntime.settings.discoveryJson = Gson().toJson(DiscoveryState(_type.value, _category.value, _region.value, _filters.value))
    }
    fun openDiscover() {
        requireTmdb = true; explicitBrowse = false
        val s = readSaved()
        _type.value = s.type; _category.value = s.category; _region.value = s.region; _filters.value = s.filters
        _query.value = ""; year = null
        load(); refreshServices()
    }
    fun search(query: String) {
        requireTmdb = false; explicitBrowse = false; _type.value = "all"; year = null; _filters.value = DiscoveryFilters()
        setQuery(query); refreshServices()
    }
    fun browse(section: HomeSection) {
        requireTmdb = false; explicitBrowse = true; _query.value = ""; _type.value = section.type
        _category.value = if (section.year == null) (if(section.category=="trending")"trakt_trending"else section.category) else "popular"
        year = null; _filters.value = DiscoveryFilters(yearFrom = section.year?.toString().orEmpty(), yearTo = section.year?.toString().orEmpty())
        load(); refreshServices()
    }
    fun setType(value: String) {
        if (value !in listOf("movie","series","all") || requireTmdb && value == "all" || value == _type.value) return
        _type.value = value; year = null
        _filters.value = _filters.value.copy(genre = "", certification = "")
        persist(); load(); refreshServices()
    }
    fun setCategory(value: String) {
        if (value !in discoveryCategories.map { it.first } || value == _category.value) return
        _category.value = value; year = null; persist(); load()
    }
    fun setRegion(value: String) {
        if (!value.matches(Regex("[A-Z]{2}")) || value == _region.value) return
        _region.value = value; persist(); load(); refreshServices()
    }
    fun applyFilters(value: DiscoveryFilters): Boolean {
        if (value.validationError() != null) return false
        _filters.value = value; year = null; if (!requireTmdb) explicitBrowse = true; persist(); load(); return true
    }
    fun clearFilter(field: String) { applyFilters(_filters.value.without(field)) }
    fun resetFilters() { applyFilters(DiscoveryFilters()) }
    fun clearSearch() { _query.value = ""; _filters.value = DiscoveryFilters(); explicitBrowse = false; year = null; allItems = emptyList(); localOnly = emptyList(); carryItems = emptyList(); providerTerm = ""; load() }
    fun setQuery(value: String) { _query.value = value; schedule(120); loadPeople(value) }

    // Recent searches and the zero-state rail, kept separate from the result list.
    private val _recent = MutableStateFlow(readRecent())
    val recent: StateFlow<List<String>> = _recent
    private fun readRecent(): List<String> = try {
        Gson().fromJson(NativeRuntime.settings.searchHistoryJson, Array<String>::class.java)?.toList().orEmpty()
    } catch (_: Exception) { emptyList() }
    private fun writeRecent(list: List<String>) {
        _recent.value = list
        NativeRuntime.settings.searchHistoryJson = Gson().toJson(list)
    }
    fun rememberSearch(value: String) {
        val q = value.trim()
        if (q.length < 2) return
        writeRecent((listOf(q) + _recent.value.filterNot { it.equals(q, true) }).take(8))
    }
    fun removeRecent(value: String) = writeRecent(_recent.value.filterNot { it.equals(value, true) })
    fun clearRecent() = writeRecent(emptyList())

    private val _popular = MutableStateFlow<List<MediaItem>>(emptyList())
    val popular: StateFlow<List<MediaItem>> = _popular
    private var popularJob: Job? = null
    fun loadPopular() {
        if (_popular.value.isNotEmpty() || popularJob?.isActive == true) return
        popularJob = viewModelScope.launch {
            try {
                supervisorScope {
                    val movies = async { runCatching { repository.discover("movie", "popular", "", 1, null, false, DiscoveryFilters(), _region.value) }.getOrNull()?.items.orEmpty() }
                    val series = async { runCatching { repository.discover("series", "popular", "", 1, null, false, DiscoveryFilters(), _region.value) }.getOrNull()?.items.orEmpty() }
                    val a = movies.await(); val b = series.await()
                    _popular.value = (0 until maxOf(a.size, b.size))
                        .flatMap { i -> listOfNotNull(a.getOrNull(i), b.getOrNull(i)) }
                        .distinctBy { "${it.type}:${it.mediaKey}" }
                        .take(8)
                }
            } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { }
        }
    }

    // PEOPLE block: TMDb person search, debounced and bounded; cleared for short queries.
    private val _people = MutableStateFlow<List<PersonSummary>>(emptyList())
    val people: StateFlow<List<PersonSummary>> = _people
    private var peopleJob: Job? = null
    private fun loadPeople(value: String) {
        peopleJob?.cancel()
        val term = value.trim()
        if (term.length < 2) { _people.value = emptyList(); return }
        peopleJob = viewModelScope.launch {
            delay(320)
            _people.value = runCatching { DirectServices.searchPeople(term) }.getOrDefault(emptyList())
        }
    }
    fun setKnownTitles(watched: Set<String>, library: Set<String>) {
        this.watched = watched; this.library = library; updateVisible()
    }
    private fun updateVisible() {
        val f = _filters.value
        fun facet(item: MediaItem): Boolean {
            val year = item.year?.take(4)?.toIntOrNull()
            if (f.yearFrom.isNotBlank() && (year == null || year < f.yearFrom.toInt())) return false
            if (f.yearTo.isNotBlank() && (year == null || year > f.yearTo.toInt())) return false
            // A named genre matches the item's names; a numeric TMDb id cannot be checked locally.
            if (f.genre.isNotBlank() && !f.genre.matches(Regex("\\d+(?:[|,]\\d+)*"))) {
                val names = f.genre.split('|', ',')
                if (item.genres.none { name -> names.any { it.equals(name, true) } }) return false
            }
            return true
        }
        fun allowed(item: MediaItem) = facet(item) && (!f.hideWatched || item.mediaKey !in watched && item.id !in watched) && (!f.hideLibrary || item.mediaKey !in library && item.id !in library)
        val q = _query.value
        // Rows for a different term must never sit under the new query; until the provider
        // answers, only the local matches and the carried-over matches of the old list show.
        val fresh = if (q.isBlank() || providerTerm == q) allItems else emptyList()
        val visible = fresh.filter(::allowed)
        if (q.isBlank()) { _items.value = visible; return }
        // Library and watchlist matches appear instantly, before the provider answers. The scan
        // runs off the main thread in schedule(); this only merges the lists.
        val merged = mutableListOf<MediaItem>()
        for (item in localOnly + carryItems + visible) {
            if (merged.none { it.sameIdentity(item) || it.mediaKey == item.mediaKey }) merged += item
        }
        _items.value = rankedSearch(merged, q, true)
    }
    fun load() { schedule(0) }
    private fun schedule(debounce: Long) {
        val token = ++generation
        job?.cancel()
        localJob?.cancel()
        val term = _query.value
        if (term.isBlank()) {
            localOnly = emptyList(); carryItems = emptyList()
            if (debounce > 0) { allItems = emptyList(); providerTerm = "" }
        } else {
            // Never rank the local index on the main thread: typing must stay instant. The old
            // list is not cleared, so the rows stay put instead of flashing to a skeleton.
            if (debounce > 0) {
                localJob = viewModelScope.launch {
                    val current = allItems
                    val local = withContext(Dispatchers.Default) { rankedSearch(SearchIndex.all(), term) }
                    val carry = if (current.isEmpty() || providerTerm == term) emptyList()
                        else withContext(Dispatchers.Default) { rankedSearch(current, term) }
                    if (token == generation) { localOnly = local; carryItems = carry; updateVisible() }
                }
            }
        }
        updateVisible()
        _page.value = 1; _totalPages.value = 1
        _error.value = null; _notice.value = null; _ratingErrors.value = 0; _verifiedImdb.value = false; _partialErrors.value = emptyList(); cursor = null
        _browsing.value = requireTmdb || explicitBrowse || _query.value.isNotBlank() || _filters.value != DiscoveryFilters()
        if (!_browsing.value) { _loading.value = false; _loadingMore.value = false; return }
        _loading.value = true; _loadingMore.value = false
        val type = _type.value; val category = _category.value; val query = _query.value; val filters = _filters.value; val region = _region.value
        val browseYear = year; val strict = requireTmdb
        job = viewModelScope.launch {
            try {
                if (debounce > 0) delay(debounce)
                val result = repository.discover(type, category, query, 1, browseYear, strict, filters, region,onPartial={rows->if(token==generation){allItems=rows;providerTerm=query;carryItems=emptyList();updateVisible()}})
                if (token != generation) return@launch
                var resolved = result
                val topScore = result.items.maxOfOrNull { searchScore(it, query) } ?: 0
                if (query.isNotBlank() && (result.items.size < 3 || topScore < 300)) {
                    val fix = correctedQuery(query)
                    if (fix != null && normalizedSearch(fix) != normalizedSearch(query)) {
                        val retry = runCatching {
                            repository.discover(type, category, fix, 1, browseYear, strict, filters, region)
                        }.getOrNull()
                        if (retry != null) {
                            resolved = result.copy(
                                // The corrected list leads; the raw provider matches stay behind it.
                                items = (retry.items + result.items).distinctBy { "${it.type}:${it.mediaKey}" },
                                totalPages = maxOf(result.totalPages, retry.totalPages)
                            )
                        }
                    }
                }
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default){SearchIndex.update(resolved.items)}
                allItems = resolved.items; providerTerm = query; carryItems = emptyList(); updateVisible(); _totalPages.value = resolved.totalPages
                _notice.value = result.notice; _ratingErrors.value = result.ratingErrors; _verifiedImdb.value = result.verifiedImdb
                cursor = result.nextTypePages; _partialErrors.value = result.partialErrors
                _offline.value = result.source == "cinemeta" && NativeRuntime.settings.tmdbKey.isNullOrBlank()
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) { if (token == generation) { _error.value = error.message ?: "Could not load titles. Please retry."; _offline.value = true } }
            finally { if (token == generation) _loading.value = false }
        }
    }
    fun loadMore() {
        if (_loading.value || _loadingMore.value || _page.value >= _totalPages.value) return
        val token = generation; val next = _page.value + 1; val nextCursor = cursor
        val type = _type.value; val category = _category.value; val query = _query.value; val filters = _filters.value; val region = _region.value
        val browseYear = year; val strict = requireTmdb
        _loadingMore.value = true
        job = viewModelScope.launch {
            try {
                val result = repository.discover(type, category, query, next, browseYear, strict, filters, region, nextCursor)
                if (token != generation) return@launch
                allItems = (allItems + result.items).distinctBy { "${it.type}:${it.mediaKey}" }; updateVisible()
                _page.value = next; _totalPages.value = result.totalPages; _ratingErrors.value += result.ratingErrors; _error.value = null
                cursor = result.nextTypePages; _partialErrors.value = (_partialErrors.value + result.partialErrors).distinct()
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) { if (token == generation) _error.value = error.message ?: "Could not load the next page. Please retry." }
            finally { if (token == generation) _loadingMore.value = false }
        }
    }
    fun refreshServices() {
        val token = ++serviceGeneration; serviceJob?.cancel()
        val mediaType = _type.value
        val type = if (mediaType == "all") "movie" else mediaType; val region = _region.value
        val servicesNeeded = requireTmdb
        _servicesLoading.value = true; _servicesError.value = null; _providers.value = emptyList()
        serviceJob = viewModelScope.launch {
            try {
                supervisorScope {
                    val genres = async { if (mediaType == "all") (repository.discoveryGenres("movie") + repository.discoveryGenres("series")).distinctBy { it.name } else repository.discoveryGenres(type) }
                    if (!servicesNeeded) {
                        try { val result = genres.await(); if (token == serviceGeneration) _genres.value = result }
                        catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { }
                        return@supervisorScope
                    }
                    val regions = async { repository.discoveryRegions() }
                    try {
                        val providers = repository.discoveryProviders(type, region)
                        if (token == serviceGeneration) _providers.value = providers
                    } catch (cancelled: CancellationException) { throw cancelled }
                    catch (error: Exception) { if (token == serviceGeneration) _servicesError.value = error.message ?: "Could not load services." }
                    try { val result = genres.await(); if (token == serviceGeneration) _genres.value = result }
                    catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { }
                    try { val result = regions.await(); if (token == serviceGeneration) _regions.value = result }
                    catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { }
                }
            } finally { if (token == serviceGeneration) _servicesLoading.value = false }
        }
    }
}
