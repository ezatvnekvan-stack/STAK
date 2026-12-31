package app.stak.nativeapp.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.catalog.DiscoverFilters
import app.stak.nativeapp.data.catalog.DiscoverFiltersCodec
import app.stak.nativeapp.data.catalog.DiscoveryOption
import app.stak.nativeapp.data.catalog.KnownTitles
import app.stak.nativeapp.data.catalog.SelectedService
import app.stak.nativeapp.data.catalog.StreamingServicesCodec
import app.stak.nativeapp.data.catalog.combinedProviderIds
import app.stak.nativeapp.data.net.DiscoverCatalog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ServicesNewShelf(
    val loading: Boolean = false,
    val items: List<MediaItem> = emptyList(),
    val error: String? = null,
)

data class DiscoverFilterOptions(
    val services: List<DiscoveryOption> = emptyList(),
    val tvGenres: List<DiscoveryOption> = emptyList(),
    val movieGenres: List<DiscoveryOption> = emptyList(),
    val movieRatings: List<String> = emptyList(),
    val tvRatings: List<String> = emptyList(),
) {
    val genreNames: List<String>
        get() = (tvGenres + movieGenres).map { it.name }.filter { it.isNotBlank() }.distinct().sorted()
}

class DiscoverExploreViewModel(
    private val catalog: DiscoverCatalog = DiscoverCatalog(),
) : ViewModel() {
    private val savedFilters = runCatching { DiscoverFiltersCodec.decode(NativeRuntime.settings.discoverFiltersJson) }.getOrDefault(DiscoverFilters())
    private val _region = MutableStateFlow(
        runCatching { NativeRuntime.settings.discoverRegion }.getOrDefault("HU").let { if (it.matches(Regex("[A-Z]{2}"))) it else "HU" }
    )
    val region: StateFlow<String> = _region

    private val _browsing = MutableStateFlow(false)
    val browsing: StateFlow<Boolean> = _browsing

    private val controller = DiscoverBrowseController(
        scope = viewModelScope,
        source = catalog,
        region = { _region.value },
        defaultFilters = DiscoverFilters(),
        initialFilters = savedFilters,
        onFiltersChanged = { filters ->
            runCatching { NativeRuntime.settings.discoverFiltersJson = DiscoverFiltersCodec.encode(filters) }
        },
    )
    val browse: StateFlow<DiscoverBrowseState> = controller.state

    private val _services = MutableStateFlow<List<DiscoveryOption>>(emptyList())
    val services: StateFlow<List<DiscoveryOption>> = _services
    private val _servicesLoading = MutableStateFlow(false)
    val servicesLoading: StateFlow<Boolean> = _servicesLoading
    private val _servicesError = MutableStateFlow<String?>(null)
    val servicesError: StateFlow<String?> = _servicesError
    private val _regions = MutableStateFlow(listOf(DiscoveryOption(_region.value, _region.value)))
    val regions: StateFlow<List<DiscoveryOption>> = _regions
    private val _filterOptions = MutableStateFlow(DiscoverFilterOptions())
    val filterOptions: StateFlow<DiscoverFilterOptions> = _filterOptions

    private val _yourServices = MutableStateFlow(
        runCatching { StreamingServicesCodec.decode(NativeRuntime.settings.streamingServicesJson) }.getOrDefault(emptyList())
    )
    val yourServices: StateFlow<List<SelectedService>> = _yourServices
    private val _editingServices = MutableStateFlow(false)
    val editingServices: StateFlow<Boolean> = _editingServices
    private val _newOnServices = MutableStateFlow(ServicesNewShelf())
    val newOnServices: StateFlow<ServicesNewShelf> = _newOnServices

    private var servicesJob: Job? = null
    private var regionsJob: Job? = null
    private var newOnJob: Job? = null
    private var servicesGeneration = 0
    private var newOnGeneration = 0

    init {
        refreshServices()
        loadRegions()
        reloadNewOnServices()
    }

    fun setEditingServices(value: Boolean) { _editingServices.value = value }

    fun toggleService(option: DiscoveryOption) {
        val ids = option.id.split('|').filter { it.matches(Regex("\\d+")) }.toSet()
        if (ids.isEmpty()) return
        val existing = _yourServices.value
        val match = existing.firstOrNull { service -> service.providerIds.split('|').any { it in ids } }
        if (match != null) persistServices(existing - match)
        else if (existing.size < 12) persistServices(existing + SelectedService(option.id, option.name))
    }

    fun removeService(providerIds: String) {
        persistServices(_yourServices.value.filterNot { it.providerIds == providerIds })
    }

    private fun persistServices(next: List<SelectedService>) {
        _yourServices.value = next
        runCatching { NativeRuntime.settings.streamingServicesJson = if (next.isEmpty()) null else StreamingServicesCodec.encode(next) }
        reloadNewOnServices()
    }

    fun setRegion(value: String) {
        if (!value.matches(Regex("[A-Z]{2}")) || value == _region.value) return
        _region.value = value
        runCatching { NativeRuntime.settings.discoverRegion = value }
        refreshServices()
        reloadNewOnServices()
        controller.refreshIfStarted()
    }

    fun loadRegions() {
        regionsJob?.cancel()
        regionsJob = viewModelScope.launch {
            runCatching { catalog.regions() }.onSuccess { list ->
                if (list.isNotEmpty()) _regions.value = list
            }
        }
    }

    fun refreshServices() {
        val token = ++servicesGeneration
        servicesJob?.cancel()
        val region = _region.value
        _servicesLoading.value = true
        _servicesError.value = null
        servicesJob = viewModelScope.launch {
            try {
                val services = async { runCatching { catalog.services(region) } }
                val genres = async { runCatching { catalog.genres() } }
                val movieRatings = async { runCatching { catalog.certifications("movie", region) } }
                val tvRatings = async { runCatching { catalog.certifications("series", region) } }
                val serviceResult = services.await()
                val genreResult = genres.await()
                val movieRatingList = movieRatings.await().getOrDefault(emptyList())
                val tvRatingList = tvRatings.await().getOrDefault(emptyList())
                if (token != servicesGeneration) return@launch
                if (serviceResult.isSuccess) {
                    _services.value = serviceResult.getOrDefault(emptyList())
                } else {
                    _services.value = emptyList()
                    _servicesError.value = serviceResult.exceptionOrNull()?.message ?: "Could not load streaming services."
                }
                val (tv, movie) = genreResult.getOrDefault(emptyList<DiscoveryOption>() to emptyList())
                _filterOptions.value = DiscoverFilterOptions(
                    services = _services.value,
                    tvGenres = tv,
                    movieGenres = movie,
                    movieRatings = movieRatingList,
                    tvRatings = tvRatingList,
                )
            } finally {
                if (token == servicesGeneration) _servicesLoading.value = false
            }
        }
    }

    fun reloadNewOnServices() {
        val selected = _yourServices.value
        val ids = combinedProviderIds(selected)
        val token = ++newOnGeneration
        newOnJob?.cancel()
        if (ids.isBlank()) {
            _newOnServices.value = ServicesNewShelf()
            return
        }
        val region = _region.value
        _newOnServices.value = ServicesNewShelf(loading = true)
        newOnJob = viewModelScope.launch {
            try {
                val filters = DiscoverFilters(
                    type = "series",
                    services = ids.split('|').toSet(),
                    sort = "newest",
                    releasedOnly = true,
                )
                val result = withContext(Dispatchers.IO) {
                    catalog.discoverPage("series", filters, region, 1, KnownTitles())
                }
                if (token == newOnGeneration) _newOnServices.value = ServicesNewShelf(items = result.items.take(12))
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) {
                if (token == newOnGeneration) _newOnServices.value = ServicesNewShelf(error = error.message ?: "New releases could not be loaded.")
            }
        }
    }

    fun openBrowse() {
        _browsing.value = true
        controller.start()
    }

    fun closeBrowse() { _browsing.value = false }

    fun applyFilters(filters: DiscoverFilters) {
        _browsing.value = true
        controller.apply(filters)
    }

    fun clearFilter(key: String) = controller.clearFilter(key)
    fun resetFilters() = controller.reset()
    fun loadMore() = controller.loadMore()
    fun retry() = controller.retry()
    fun setKnownTitles(known: KnownTitles) = controller.setKnownTitles(known)
}
