@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
package app.stak.nativeapp.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.catalog.completionFor
import app.stak.nativeapp.data.catalog.discoverMediaTypes
import app.stak.nativeapp.data.catalog.DiscoveryOption
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun DiscoverScreen(
    onOpenTitle: (MediaItem, String) -> Unit,
    sharedScope: SharedTransitionScope?,
    animatedScope: AnimatedVisibilityScope?,
    initialQuery: String,
    watchIds: Set<String> = emptySet(),
    viewModel: DiscoverViewModel = viewModel(),
    explore: DiscoverExploreViewModel = viewModel(),
    deckModel: DiscoverDeckViewModel = viewModel(),
    listsModel: ListsViewModel = viewModel(),
    onOpenPerson: (String) -> Unit = {},
    onOpenService: (DiscoveryOption) -> Unit = {},
) {
    val region by explore.region.collectAsState()
    val regions by explore.regions.collectAsState()
    val browsing by explore.browsing.collectAsState()
    val browseState by explore.browse.collectAsState()
    val options by explore.filterOptions.collectAsState()
    val myServices by explore.yourServices.collectAsState()
    val query by viewModel.query.collectAsState()
    val recent by viewModel.recent.collectAsState()
    val deck by deckModel.state.collectAsState()
    val lists by listsModel.state.collectAsState()
    val previews by listsModel.previews.collectAsState()

    var typed by rememberSaveable { mutableStateOf(query) }
    var collections by rememberSaveable { mutableStateOf(false) }
    var filterOpen by remember { mutableStateOf(false) }
    var regionOpen by remember { mutableStateOf(false) }
    val searching = typed.isNotBlank()
    val reduced = LocalReducedMotion.current
    val states = rememberSaveableStateHolder()

    fun clearSearch() {
        typed = ""
        viewModel.clearSearch()
    }
    fun submitSearch(value: String) {
        val trimmed = value.trim()
        if (trimmed.isBlank()) return
        typed = trimmed
        viewModel.rememberSearch(trimmed)
        if (viewModel.query.value.isBlank()) viewModel.search(trimmed) else viewModel.setQuery(trimmed)
    }
    fun leaveSearchOrBrowse() {
        when {
            collections -> if (lists.selected != null) listsModel.back() else collections = false
            searching -> clearSearch()
            browsing -> explore.closeBrowse()
        }
    }

    LaunchedEffect(query) {
        if (typed != query && typed.isBlank()) typed = query
    }
    LaunchedEffect(typed) {
        if (typed.isBlank()) {
            if (viewModel.query.value.isNotBlank()) viewModel.clearSearch()
            return@LaunchedEffect
        }
        if (typed == viewModel.query.value) return@LaunchedEffect
        delay(300)
        if (viewModel.query.value.isBlank()) viewModel.search(typed) else viewModel.setQuery(typed)
    }
    val completion by produceState<String?>(null, typed) {
        value = if (typed.length >= 2) withContext(Dispatchers.Default) { completionFor(typed) } else null
    }
    val ghost = completion?.takeIf { it.length > typed.length && it.startsWith(typed, ignoreCase = true) }?.substring(typed.length)

    LaunchedEffect(initialQuery) {
        if (initialQuery.isNotBlank()) {
            typed = initialQuery
            viewModel.search(initialQuery)
        }
    }
    LaunchedEffect(region, searching, browsing, collections) {
        if (!searching && !browsing && !collections) deckModel.load("all", region)
    }

    BackHandler(collections) { if (lists.selected != null) listsModel.back() else collections = false }
    BackHandler(browsing && !searching && !collections) { explore.closeBrowse() }
    BackHandler(searching && !collections) { clearSearch() }

    val mode = when {
        collections -> "lists"
        searching -> "search"
        browsing -> "browse"
        else -> "home"
    }
    val filterDot = !searching && browseState.filters.activeCount() > 0

    Column(Modifier.fillMaxSize().testTag("discover-remake")) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (mode != "home") {
                StakIconButton({ leaveSearchOrBrowse() }) {
                    Icon(
                        Lucide.ChevronRight, "Back to discovery",
                        Modifier.size(18.dp).graphicsLayer { rotationZ = 180f }, tint = StakText,
                    )
                }
            }
            StakPageHeader(
                when (mode) {
                    "lists" -> "Collections"
                    "browse" -> "Browse"
                    else -> "Discover"
                },
                modifier = Modifier.weight(1f),
            )
            if (mode == "home") {
                val regionLabel = (regions.find { it.id == region }?.name ?: region).uppercase()
                Text(
                    "$regionLabel ▾",
                    fontFamily = TextFont, fontSize = 9.sp, letterSpacing = .8.sp, color = StakTextMuted, maxLines = 1,
                    modifier = Modifier.heightIn(min = 40.dp)
                        .clickable(role = Role.Button) { regionOpen = true }
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                )
            }
            if (mode != "lists" && !searching) {
                StakIconButton({ filterOpen = true }) {
                    Icon(Lucide.Sliders, "Discovery filters", Modifier.size(20.dp), tint = if (filterDot) StakAccentInk else StakText)
                    if (filterDot) Box(
                        Modifier.align(Alignment.TopEnd).padding(8.dp).size(5.dp)
                            .background(StakAccent, RoundedCornerShape(5.dp))
                    )
                }
            }
        }
        if (mode != "lists") {
            Box(Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp)) {
                StakToolRow(
                    query = typed,
                    onQuery = { typed = it },
                    placeholder = "Movie, series or IMDb ID",
                    ghost = ghost,
                    onSubmit = {
                        val final = completion?.takeIf { it.startsWith(typed, ignoreCase = true) } ?: typed
                        submitSearch(final)
                    },
                )
            }
            AnimatedVisibility(
                visible = mode == "home" && recent.isNotEmpty(),
                enter = if (reduced) EnterTransition.None else fadeIn(tween(StakMotion.Quick)) + expandVertically(tween(StakMotion.Quick)),
                exit = if (reduced) ExitTransition.None else fadeOut(tween(StakMotion.Quick)) + shrinkVertically(tween(StakMotion.Quick)),
            ) {
                Box(Modifier.padding(horizontal = 16.dp).padding(bottom = 4.dp)) {
                    SearchRecentRow(
                        recent,
                        { value -> submitSearch(value) },
                        { viewModel.removeRecent(it) },
                    )
                }
            }
        }
        AnimatedContent(
            targetState = mode,
            modifier = Modifier.weight(1f),
            transitionSpec = {
                fadeIn(tween(if (reduced) StakMotion.Quick else StakMotion.Standard)) togetherWith
                    fadeOut(tween(if (reduced) StakMotion.Quick else StakMotion.Quick))
            },
            label = "discover-mode",
        ) { target ->
            states.SaveableStateProvider(target) {
                when (target) {
                    "lists" -> ListsScreen(onOpenTitle, sharedScope, animatedScope, watchIds, listsModel)
                    "search" -> DiscoverSearchResults(
                        vm = viewModel,
                        onOpen = onOpenTitle,
                        watchIds = watchIds,
                        onReset = { clearSearch() },
                        onOpenPerson = onOpenPerson,
                        queryText = typed,
                    )
                    "browse" -> DiscoverGrid(
                        state = browseState,
                        watchIds = watchIds,
                        onOpen = onOpenTitle,
                        onRetry = explore::retry,
                        onLoadMore = explore::loadMore,
                        onReset = explore::resetFilters,
                        emptyTitle = "No matching titles",
                        emptyBody = "Try other filters or reset them.",
                        shared = sharedScope,
                        animated = animatedScope,
                        header = {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                StakSegments(
                                    discoverMediaTypes,
                                    browseState.filters.type,
                                    { explore.applyFilters(browseState.filters.copy(type = it)) },
                                )
                                DiscoverControlsRow(
                                    filters = browseState.filters,
                                    providers = options.services,
                                    countText = "${browseState.items.size} TITLES",
                                    onOpenFilters = { filterOpen = true },
                                    onSort = { explore.applyFilters(browseState.filters.copy(sort = it)) },
                                    onClearFilter = explore::clearFilter,
                                )
                            }
                        },
                    )
                    else -> DiscoverHome(
                        explore = explore,
                        deck = deck,
                        lists = lists,
                        previews = previews,
                        onOpenTitle = onOpenTitle,
                        onOpenService = onOpenService,
                        onBrowse = { explore.openBrowse() },
                        onCollections = { collections = true },
                        onList = { list -> listsModel.open(list); collections = true },
                        onSave = listsModel::toggleSaved,
                        previewList = { list -> listsModel.preview(list) },
                        onRetryDeck = { deckModel.load("all", region, true) },
                        onRetryLists = { listsModel.reload() },
                        shared = sharedScope,
                        animated = animatedScope,
                        watchIds = watchIds,
                    )
                }
            }
        }
    }

    if (filterOpen) {
        DiscoverFilterSheet(
            initial = browseState.filters,
            options = options,
            region = region,
            myServices = myServices,
            onDismiss = { filterOpen = false },
            onApply = { filterOpen = false; explore.applyFilters(it) },
        )
    }
    if (regionOpen) {
        RegionSheet(
            region = region,
            regions = regions,
            onSelect = { explore.setRegion(it); regionOpen = false },
            onDismiss = { regionOpen = false },
        )
    }
}

