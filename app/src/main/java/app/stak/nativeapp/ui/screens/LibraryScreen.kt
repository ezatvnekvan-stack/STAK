@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class,androidx.compose.foundation.ExperimentalFoundationApi::class)
package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.*
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import app.stak.nativeapp.data.catalog.SearchIndex
import app.stak.nativeapp.data.library.filterJellyfinLibrary
import app.stak.nativeapp.data.library.groupJellyfinVersions
import app.stak.nativeapp.data.library.LibraryFilters
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.net.text
import app.stak.nativeapp.data.tracking.jellyfinScope
import app.stak.nativeapp.data.library.TorviaLibrary

@Composable fun LibraryScreen(
    onOpenTitle:(MediaItem,String)->Unit,onOpenTorBox:()->Unit,connected:Boolean,onOpenAccount:()->Unit,
    viewModel:JellyfinViewModel,sharedScope:SharedTransitionScope?,animatedScope:AnimatedVisibilityScope?,browser:JellyfinBrowserViewModel=androidx.lifecycle.viewmodel.compose.viewModel(),scanModel:LibraryScanViewModel=androidx.lifecycle.viewmodel.compose.viewModel(),onOpenAutoAdd:()->Unit={},simklConnected:Boolean=false
) {
    val items by viewModel.items.collectAsState();val loading by viewModel.loading.collectAsState();val error by viewModel.error.collectAsState();val total by viewModel.total.collectAsState()
    val filters by viewModel.filters.collectAsState();var options by remember{mutableStateOf(false)}
    LaunchedEffect(connected){viewModel.refresh()}
    LaunchedEffect(items){if(items.isNotEmpty())kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default){SearchIndex.updateLibrary(items)}}
    val parent by browser.selected.collectAsState();val parentItems by browser.items.collectAsState();val parentBusy by browser.busy.collectAsState();val parentError by browser.error.collectAsState()
    var catalogOpen by remember{mutableStateOf(false)};var versions by remember{mutableStateOf<MediaItem?>(null)}
    val activeScope=if(connected)jellyfinScope() else "disconnected"
    LaunchedEffect(activeScope){browser.account(activeScope);catalogOpen=false;versions=null}
    val posterActions = LocalPosterActions.current
    val rawSource = if (parent == null) items else parentItems
    // With Simkl connected the watched badge/filter comes from Simkl, never from Jellyfin's flags.
    val raw = remember(rawSource, simklConnected, posterActions) {
        if (simklConnected && posterActions != null) rawSource.map { it.copy(watched = posterActions.isWatched(it)) }
        else rawSource
    }
    val grouped=remember(raw){groupJellyfinVersions(raw)}
    val shown=remember(grouped,filters,connected){if(connected)filterJellyfinLibrary(grouped,filters) else emptyList()}
    val displayLoading=if(parent==null)loading else parentBusy;val displayError=if(parent==null)error else parentError
    val grid=rememberLazyGridState()
    // One shared chain: a Find Sources add and the header button both show the same state.
    val librarySync by app.stak.nativeapp.data.library.TorviaLibrary.state.collectAsState()
    val syncRevision by app.stak.nativeapp.data.library.TorviaLibrary.revision.collectAsState()
    val syncState=jellyfinSyncState(librarySync)
    LaunchedEffect(filters,parent?.id){grid.scrollToItem(0)}
    val refresh:()->Unit={viewModel.refresh();parent?.let{browser.select(it)}}
    // A finished sync+scan bumps the revision; Jellyfin needs a moment to index the new entry.
    LaunchedEffect(syncRevision){if(syncRevision>0){kotlinx.coroutines.delay(1_500);refresh()}}
    LibraryRefresh(displayLoading,refresh,connected){
    LazyVerticalGrid(columns=GridCells.Fixed(if(filters.layout=="list")1 else 3),state=grid,modifier=Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp,22.dp,16.dp,120.dp),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalArrangement=Arrangement.spacedBy(18.dp)) {
        item(span={GridItemSpan(maxLineSpan)}) {
            Column {
                LibraryTopBar(
                    "jellyfin",
                    { if (it == "torbox") onOpenTorBox() else if (it == "autoadd") onOpenAutoAdd() },
                    syncState = syncState,
                    onSync = { app.stak.nativeapp.data.library.TorviaLibrary.startSync() }
                ) { close ->
                    DropdownMenuItem(text={Text("Refresh library")},onClick={close();refresh()})
                    DropdownMenuItem(text={Text("Scan library")},onClick={close();scanModel.scan()})
                    DropdownMenuItem(text={Text("Connection settings")},onClick={close();onOpenAccount()})
                }
                if(connected) {
                    StakToolRow(
                        query=filters.query,
                        onQuery={viewModel.setFilters(filters.copy(query=it))},
                        placeholder="Search titles or IMDb ID",
                        onFilters={options=true},
                        trailingLabel=if(filters.layout=="list")"LIST" else "GRID",
                        trailingIcon=if(filters.layout=="list")Lucide.List else Lucide.Grid,
                        onTrailing={viewModel.setFilters(filters.copy(layout=if(filters.layout=="list")"grid" else "list"))}
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                        StakCountLine(
                            libraryCountLabel(shown.size, displayLoading, total),
                            modifier = Modifier.weight(1f)
                        )
                        StakSortAction(filters.type,libraryTypeOptions,semanticsLabel="Filter library"){viewModel.setFilters(filters.copy(type=it))}
                        Spacer(Modifier.width(10.dp))
                        StakSortAction(filters.sort,librarySortOptions){viewModel.setFilters(filters.copy(sort=it))}
                    }
                    LibraryScanControl(connected,refresh,scanModel)
                    if(displayLoading && shown.isEmpty()) {Spacer(Modifier.height(8.dp)); if (filters.layout == "list") StakSkeleton() else StakPosterGridSkeleton(6)}
                    if(displayLoading && shown.isNotEmpty()) {Spacer(Modifier.height(8.dp));StakLoadingProgress(Modifier.fillMaxWidth())}
                    if(displayError!=null){Spacer(Modifier.height(4.dp));StakState("Could not load the library",displayError.orEmpty(),"Retry library",onAction={if(parent==null)viewModel.refresh() else browser.select(parent)})}
                } else {
                    Spacer(Modifier.height(6.dp))
                    StakState("Your library awaits","Connect your Jellyfin server to browse your personal collection.","Connect Jellyfin",onOpenAccount)
                }
            }
        }
        if(connected&&shown.isEmpty()&&!displayLoading&&displayError==null)item(span={GridItemSpan(maxLineSpan)}) {
            Column {
                val empty = libraryEmptyState(raw.isEmpty())
                if (empty.action == null) StakState(empty.title, empty.summary)
                else StakState(empty.title, empty.summary, empty.action, onAction = { viewModel.setFilters(LibraryFilters()) })
            }
        }
        items(shown,key={it.jellyfinId ?: it.id},contentType={filters.layout}) { item ->
            val key="library-all-${item.jellyfinId ?: item.id}"
            Column(stakItemMotion()) {
                app.stak.nativeapp.ui.components.PrefetchOnReach(item)
                if(filters.layout=="list")LibraryMediaRow(item,{onOpenTitle(item,key)})
                else StakPosterTile(
                    poster=item.poster,
                    title=item.name,
                    meta=listOfNotNull(item.year,if(item.isSeries)"Series" else "Movie").joinToString(" · "),
                    watched=item.watched,
                    progress=item.progress,
                    onClick={onOpenTitle(item,key)},
                    artworkModifier=Modifier.stakSharedElement(sharedScope,animatedScope,key)
                )
                if(item.jellyfinVersionIds.orEmpty().size>1)Row(
                    Modifier.fillMaxWidth().clickable{versions=item}.padding(horizontal=2.dp,vertical=8.dp),
                    verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.End
                ){
                    Text(libraryVersionsLabel(item.jellyfinVersionIds.orEmpty().size),fontFamily=TextFont,fontSize=9.sp,letterSpacing=.8.sp,color=StakTextMuted)
                    Spacer(Modifier.width(4.dp))
                    Icon(Lucide.ChevronRight,null,tint=StakTextMuted,modifier=Modifier.size(12.dp))
                }
            }
        }
    }
    }
    if(catalogOpen)JellyfinCollectionSheet(browser,{catalogOpen=false})
    versions?.let{item->JellyfinVersionsDialog(item,raw.filter{it.jellyfinId in item.jellyfinVersionIds.orEmpty()},{onOpenTitle(it,"library-version-${it.jellyfinId ?: it.id}")},{versions=null})}
    if(options)LibraryFilterDialog(filters,{viewModel.setFilters(it)},{options=false},libraryName=parent?.name?:"All libraries",onChooseLibrary={options=false;catalogOpen=true})
}

@Composable internal fun LibraryMediaRow(item:MediaItem,onClick:()->Unit) {
    var menu by remember(item.mediaKey){mutableStateOf(false)}
    Box(Modifier.fillMaxWidth()) {
        StakRow(
            poster=item.poster,
            title=item.name,
            meta=libraryRowMeta(item),
            onClick=onClick,
            onLongClick={menu=true}
        ){
            if(item.watched)Icon(Lucide.Check,"Watched",tint=StakAccentInk,modifier=Modifier.size(15.dp))
            else if(item.progress>0)Text("${watchedPercent(item.progress)}%",fontFamily=TextFont,fontSize=10.sp,color=StakTextMuted)
        }
        PosterContextMenu(item,menu,{menu=false},onClick)
    }
}

@Composable internal fun LibraryArtwork(url:String?,name:String,modifier:Modifier=Modifier) {
    Box(modifier.clip(RoundedCornerShape(7.dp)).background(StakSurface),contentAlignment=Alignment.Center) {
        Icon(Lucide.Film,null,tint=StakTextMuted,modifier=Modifier.size(20.dp))
        TintedStakArtwork(url,name,contentScale=ContentScale.Crop,modifier=Modifier.fillMaxSize())
    }
}
