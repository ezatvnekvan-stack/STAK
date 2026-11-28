@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
package app.stak.nativeapp.ui.screens

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.*
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import app.stak.nativeapp.data.catalog.completionFor
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.net.text

@Composable
fun SearchScreen(viewModel: DiscoverViewModel, onOpenTitle: (MediaItem, String) -> Unit, watchIds: Set<String>, sharedScope: SharedTransitionScope?, animatedScope: AnimatedVisibilityScope?, onBack:()->Unit={}, onOpenPerson:(String)->Unit={}) {
    val query by viewModel.query.collectAsState(); val items by viewModel.items.collectAsState()
    val people by viewModel.people.collectAsState()
    val loading by viewModel.loading.collectAsState(); val error by viewModel.error.collectAsState()
    val page by viewModel.page.collectAsState(); val pages by viewModel.totalPages.collectAsState()
    val filters by viewModel.filters.collectAsState(); val genres by viewModel.genres.collectAsState()
    val notice by viewModel.notice.collectAsState(); val ratingErrors by viewModel.ratingErrors.collectAsState()
    val partial by viewModel.partialErrors.collectAsState(); val loadingMore by viewModel.loadingMore.collectAsState()
    val browsing by viewModel.browsing.collectAsState()
    var tab by rememberSaveable { mutableStateOf("titles") }
    LaunchedEffect(query) { if (tab != "titles") tab = "titles" }
    var showFilters by remember { mutableStateOf(false) }; var suggesting by remember { mutableStateOf(false) }
    val chips = filters.chips(genres)
    LazyVerticalGrid(columns = GridCells.Fixed(3), contentPadding = PaddingValues(16.dp,20.dp,16.dp,120.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxSize()) {
        item(key = "search-header", span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Row(verticalAlignment=Alignment.CenterVertically){StakIconButton(onBack){Icon(Lucide.ChevronRight,"Back",tint=StakText,modifier=Modifier.size(18.dp).graphicsLayer{rotationZ=180f})};StakPageHeader("Search")}
                Spacer(Modifier.height(12.dp))
                val completion = remember(query) { if (query.length >= 2) completionFor(query) else null }
                val ghost = completion?.takeIf { it.length > query.length && it.startsWith(query, ignoreCase = true) }?.substring(query.length)
                StakToolRow(
                    query=query,
                    onQuery={ suggesting=true; viewModel.setQuery(it) },
                    placeholder="Movie, series or IMDb ID",
                    onFilters={ showFilters = true },
                    filterActive=chips.isNotEmpty(),
                    ghost=ghost,
                    onSubmit={
                        if (completion != null) { suggesting=false; viewModel.setQuery(completion) }
                        else { suggesting=false; viewModel.setQuery(query) }
                    }
                )
                Spacer(Modifier.height(16.dp))
                if(suggesting && query.isNotBlank() && items.isNotEmpty()) {
                    LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                        items(items.take(3),key={"${it.type}:${it.mediaKey}"}) { item ->
                            Text(item.name,fontFamily=SpaceMonoFont,fontSize=10.sp,color=StakText,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.widthIn(max=304.dp).heightIn(min=40.dp).border(1.dp,Color.White.copy(alpha=.18f),RoundedCornerShape(7.dp)).clickable{suggesting=false;onOpenTitle(item,"suggest-${item.mediaKey}")}.padding(horizontal=10.dp,vertical=8.dp))
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                }
                if(notice!=null) { Text(notice.orEmpty(),fontFamily=SpaceMonoFont,fontSize=10.5.sp,lineHeight=17.sp,color=StakTextMuted);Spacer(Modifier.height(12.dp)) }
                if(chips.isNotEmpty()) {
                    LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) { items(chips,key={it.first}) { (id,label)->if(id=="certification")CertificationFilterChip(label){viewModel.clearFilter(id)}else StakButton("$label ×",{viewModel.clearFilter(id)},compact=true) } }
                    Spacer(Modifier.height(12.dp))
                }
                if(browsing) Text(if(query.isBlank()) "${items.size} TITLES" else "RESULTS · ${items.size}",fontFamily=SpaceMonoFont,fontSize=9.5.sp,letterSpacing=1.sp,color=StakTextMuted)
                if(people.isNotEmpty()){Spacer(Modifier.height(8.dp));StakSegments(listOf("titles" to "TITLES ${items.size}","people" to "PEOPLE ${people.size}"),tab,{tab=it})}
            }
        }
        if(tab=="people") item(key="search-people",span={GridItemSpan(maxLineSpan)}) {
            Spacer(Modifier.height(6.dp))
            SearchPeopleRows(people){ onOpenPerson(it.id) }
            Spacer(Modifier.height(10.dp))
        }
        if(tab=="titles"&&error!=null) item(span={GridItemSpan(maxLineSpan)}) { InlineRetry(error.orEmpty()) { if(items.isEmpty())viewModel.load() else viewModel.loadMore() } }
        if(tab=="titles"&&partial.isNotEmpty()) item(span={GridItemSpan(maxLineSpan)}) { InlineRetry(partial.joinToString(" · "),"Retry missing results") { viewModel.load() } }
        if(tab=="titles"&&ratingErrors>0) item(span={GridItemSpan(maxLineSpan)}) { InlineRetry("Some ratings could not be checked.","Retry ratings") { viewModel.load() } }
        if(tab=="titles"&&loading && items.isEmpty()) items(8) { ShimmerBox(Modifier.fillMaxWidth().aspectRatio(2f/3f),corner=3) }
        else {
            items(if(tab=="titles")items else emptyList(),key={"${it.type}:${it.mediaKey}"},contentType={"poster"}) { item ->
                val key="search-${item.type}-${item.mediaKey}"
                Box(stakItemMotion()){
                    StakPosterTile(
                        poster=item.poster,
                        title=item.name,
                        meta=listOfNotNull(item.year,if(item.isSeries)"Series" else "Movie").joinToString(" · "),
                        watched=item.mediaKey in watchIds || item.id in watchIds,
                        progress=0f,
                        onClick={suggesting=false;onOpenTitle(item,key)},
                        artworkModifier=Modifier.stakSharedElement(sharedScope,animatedScope,key)
                    )
                }
            }
            if(tab=="titles"&&browsing && !loading && error==null && items.isEmpty()) item(span={GridItemSpan(maxLineSpan)}) {
                StakState("No results","Try another term or loosen the filters.","Clear filters",onAction={viewModel.resetFilters()})
            }
        }
        if(tab=="titles"&&page<pages && items.isNotEmpty()) item(span={GridItemSpan(maxLineSpan)}) { StakButton(if(loadingMore)"Loading…" else "Load more",{viewModel.loadMore()},Modifier.fillMaxWidth(),enabled=!loadingMore && !loading) }
    }
    if(showFilters) SearchFilterSheet(filters,genres,{showFilters=false}) { if(viewModel.applyFilters(it))showFilters=false }
}