@Composable
private fun DiscoverSearchResults(
    vm: DiscoverViewModel,
    onOpen: (MediaItem, String) -> Unit,
    watchIds: Set<String>,
    onReset: () -> Unit,
    onOpenPerson: (String) -> Unit,
    queryText: String,
) {
    val titles by vm.items.collectAsState()
    val loading by vm.loading.collectAsState()
    val more by vm.loadingMore.collectAsState()
    val people by vm.people.collectAsState()
    val error by vm.error.collectAsState()
    val partial by vm.partialErrors.collectAsState()
    val page by vm.page.collectAsState()
    val pages by vm.totalPages.collectAsState()
    val first = titles.firstOrNull()
    var tab by rememberSaveable { mutableStateOf("titles") }
    LaunchedEffect(queryText) { if (tab != "titles") tab = "titles" }
    fun open(media: MediaItem) {
        vm.rememberSearch(queryText)
        onOpen(media, "search-${media.type}-${media.mediaKey}")
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("discover-results"),
        contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 120.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item(key = "results-head") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StakSegments(
                    listOf("titles" to "TITLES ${titles.size}", "people" to "PEOPLE ${people.size}"),
                    tab,
                    { tab = it },
                )
            }
        }
        if (tab == "people") {
            if (people.isEmpty()) {
                if (loading) items(4) { SearchSkeleton() }
                else item(key = "people-empty") {
                    StakState("No people found", "Try a full name or a different spelling.", "Clear search", onAction = onReset)
                }
            } else {
                item(key = "people") { SearchPeopleRows(people.take(12)) { onOpenPerson(it.id) } }
            }
        } else {
            if (error != null) item(key = "err") {
                InlineRetry(error.orEmpty()) { if (titles.isEmpty()) vm.load() else vm.loadMore() }
            }
            if (partial.isNotEmpty()) item(key = "partial") {
                InlineRetry("Some titles could not load.") { vm.load() }
            }
            if (first != null) {
                item(key = "top") { SearchTopResult(first) { open(first) } }
                if (titles.size > 1) {
                    item(key = "titles-head") { SearchLabel("TITLES ${titles.size}") }
                    items(titles.drop(1), key = { "${it.type}:${it.mediaKey}" }) { media ->
                        SearchResultRow(media, stakItemMotion()) { open(media) }
                    }
                }
            } else if (loading) {
                items(6) { SearchSkeleton() }
            }
            if (!loading && titles.isEmpty() && error == null) item(key = "empty") {
                StakState("No matching titles", "Try another search or fewer filters.", "Clear search", onAction = onReset)
            }
            if (page < pages && titles.isNotEmpty()) item(key = "more") {
                StakButton(
                    if (more) "Loading…" else "Load more",
                    vm::loadMore,
                    Modifier.fillMaxWidth().padding(top = 12.dp),
                    enabled = !loading && !more,
                )
            }
        }
    }
}
