@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
package app.stak.nativeapp.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import app.stak.nativeapp.data.*
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import app.stak.nativeapp.data.catalog.completionFor
import app.stak.nativeapp.data.catalog.discoveryCategories
import app.stak.nativeapp.data.catalog.DiscoveryFilters
import app.stak.nativeapp.data.catalog.DiscoveryOption
import app.stak.nativeapp.data.catalog.PublicTraktList
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.net.text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable fun DiscoverScreen(
    onOpenTitle:(MediaItem,String)->Unit,sharedScope:SharedTransitionScope?,animatedScope:AnimatedVisibilityScope?,initialQuery:String,
    watchIds:Set<String> = emptySet(),viewModel:DiscoverViewModel=androidx.lifecycle.viewmodel.compose.viewModel(),
    deckModel:DiscoverDeckViewModel=androidx.lifecycle.viewmodel.compose.viewModel(),
    listsModel:ListsViewModel=androidx.lifecycle.viewmodel.compose.viewModel(),
    onOpenPerson:(String)->Unit={}
){
    val type by viewModel.type.collectAsState();val region by viewModel.region.collectAsState()
    val query by viewModel.query.collectAsState();val filters by viewModel.filters.collectAsState()
    val genres by viewModel.genres.collectAsState();val providers by viewModel.providers.collectAsState()
    val recent by viewModel.recent.collectAsState()
    val deck by deckModel.state.collectAsState();val lists by listsModel.state.collectAsState();val previews by listsModel.previews.collectAsState()
    var requestedResults by rememberSaveable{mutableStateOf(false)}
    var collections by rememberSaveable{mutableStateOf(false)}
    var filterOpen by remember{mutableStateOf(false)}
    // The field owns the typed text, so a keystroke paints immediately; the view model only
    // hears about it after a short pause.
    var typed by rememberSaveable{mutableStateOf(query)}
    LaunchedEffect(query){if(typed!=query)typed=query}
    LaunchedEffect(typed) {
        if(typed==query)return@LaunchedEffect
        delay(300)
        viewModel.setQuery(typed)
    }
    val completion by produceState<String?>(null,typed){
        value=if(typed.length>=2)withContext(Dispatchers.Default){completionFor(typed)}else null
    }
    val ghost=completion?.takeIf{it.length>typed.length&&it.startsWith(typed,ignoreCase=true)}?.substring(typed.length)
    val states=rememberSaveableStateHolder()
    val results=typed.isNotBlank()||filters!=DiscoveryFilters()||requestedResults
    val chips=filters.chips(genres,providers+streamingShortcuts(providers))
    val reduced=LocalReducedMotion.current
    fun explore(){typed="";requestedResults=false;viewModel.clearSearch()}
    fun browse(category:String){requestedResults=true;viewModel.setCategory(category)}
    LaunchedEffect(initialQuery){if(initialQuery.isNotBlank()){typed=initialQuery;viewModel.setQuery(initialQuery)}}
    LaunchedEffect(type,region,results,collections){if(!results&&!collections)deckModel.load(type,region)}
    BackHandler(results||collections){if(collections){if(lists.selected!=null)listsModel.back()else collections=false}else explore()}
    Column(Modifier.fillMaxSize().testTag("discover-remake")){
        Row(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically){
            if(collections||results)StakIconButton({if(collections){if(lists.selected!=null)listsModel.back()else collections=false}else explore()}){Icon(Lucide.ChevronRight,"Back to discovery",Modifier.size(18.dp).graphicsLayer{rotationZ=180f},tint=StakText)}
            StakPageHeader(if(collections)"Collections"else "Discover",modifier=Modifier.weight(1f))
            if(!collections){
                StakIconButton({filterOpen=true}){Icon(Lucide.Sliders,"Discovery filters",Modifier.size(20.dp),tint=StakText);if(chips.isNotEmpty())Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(5.dp).background(StakAccent,RoundedCornerShape(5.dp)))}
            }
        }
        if(!collections){
            Box(Modifier.padding(horizontal=16.dp).padding(bottom=8.dp)){
                StakToolRow(
                    query=typed,
                    onQuery={typed=it},
                    placeholder="Movie, series or IMDb ID",
                    ghost=ghost,
                    onSubmit={
                        val final=completion?.takeIf{it.startsWith(typed,ignoreCase=true)} ?: typed
                        viewModel.rememberSearch(final); typed=final; viewModel.setQuery(final)
                    }
                )
            }
            androidx.compose.animation.AnimatedVisibility(
                visible=typed.isBlank()&&recent.isNotEmpty(),
                enter=if(reduced)EnterTransition.None else fadeIn(tween(StakMotion.Quick))+expandVertically(tween(StakMotion.Quick)),
                exit=if(reduced)ExitTransition.None else fadeOut(tween(StakMotion.Quick))+shrinkVertically(tween(StakMotion.Quick))
            ){
                Box(Modifier.padding(horizontal=16.dp).padding(bottom=4.dp)){
                    SearchRecentRow(recent,{typed=it;viewModel.rememberSearch(it);viewModel.setQuery(it)},{viewModel.removeRecent(it)})
                }
            }
            if(typed.isBlank()){
                MediaTypeSelector(listOf("movie" to "Movies","series" to "Series"),type,viewModel::setType,Modifier.padding(horizontal=16.dp))
                Box(Modifier.padding(horizontal=16.dp,vertical=12.dp)){DiscoveryServices(viewModel)}
            }
        }
        AnimatedContent(if(collections)"lists"else if(results)"results"else "explore",modifier=Modifier.weight(1f),transitionSpec={fadeIn(tween(if(reduced)StakMotion.Quick else StakMotion.Standard)) togetherWith fadeOut(tween(if(reduced)StakMotion.Quick else StakMotion.Quick))},label="discover-mode"){mode->
            states.SaveableStateProvider(mode){when(mode){
                "lists"->ListsScreen(onOpenTitle,sharedScope,animatedScope,watchIds,listsModel)
                "results"->DiscoverResults(viewModel,onOpenTitle,sharedScope,animatedScope,watchIds,{requestedResults=false;typed="";viewModel.clearSearch()},onOpenPerson,typed)
                else->DiscoverExplore(deck,lists,previews,genres,onOpenTitle,{browse(it)},{option->viewModel.applyFilters(filters.copy(genre=option.id))},{collections=true},{list->listsModel.open(list);collections=true},listsModel::toggleSaved,{list->listsModel.preview(list)},{deckModel.load(type,region,true)},{listsModel.reload()},sharedScope,animatedScope,watchIds)
            }}
        }
    }
    if(filterOpen)DiscoveryFilterSheet(type,filters,genres,{filterOpen=false}){if(viewModel.applyFilters(it))filterOpen=false}
}

