@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
package app.stak.nativeapp.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.catalog.SearchIndex
import app.stak.nativeapp.data.catalog.completionFor
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Search as a result list, not a poster grid: a top result, rows with the facts that matter
 * (year, type, runtime, whether it is already in the library), then people. A blank field shows
 * recent searches, popular titles and library matches, so the screen is useful before typing.
 */
@Composable
fun SearchScreen(viewModel: DiscoverViewModel, onOpenTitle: (MediaItem, String) -> Unit, watchIds: Set<String>, sharedScope: SharedTransitionScope?, animatedScope: AnimatedVisibilityScope?, onBack:()->Unit={}, onOpenPerson:(String)->Unit={}) {
    val query by viewModel.query.collectAsState(); val items by viewModel.items.collectAsState()
    val people by viewModel.people.collectAsState()
    val loading by viewModel.loading.collectAsState(); val error by viewModel.error.collectAsState()
    val page by viewModel.page.collectAsState(); val pages by viewModel.totalPages.collectAsState()
    val filters by viewModel.filters.collectAsState(); val genres by viewModel.genres.collectAsState()
    val notice by viewModel.notice.collectAsState(); val partial by viewModel.partialErrors.collectAsState()
    val loadingMore by viewModel.loadingMore.collectAsState()
    val type by viewModel.type.collectAsState()
    val recent by viewModel.recent.collectAsState(); val popular by viewModel.popular.collectAsState()
    var showFilters by remember { mutableStateOf(false) }
    // Typed text lives here so every keystroke paints at once; the view model hears it after a pause.
    var typed by rememberSaveable { mutableStateOf(query) }
    LaunchedEffect(query) { if (typed != query) typed = query }
    LaunchedEffect(typed) {
        if (typed != query) { delay(300); viewModel.setQuery(typed) }
    }
    val completion by produceState<String?>(null, typed) {
        value = if (typed.length >= 2) withContext(Dispatchers.Default) { completionFor(typed) } else null
    }
    val ghost = completion?.takeIf { it.length > typed.length && it.startsWith(typed, ignoreCase = true) }?.substring(typed.length)
    val chips = filters.chips(genres)
    val zero = typed.isBlank() && chips.isEmpty()
    LaunchedEffect(zero) { if (zero) viewModel.loadPopular() }
    var tab by rememberSaveable { mutableStateOf("titles") }
    LaunchedEffect(typed) { if (tab != "titles") tab = "titles" }
    val libraryNow = SearchIndex.all().filter { SearchIndex.inLibrary(it) }.take(3)
    val reduced = LocalReducedMotion.current
    val thisYear = remember { java.util.Calendar.getInstance().get(java.util.Calendar.YEAR) }
    val yearOptions = remember(thisYear) { listOf("" to "Any year") + (0..9).map { (thisYear - it).toString() to (thisYear - it).toString() } }
    val genreOptions = remember(genres) { listOf("" to "All genres") + genres.map { it.name to it.name } }
    val genreLabel = genres.find { it.id == filters.genre }?.name ?: filters.genre
    fun submit() {
        val final = completion?.takeIf { it.startsWith(typed, ignoreCase = true) } ?: typed
        viewModel.rememberSearch(final); typed = final; viewModel.setQuery(final)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        item(key = "search-head") {
            Column {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    StakIconButton(onBack) { Icon(Lucide.ChevronRight, "Back", tint = StakText, modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = 180f }) }
                    Box(Modifier.weight(1f)) {
                        StakToolRow(
                            query = typed,
                            onQuery = { typed = it },
                            placeholder = "Movies, series, people",
                            onFilters = { showFilters = true },
                            filterActive = chips.isNotEmpty(),
                            ghost = ghost,
                            onSubmit = { submit() }
                        )
                    }
                }
                if (!zero) {
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        StakSortAction(type, listOf("all" to "All", "movie" to "Movies", "series" to "Series"), "Type") { viewModel.setType(it) }
                        StakSortAction(filters.yearFrom, yearOptions, "Year") { viewModel.applyFilters(filters.copy(yearFrom = it, yearTo = it)) }
                        StakSortAction(genreLabel, genreOptions, "Genre") { viewModel.applyFilters(filters.copy(genre = it)) }
                        Spacer(Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    StakSegments(listOf("titles" to "TITLES ${items.size}", "people" to "PEOPLE ${people.size}"), tab, { tab = it })
                }
                androidx.compose.animation.AnimatedVisibility(
                    chips.isNotEmpty(),
                    enter = if (reduced) EnterTransition.None else fadeIn(tween(StakMotion.Quick)) + expandVertically(tween(StakMotion.Quick)),
                    exit = if (reduced) ExitTransition.None else fadeOut(tween(StakMotion.Quick)) + shrinkVertically(tween(StakMotion.Quick))
                ) {
                    Column {
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(chips, key = { it.first }) { (id, label) -> StakButton("$label ×", { viewModel.clearFilter(id) }, compact = true) }
                        }
                    }
                }
                if (notice != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(notice.orEmpty(), fontFamily = TextFont, fontSize = 10.sp, lineHeight = 16.sp, color = StakTextMuted)
                }
                if (loading && items.isEmpty() && !zero) {
                    Spacer(Modifier.height(12.dp))
                    Text("SEARCHING…", fontFamily = TextFont, fontSize = 8.5.sp, letterSpacing = 1.2.sp, color = StakTextMuted)
                }
            }
        }

        if (zero) {
            if (recent.isNotEmpty()) {
                item(key = "recent-head") { SearchLabel("RECENT", "CLEAR") { viewModel.clearRecent() } }
                item(key = "recent-row") {
                    SearchRecentRow(recent, { typed = it; viewModel.rememberSearch(it); viewModel.setQuery(it) }, { viewModel.removeRecent(it) })
                }
            }
            if (popular.isNotEmpty()) {
                item(key = "popular-head") { SearchLabel("POPULAR NOW") }
                items(popular.take(6), key = { "pop-${it.type}:${it.mediaKey}" }) { item ->
                    SearchResultRow(item, stakItemMotion()) { onOpenTitle(item, "search-${item.type}-${item.mediaKey}") }
                }
            }
            if (libraryNow.isNotEmpty()) {
                item(key = "library-head") { SearchLabel("IN YOUR LIBRARY") }
                items(libraryNow, key = { "lib-${it.type}:${it.mediaKey}" }) { item ->
                    SearchResultRow(item, stakItemMotion()) { onOpenTitle(item, "search-${item.type}-${item.mediaKey}") }
                }
            }
            if (recent.isEmpty() && popular.isEmpty() && libraryNow.isEmpty()) {
                item(key = "zero-note") {
                    Text("Search your library and TMDb at once.", fontFamily = TextFont, fontSize = 10.5.sp, color = StakTextMuted, modifier = Modifier.padding(top = 18.dp))
                }
            }
        } else if (tab == "people") {
            if (people.isEmpty()) {
                if (loading) items(4) { SearchSkeleton() }
                else item(key = "people-empty") { StakState("No people found", "Try a full name or a different spelling.", "Clear search", onAction = { typed = ""; viewModel.clearSearch() }) }
            } else {
                item(key = "people") { SearchPeopleRows(people.take(12)) { onOpenPerson(it.id) } }
            }
        } else {
            if (error != null) item(key = "err") { InlineRetry(error.orEmpty()) { if (items.isEmpty()) viewModel.load() else viewModel.loadMore() } }
            if (partial.isNotEmpty()) item(key = "partial") { InlineRetry(partial.joinToString(" · "), "Retry missing results") { viewModel.load() } }
            val first = items.firstOrNull()
            if (first != null) {
                item(key = "top") { SearchTopResult(first) { viewModel.rememberSearch(typed); onOpenTitle(first, "search-${first.type}-${first.mediaKey}") } }
                if (items.size > 1) {
                    item(key = "titles-head") { SearchLabel("TITLES ${items.size}") }
                    items(items.drop(1), key = { "${it.type}:${it.mediaKey}" }) { item ->
                        SearchResultRow(item, stakItemMotion()) { viewModel.rememberSearch(typed); onOpenTitle(item, "search-${item.type}-${item.mediaKey}") }
                    }
                }
            } else if (loading) {
                items(6) { SearchSkeleton() }
            }
            if (!loading && items.isEmpty() && error == null) {
                item(key = "empty") {
                    StakState("No matches", "Try another term or loosen the filters.", "Clear filters", onAction = { viewModel.resetFilters() })
                }
            }
            if (page < pages && items.isNotEmpty()) {
                item(key = "more") {
                    StakButton(if (loadingMore) "Loading…" else "Load more", { viewModel.loadMore() }, Modifier.fillMaxWidth().padding(top = 12.dp), enabled = !loadingMore && !loading)
                }
            }
        }
    }
    if (showFilters) SearchFilterSheet(filters, genres, { showFilters = false }) { if (viewModel.applyFilters(it)) showFilters = false }
}

