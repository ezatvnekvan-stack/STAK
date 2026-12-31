package app.stak.nativeapp.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.stak.nativeapp.data.catalog.DiscoverFilters
import app.stak.nativeapp.data.catalog.DiscoveryOption
import app.stak.nativeapp.data.catalog.KnownTitles
import app.stak.nativeapp.data.net.DiscoverCatalog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One streaming service's catalogue, locked to that provider's filter scope. */
class StreamingServiceViewModel(
    providerName: String,
    providerIds: String,
    private val region: String,
    known: KnownTitles,
    private val catalog: DiscoverCatalog = DiscoverCatalog(),
) : ViewModel() {
    private val locked = providerIds.split('|').filter { it.matches(Regex("\\d+")) }.toSet()
    private val initial = DiscoverFilters(type = "series", services = locked)
    private val controller = DiscoverBrowseController(
        scope = viewModelScope,
        source = catalog,
        region = { region },
        defaultFilters = initial,
        initialFilters = initial,
        lockedServices = locked,
    )
    val state: StateFlow<DiscoverBrowseState> = controller.state

    private val _options = MutableStateFlow(
        DiscoverFilterOptions(services = listOf(DiscoveryOption(providerIds, providerName)))
    )
    val options: StateFlow<DiscoverFilterOptions> = _options

    init {
        controller.setKnownTitles(known)
        controller.start()
        viewModelScope.launch {
            val (tv, movie) = runCatching { catalog.genres() }.getOrDefault(emptyList<DiscoveryOption>() to emptyList())
            val movieRatings = runCatching { catalog.certifications("movie", region) }.getOrDefault(emptyList())
            val tvRatings = runCatching { catalog.certifications("series", region) }.getOrDefault(emptyList())
            _options.update {
                it.copy(tvGenres = tv, movieGenres = movie, movieRatings = movieRatings, tvRatings = tvRatings)
            }
        }
    }

    fun applyFilters(filters: DiscoverFilters) = controller.apply(filters)
    fun clearFilter(key: String) = controller.clearFilter(key)
    fun resetFilters() = controller.reset()
    fun loadMore() = controller.loadMore()
    fun retry() = controller.retry()
}