@Composable private fun DiscoverResults(vm:DiscoverViewModel,onOpen:(MediaItem,String)->Unit,shared:SharedTransitionScope?,animated:AnimatedVisibilityScope?,watchIds:Set<String>,onReset:()->Unit,onOpenPerson:(String)->Unit={},queryText:String=""){
    val titles by vm.items.collectAsState();val loading by vm.loading.collectAsState();val more by vm.loadingMore.collectAsState()
    val people by vm.people.collectAsState()
    val type by vm.type.collectAsState()
    val error by vm.error.collectAsState();val partial by vm.partialErrors.collectAsState();val page by vm.page.collectAsState();val pages by vm.totalPages.collectAsState()
    val filters by vm.filters.collectAsState();val genres by vm.genres.collectAsState();val providers by vm.providers.collectAsState();val category by vm.category.collectAsState()
    val chips=filters.chips(genres,providers+streamingShortcuts(providers))
    val first=titles.firstOrNull()
    val searching=queryText.isNotBlank()
    var tab by rememberSaveable{mutableStateOf("titles")}
    LaunchedEffect(queryText){if(tab!="titles")tab="titles"}
    val reduced=LocalReducedMotion.current
    fun open(media:MediaItem){ if(searching) vm.rememberSearch(queryText); onOpen(media, if(searching)"search-${media.type}-${media.mediaKey}" else "discover-${media.type}-${media.mediaKey}") }
    if(searching){
        LazyColumn(Modifier.fillMaxSize().testTag("discover-results"),contentPadding=PaddingValues(16.dp,4.dp,16.dp,120.dp),verticalArrangement=Arrangement.spacedBy(0.dp)){
            item(key="results-head"){Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                val thisYear=remember{java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)}
                val yearOptions=remember(thisYear){listOf("" to "Any year")+(0..9).map{(thisYear-it).toString() to (thisYear-it).toString()}}
                val genreOptions=remember(genres){listOf("" to "All genres")+genres.map{it.name to it.name}}
                val genreLabel=genres.find{it.id==filters.genre}?.name ?: filters.genre
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(2.dp)){
                    StakSortAction(type,listOf("all" to "All","movie" to "Movies","series" to "Series"),"Type"){vm.setType(it)}
                    StakSortAction(filters.yearFrom,yearOptions,"Year"){vm.applyFilters(filters.copy(yearFrom=it,yearTo=it))}
                    StakSortAction(genreLabel,genreOptions,"Genre"){vm.applyFilters(filters.copy(genre=it))}
                    Spacer(Modifier.weight(1f))
                }
                AnimatedVisibility(
                    chips.isNotEmpty(),
                    enter=if(reduced)EnterTransition.None else fadeIn(tween(StakMotion.Quick))+expandVertically(tween(StakMotion.Quick)),
                    exit=if(reduced)ExitTransition.None else fadeOut(tween(StakMotion.Quick))+shrinkVertically(tween(StakMotion.Quick))
                ){
                    LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){items(chips,key={it.first}){(id,label)->if(id=="certification")CertificationFilterChip(label){vm.clearFilter(id)}else Text("$label ×",fontFamily=TextFont,fontSize=9.5.sp,letterSpacing=.4.sp,color=StakAccentInk,modifier=Modifier.heightIn(min=40.dp).border(1.dp,StakAccent.copy(alpha=.35f),RoundedCornerShape(7.dp)).clickable{vm.clearFilter(id)}.padding(horizontal=9.dp,vertical=6.dp))};item{StakButton("Reset",onReset,compact=true,variant=StakButtonVariant.Ghost)}}
                }
                StakSegments(listOf("titles" to "TITLES ${titles.size}","people" to "PEOPLE ${people.size}"),tab,{tab=it})
            }}
            if(tab=="people"){
                if(people.isEmpty()){
                    if(loading)items(4){SearchSkeleton()}
                    else item(key="people-empty"){StakState("No people found","Try a full name or a different spelling.","Clear search",onAction=onReset)}
                }else{
                    item(key="people"){SearchPeopleRows(people.take(12)){onOpenPerson(it.id)}}
                }
            }else{
                if(error!=null)item(key="err"){InlineRetry(error.orEmpty()){if(titles.isEmpty())vm.load()else vm.loadMore()}}
                if(partial.isNotEmpty())item(key="partial"){InlineRetry("Some titles could not load."){vm.load()}}
                if(first!=null){
                    item(key="top"){SearchTopResult(first){open(first)}}
                    if(titles.size>1){
                        item(key="titles-head"){SearchLabel("TITLES ${titles.size}")}
                        items(titles.drop(1),key={"${it.type}:${it.mediaKey}"}){media->SearchResultRow(media,stakItemMotion()){open(media)}}
                    }
                }else if(loading)items(6){SearchSkeleton()}
                if(!loading&&titles.isEmpty()&&error==null)item(key="empty"){StakState("No matching titles","Try another search or fewer filters.","Clear filters",onAction={vm.resetFilters()})}
                if(page<pages&&titles.isNotEmpty())item(key="more"){StakButton(if(more)"Loading…"else "Load more",vm::loadMore,Modifier.fillMaxWidth().padding(top=12.dp),enabled=!loading&&!more)}
            }
        }
    } else {
        // Service / filter browsing stays a poster grid: the Search-style result
        // list (top result, rows) is reserved for a typed query.
        LazyVerticalGrid(
            columns=GridCells.Fixed(3),
            modifier=Modifier.fillMaxSize().testTag("discover-results"),
            contentPadding=PaddingValues(16.dp,4.dp,16.dp,120.dp),
            horizontalArrangement=Arrangement.spacedBy(8.dp),
            verticalArrangement=Arrangement.spacedBy(14.dp)
        ){
            item(key="browse-head",span={GridItemSpan(maxLineSpan)}){
                Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        DiscoverCategoryPicker(category,vm::setCategory)
                        Spacer(Modifier.weight(1f))
                        DiscoverSortMenu(filters.sort){vm.applyFilters(filters.copy(sort=it))}
                    }
                    AnimatedVisibility(
                        chips.isNotEmpty(),
                        enter=if(reduced)EnterTransition.None else fadeIn(tween(StakMotion.Quick))+expandVertically(tween(StakMotion.Quick)),
                        exit=if(reduced)ExitTransition.None else fadeOut(tween(StakMotion.Quick))+shrinkVertically(tween(StakMotion.Quick))
                    ){
                        LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){items(chips,key={it.first}){(id,label)->if(id=="certification")CertificationFilterChip(label){vm.clearFilter(id)}else Text("$label ×",fontFamily=TextFont,fontSize=9.5.sp,letterSpacing=.4.sp,color=StakAccentInk,modifier=Modifier.heightIn(min=40.dp).border(1.dp,StakAccent.copy(alpha=.35f),RoundedCornerShape(7.dp)).clickable{vm.clearFilter(id)}.padding(horizontal=9.dp,vertical=6.dp))};item{StakButton("Reset",onReset,compact=true,variant=StakButtonVariant.Ghost)}}
                    }
                    Text("${titles.size} TITLES",fontFamily=TextFont,fontSize=8.5.sp,letterSpacing=1.2.sp,color=StakTextMuted)
                }
            }
            if(error!=null)item(key="err",span={GridItemSpan(maxLineSpan)}){InlineRetry(error.orEmpty()){if(titles.isEmpty())vm.load()else vm.loadMore()}}
            if(partial.isNotEmpty())item(key="partial",span={GridItemSpan(maxLineSpan)}){InlineRetry("Some titles could not load."){vm.load()}}
            if(titles.isNotEmpty()){
                items(titles,key={"${it.type}:${it.mediaKey}"}){media->
                    StakPosterTile(
                        poster=media.poster,
                        title=media.name,
                        meta=listOfNotNull(media.year?.takeIf{it.isNotBlank()},if(media.isSeries)"Series" else "Movie").joinToString(" · "),
                        watched=media.mediaKey in watchIds,
                        progress=0f,
                        onClick={open(media)},
                        modifier=stakItemMotion()
                    )
                }
            }else if(loading){
                items(9){ShimmerBox(Modifier.fillMaxWidth().aspectRatio(2f/3f),corner=3)}
            }
            if(!loading&&titles.isEmpty()&&error==null)item(key="empty",span={GridItemSpan(maxLineSpan)}){
                StakState("No matching titles","Try another service or fewer filters.","Clear filters",onAction={vm.resetFilters()})
            }
            if(page<pages&&titles.isNotEmpty())item(key="more",span={GridItemSpan(maxLineSpan)}){
                StakButton(if(more)"Loading…"else "Load more",vm::loadMore,Modifier.fillMaxWidth().padding(top=12.dp),enabled=!loading&&!more)
            }
        }
    }
}