internal fun searchMeta(item: MediaItem): String = listOfNotNull(
    item.year?.takeIf { it.isNotBlank() },
    if (item.isSeries) "SERIES" else "MOVIE",
    item.runtime?.takeIf { it.isNotBlank() },
).joinToString(" · ")

@Composable internal fun SearchLabel(title: String, action: String? = null, number: Int? = null, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (number != null) {
            Text(number.toString().padStart(2, '0'), fontFamily = TextFont, fontSize = 8.sp, letterSpacing = .8.sp, color = StakTextMuted)
            Spacer(Modifier.width(7.dp))
            Box(Modifier.width(14.dp).height(1.dp).background(Color.White.copy(alpha = .22f)))
            Spacer(Modifier.width(9.dp))
        }
        Text(title, fontFamily = TextFont, fontSize = 8.sp, letterSpacing = 1.3.sp, color = StakTextMuted, modifier = Modifier.weight(1f))
        if (action != null) Text(action, fontFamily = TextFont, fontSize = 8.sp, letterSpacing = 1.2.sp, color = StakTextMuted, modifier = Modifier.clickable { onAction?.invoke() }.padding(4.dp))
    }
}

@Composable internal fun SearchRecentRow(recent: List<String>, onPick: (String) -> Unit, onRemove: (String) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        items(recent, key = { it }) { q ->
            Row(
                Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, Color.White.copy(alpha = .10f), RoundedCornerShape(14.dp)).clickable { onPick(q) }.padding(start = 11.dp, end = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Text(q, fontFamily = TextFont, fontSize = 8.5.sp, color = StakText, maxLines = 1, modifier = Modifier.padding(vertical = 10.dp))
                Box(Modifier.size(24.dp).clip(CircleShape).clickable { onRemove(q) }, contentAlignment = Alignment.Center) {
                    Icon(Lucide.X, "Remove $q", tint = StakTextMuted, modifier = Modifier.size(11.dp))
                }
            }
        }
    }
}

