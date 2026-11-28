@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
package app.stak.nativeapp.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.*
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import app.stak.nativeapp.data.catalog.SearchIndex
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.net.text
import app.stak.nativeapp.data.tracking.filterSavedTitles
import app.stak.nativeapp.data.tracking.WatchlistPreferences

@Composable fun WatchlistScreen(onOpenTitle:(MediaItem,String)->Unit,onBrowseDiscover:()->Unit,viewModel:WatchlistViewModel,sharedScope:SharedTransitionScope?,animatedScope:AnimatedVisibilityScope?,watchedIds:Set<String> = emptySet()) {
    val all by viewModel.items.collectAsState();val prefs by viewModel.preferences.collectAsState();val busy by viewModel.busy.collectAsState();val error by viewModel.error.collectAsState()
    val cached by viewModel.cached.collectAsState();val checking by viewModel.checking.collectAsState();val failures by viewModel.cacheFailures.collectAsState();val ratingsLoading by viewModel.ratingsLoading.collectAsState()
    val torboxKey=NativeRuntime.settings.torboxKey.orEmpty();val effective=prefs.copy(cachedOnly=prefs.cachedOnly&&torboxKey.isNotBlank())
    var filters by remember{mutableStateOf(false)};var remove by remember{mutableStateOf<MediaItem?>(null)}
    val identities=all.map{"${it.type}:${it.mediaKey}"}
    LaunchedEffect(all){if(all.isNotEmpty())kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default){SearchIndex.updateWatchlist(all)}}
    LaunchedEffect(identities,torboxKey,effective.cachedOnly){viewModel.checkCache(all,torboxKey,effective.cachedOnly)}
    LaunchedEffect(identities,prefs.sort){if(prefs.sort=="rating")viewModel.loadRatings(all)}
    val shown=remember(all,effective,watchedIds,cached){filterSavedTitles(all,effective,watchedIds,cached)}
    val grid=rememberLazyGridState()
    LazyVerticalGrid(columns=GridCells.Fixed(if(prefs.layout=="list")1 else 3),state=grid,modifier=Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp,22.dp,16.dp,120.dp),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalArrangement=Arrangement.spacedBy(18.dp)) {
        item(span={GridItemSpan(maxLineSpan)}) {
            Column {
                StakPageHeader("Watchlist",trailing={IconButton(onClick={viewModel.refresh();viewModel.checkCache(all,torboxKey,effective.cachedOnly);if(prefs.sort=="rating")viewModel.loadRatings(all)}){Icon(Lucide.Refresh,"Refresh watchlist",tint=StakText,modifier=Modifier.size(17.dp))}})
                Spacer(Modifier.height(2.dp));WatchlistSummary(all.count{!it.isSeries},all.count{it.isSeries})
                Spacer(Modifier.height(10.dp))
                StakToolRow(
                    query=prefs.query,
                    onQuery={viewModel.preferences(prefs.copy(query=it))},
                    placeholder="Search watchlist",
                    onFilters={filters=true},
                    trailingLabel=if(prefs.layout=="list")"LIST" else "GRID",
                    trailingIcon=if(prefs.layout=="list")Lucide.List else Lucide.Grid,
                    onTrailing={viewModel.preferences(prefs.copy(layout=if(prefs.layout=="list")"grid" else "list"))}
                )
                Spacer(Modifier.height(8.dp));MediaTypeSelector(listOf("all" to "All","movie" to "Movies","series" to "Series"),prefs.type,{viewModel.preferences(prefs.copy(type=it))},Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                StakCountLine("${shown.size} titles",when(prefs.sort){"year"->"Newest year";"rating"->"IMDb rating";"name"->"Title A–Z";else->"Date added"})
                if(prefs.hideWatched)Text("Unwatched only",fontFamily=SpaceMonoFont,fontSize=10.sp,color=StakTextMuted)
                if(effective.cachedOnly)Text("Cache filter active",fontFamily=SpaceMonoFont,fontSize=10.sp,color=StakTextMuted)
                if(checking)Text("Checking cached sources…",fontFamily=SpaceMonoFont,fontSize=10.sp,color=StakTextMuted)
                if(ratingsLoading)Text("Loading IMDb ratings…",fontFamily=SpaceMonoFont,fontSize=10.sp,color=StakTextMuted)
                if(failures>0){Text("Some cache checks failed. Unknown titles are excluded.",fontFamily=SpaceMonoFont,fontSize=11.sp,color=StakTextMuted);StakButton("Retry cache checks",{viewModel.checkCache(all,torboxKey,effective.cachedOnly)})}
                error?.let{InlineRetry(it){viewModel.refresh()}}
            }
        }
        if(shown.isEmpty()&&!checking)item(span={GridItemSpan(maxLineSpan)}) {
            StakState(
                if(all.isEmpty())"Your next watch starts here" else "No matching titles",
                if(all.isEmpty())"Save a movie or series from Discover to keep it here." else "Try another search or clear the filters.",
                if(all.isEmpty())"Browse Discover" else "Clear filters",
                onAction={if(all.isEmpty())onBrowseDiscover() else viewModel.preferences(WatchlistPreferences())}
            )
        }
        items(shown,key={"${it.type}:${it.mediaKey}"},contentType={prefs.layout}){item->
            val key="watchlist-${item.type}-${item.mediaKey}";val display=item.copy(watched=item.mediaKey in watchedIds)
            Box(stakItemMotion()) {
                if(prefs.layout=="list")LibraryMediaRow(display,{onOpenTitle(item,key)})
                else StakPosterTile(
                    poster=display.poster,
                    title=display.name,
                    meta=listOfNotNull(display.year,if(display.isSeries)"Series" else "Movie").joinToString(" · "),
                    watched=display.watched,
                    progress=display.progress,
                    onClick={onOpenTitle(item,key)},
                    artworkModifier=Modifier.stakSharedElement(sharedScope,animatedScope,key)
                )
            }
        }
    }
    if(filters)PopupCard(onDismiss={filters=false}){
        Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=Arrangement.spacedBy(0.dp)) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Text("Watchlist filters",Modifier.weight(1f),fontFamily=DotoFont,fontWeight=androidx.compose.ui.text.font.FontWeight.Bold,fontSize=18.sp,color=StakText)
                StakIconButton({filters=false}){Icon(Lucide.X,"Close filters",tint=StakText,modifier=Modifier.size(18.dp))}
            }
            Spacer(Modifier.height(6.dp))
            StakChoiceRow("Sort by",prefs.sort,listOf("added" to "Date added","year" to "Year","rating" to "IMDb rating","name" to "Name"),{viewModel.preferences(prefs.copy(sort=it))})
            StakSheetRow("Hide watched",trailing={Switch(prefs.hideWatched,{viewModel.preferences(prefs.copy(hideWatched=it))})})
            StakSheetRow("Has a cached source",trailing={Switch(effective.cachedOnly,{viewModel.preferences(prefs.copy(cachedOnly=it))},enabled=torboxKey.isNotBlank())})
            if(torboxKey.isBlank())Text("Connect TorBox to check cached sources.",fontFamily=SpaceMonoFont,fontSize=10.5.sp,lineHeight=16.sp,color=StakTextMuted,modifier=Modifier.padding(vertical=10.dp))
            if(prefs.sort=="rating"&&!NativeRuntime.settings.ratingImdbEnabled)Text("IMDb scores are turned off in Metadata & ratings.",fontFamily=SpaceMonoFont,fontSize=10.5.sp,lineHeight=16.sp,color=StakTextMuted,modifier=Modifier.padding(vertical=8.dp))
            PopupDivider()
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                StakButton("Reset",{viewModel.preferences(WatchlistPreferences())},Modifier.weight(1f),compact=true)
                StakButton("Done",{filters=false},Modifier.weight(1f),compact=true)
            }
        }
    }
    remove?.let{item->GlassAlertDialog(onDismissRequest={remove=null},containerColor=StakSurface,title={Text("Remove from watchlist?")},text={Text(item.name)},confirmButton={StakButton("Remove",{viewModel.remove(item);remove=null})},dismissButton={StakButton("Cancel",{remove=null})})}
}