@Composable private fun DiscoverCategoryPicker(value:String,onChange:(String)->Unit){
    StakSortAction(value,discoveryCategories,onSelect=onChange)
}

@Composable internal fun DiscoverExplore(
    deck:DiscoverDeck,lists:ListsState,previews:Map<Long,List<MediaItem>>,genres:List<DiscoveryOption>,onOpen:(MediaItem,String)->Unit,
    onBrowse:(String)->Unit,onGenre:(DiscoveryOption)->Unit,onCollections:()->Unit,onList:(PublicTraktList)->Unit,onSave:(PublicTraktList)->Unit,
    preview:suspend(PublicTraktList)->Unit,onRetry:()->Unit,onRetryLists:()->Unit,shared:SharedTransitionScope?=null,animated:AnimatedVisibilityScope?=null,watchIds:Set<String> = emptySet()
){
    val top=deck.shelves.first{it.id=="top"};val featured=top.items.firstOrNull()
    LazyColumn(state=rememberLazyListState(),modifier=Modifier.fillMaxSize().testTag("discover-explore"),contentPadding=PaddingValues(16.dp,4.dp,16.dp,120.dp),verticalArrangement=Arrangement.spacedBy(26.dp)){
        item(key="tonight"){Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
            DiscoverySection("FOR TONIGHT","Popular on streaming")
            if(top.items.isNotEmpty())BoxWithConstraints(Modifier.fillMaxWidth()){
                val cardWidth=if(top.items.size>1)maxWidth*.94f else maxWidth
                LazyRow(horizontalArrangement=Arrangement.spacedBy(12.dp)){
                    items(top.items,key={it.mediaKey}){pick->
                        val key="discover-feature-${pick.mediaKey}"
                        Box(Modifier.width(cardWidth).height(206.dp).clip(RoundedCornerShape(12.dp)).background(StakSurface).clickable{onOpen(pick,key)}.testTag("discover-feature")){
                            TintedStakArtwork(pick.background?:pick.poster,null,Modifier.fillMaxSize().stakSharedElement(shared,animated,key))
                            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent,Color(0xF008090B)))))
                            Column(Modifier.align(Alignment.BottomStart).padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                                TitleBrand(pick,Modifier.widthIn(max=248.dp).fillMaxWidth())
                                Text((listOfNotNull(pick.year)+pick.genres.take(2)).joinToString(" · "),fontFamily=TextFont,fontSize=11.sp,color=StakTextSoft,maxLines=1,overflow=TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }else if(top.loading)ShimmerBox(Modifier.fillMaxWidth().height(206.dp))
            else if(top.error!=null)InlineRetry(top.error,onClick=onRetry)
            else Text("No streaming picks could be confirmed for your region.",fontFamily=TextFont,fontSize=11.5.sp,color=StakTextMuted)
        }}
        val moods=genres.filter{it.name.lowercase() in setOf("thriller","comedy","mystery","horror","science fiction","sci-fi & fantasy","drama")}.distinctBy{it.id}.take(6)
        if(moods.isNotEmpty())item(key="moods"){Column(verticalArrangement=Arrangement.spacedBy(10.dp)){
            Text("FIND YOUR MOOD",fontFamily=DisplayFont,fontWeight=FontWeight.Bold,fontSize=15.sp,color=StakText)
            LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){items(moods,key={it.id}){genre->StakChip(genre.name,false,{onGenre(genre)})}}
        }}
        item(key="trending"){DiscoverShelfRow("TRENDING NOW",deck.shelves.first{it.id=="trending"},onOpen,{onBrowse("trending")},onRetry,shared,animated,watchIds)}
        item(key="collections"){Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
            DiscoverySection("BROWSE COLLECTIONS","Community film lists",onCollections)
            val available=lists.lists.take(4)
            if(available.isNotEmpty())LazyRow(horizontalArrangement=Arrangement.spacedBy(12.dp)){
                items(available,key={it.id}){list->LaunchedEffect(list.id){preview(list)};Box(Modifier.width(264.dp)){PublicListCard(list,previews[list.id].orEmpty(),lists.saved.any{it.id==list.id},{onList(list)},{onSave(list)})}}
            }else if(lists.loading)ShimmerBox(Modifier.fillMaxWidth().height(160.dp))
            else if(lists.error!=null)InlineRetry(lists.error,onClick=onRetryLists)
            StakButton("Browse all lists",onCollections,compact=true,variant=StakButtonVariant.Ghost,icon=Lucide.ChevronRight)
        }}
        item(key="hidden"){DiscoverShelfRow("WORTH DISCOVERING",deck.shelves.first{it.id=="hidden"},onOpen,{onBrowse("hidden")},onRetry,shared,animated,watchIds)}
        item(key="browse-all"){StakButton("Browse all titles",{onBrowse("popular")},Modifier.fillMaxWidth(),icon=Lucide.ChevronRight)}
    }
}