@Composable internal fun SearchResultRow(item: MediaItem, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val inLibrary = item.jellyfinId != null || SearchIndex.inLibrary(item)
    Column(modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            Box(Modifier.size(44.dp, 66.dp).clip(RoundedCornerShape(3.dp)).background(StakSurface).border(1.dp, Color.White.copy(alpha = .10f), RoundedCornerShape(3.dp))) {
                TintedStakArtwork(item.poster, item.name, Modifier.fillMaxSize(), fallbackModel = item.background)
            }
            Column(Modifier.weight(1f)) {
                Text(item.name, fontFamily = TextFont, fontSize = 11.5.sp, color = StakText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Text(searchMeta(item), fontFamily = TextFont, fontSize = 8.5.sp, color = StakTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (inLibrary) {
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.size(4.dp).background(StakSuccess, CircleShape))
                        Text("IN LIBRARY", fontFamily = TextFont, fontSize = 7.sp, letterSpacing = .8.sp, color = StakSuccess)
                    }
                }
            }
            Icon(Lucide.ChevronRight, null, tint = StakTextFaint, modifier = Modifier.size(14.dp))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .10f)))
    }
}

@Composable internal fun SearchTopResult(item: MediaItem, onClick: () -> Unit) {
    val inLibrary = item.jellyfinId != null || SearchIndex.inLibrary(item)
    Column {
        SearchLabel("TOP RESULT")
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).border(1.dp, Color.White.copy(alpha = .10f), RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Box(Modifier.size(52.dp, 78.dp).clip(RoundedCornerShape(3.dp)).background(StakSurface).border(1.dp, Color.White.copy(alpha = .10f), RoundedCornerShape(3.dp))) {
                TintedStakArtwork(item.poster, item.name, Modifier.fillMaxSize(), fallbackModel = item.background)
            }
            Column(Modifier.weight(1f)) {
                Text(item.name, fontFamily = TextFont, fontSize = 13.sp, color = StakText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Text(searchMeta(item), fontFamily = TextFont, fontSize = 8.5.sp, color = StakTextMuted)
                if (inLibrary) {
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.size(4.dp).background(StakSuccess, CircleShape))
                        Text("IN LIBRARY", fontFamily = TextFont, fontSize = 7.sp, letterSpacing = .8.sp, color = StakSuccess)
                    }
                }
                if (!item.overview.isNullOrBlank()) {
                    Spacer(Modifier.height(5.dp))
                    Text(item.overview.orEmpty(), fontFamily = TextFont, fontSize = 8.5.sp, lineHeight = 13.sp, color = StakTextMuted, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable internal fun SearchSkeleton() {
    Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
        ShimmerBox(Modifier.size(44.dp, 66.dp), corner = 3)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ShimmerBox(Modifier.fillMaxWidth(.6f).height(10.dp), corner = 2)
            ShimmerBox(Modifier.fillMaxWidth(.4f).height(8.dp), corner = 2)
        }
    }
}