@Composable private fun DiscoverySection(title:String,subtitle:String?=null,onMore:(()->Unit)?=null){
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
        Text(title.uppercase(),fontFamily=DisplayFont,fontWeight=FontWeight.ExtraBold,fontSize=13.sp,lineHeight=19.sp,letterSpacing=.3.sp,color=StakText)
        subtitle?.let{Text(it,fontFamily=TextFont,fontSize=10.5.sp,color=StakTextMuted)}
    };if(onMore!=null)StakIconButton(onMore){Icon(Lucide.ChevronRight,"Browse $title",tint=StakTextMuted,modifier=Modifier.size(18.dp))}}
}

@Composable private fun DiscoverShelfRow(title:String,shelf:DiscoverShelf,onOpen:(MediaItem,String)->Unit,onMore:()->Unit,onRetry:()->Unit,shared:SharedTransitionScope?,animated:AnimatedVisibilityScope?,watchIds:Set<String>){
    Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
        DiscoverySection(title,onMore=onMore)
        if(shelf.items.isNotEmpty())LazyRow(horizontalArrangement=Arrangement.spacedBy(12.dp)){items(shelf.items,key={"${it.type}:${it.mediaKey}"}){media->
            val key="discover-${shelf.id}-${media.mediaKey}"
            StakPosterTile(
                poster=media.poster,
                title=media.name,
                meta=listOfNotNull(media.year,if(media.isSeries)"Series" else "Movie").joinToString(" · "),
                watched=media.mediaKey in watchIds,
                progress=0f,
                onClick={onOpen(media,key)},
                artworkModifier=Modifier.stakSharedElement(shared,animated,key),
                modifier=stakItemMotion().width(116.dp)
            )
        }}else if(shelf.loading)Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){repeat(3){ShimmerBox(Modifier.weight(1f).aspectRatio(2f/3f),corner=3)}}
        if(shelf.error!=null)InlineRetry(shelf.error,onClick=onRetry)
        else if(!shelf.loading&&shelf.items.isEmpty())Text("No titles available in this selection.",fontFamily=TextFont,fontSize=11.5.sp,color=StakTextMuted)
    }
}
