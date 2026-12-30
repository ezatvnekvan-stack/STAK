@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class,androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package app.stak.nativeapp.ui.screens

import app.stak.nativeapp.ui.components.edgeToEdge
import app.stak.nativeapp.ui.components.rememberRailFling
import app.stak.nativeapp.ui.components.rememberRailState
import androidx.compose.animation.animateContentSize
import app.stak.nativeapp.data.rules.WatchRules
import app.stak.nativeapp.data.followingMedia
import app.stak.nativeapp.data.followingUpcomingEvents
import app.stak.nativeapp.data.followingSimklEvents
import app.stak.nativeapp.data.catalog.ReleaseEvent
import app.stak.nativeapp.data.catalog.SearchIndex
import app.stak.nativeapp.data.simkl.SimklCalendarEntry
import app.stak.nativeapp.data.simkl.SimklItem

import app.stak.nativeapp.ui.components.stakItemMotion

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.ui.components.ShimmerBox
import app.stak.nativeapp.ui.components.StakButton
import app.stak.nativeapp.ui.components.StakButtonVariant
import app.stak.nativeapp.ui.components.StakPosterCard
import app.stak.nativeapp.ui.components.StakSectionHeader
import app.stak.nativeapp.ui.components.stakSharedElement
import app.stak.nativeapp.ui.theme.TextFont
import app.stak.nativeapp.ui.theme.StakTextMuted
import kotlinx.coroutines.delay
import androidx.lifecycle.repeatOnLifecycle
import app.stak.nativeapp.data.tracking.runtimeMinutes
import app.stak.nativeapp.data.catalog.HomeSections
import app.stak.nativeapp.data.NativeRuntime

@Composable
fun HomeScreen(
    onOpenTitle: (MediaItem, String) -> Unit,
    onSearch: (String) -> Unit,
    onOpenAccount: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenWatchlist: () -> Unit,
    onBrowseSection: (String) -> Unit,
    continueWatching: List<MediaItem> = emptyList(),
    torboxConnected: Boolean = false,
    jellyfinConnected: Boolean = false,
    continueLoading: Boolean = false,
    continueError: String? = null,
    onRetryContinue: () -> Unit = {},
    watchlist: List<MediaItem> = emptyList(),
    sharedScope: SharedTransitionScope?,
    animatedScope: AnimatedVisibilityScope?,
    reducedMotion: Boolean,
    searchViewModel:LiveSearchViewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
    knownTitles:List<MediaItem> = emptyList(),
    simklCalendarEntries: List<SimklCalendarEntry>? = null,
    simklItems: List<SimklItem> = emptyList(),
    onRetrySimkl: () -> Unit = {},
    viewModel: HomeViewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
    onOpenTrakt:()->Unit=onOpenAccount
) {
    val feed by viewModel.feed.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val error by viewModel.error.collectAsState()
    val settings = app.stak.nativeapp.data.NativeRuntime.settings
    val sections = app.stak.nativeapp.data.catalog.HomeSections.read(settings.homeRowsJson)
    LaunchedEffect(feed,watchlist,knownTitles){searchViewModel.knownTitles(knownTitles+watchlist+feed?.hero.orEmpty()+feed?.rows.orEmpty().flatMap{it.items})}

    val followingRevision by WatchRules.revision.collectAsState()
    val followingRules=remember(followingRevision){WatchRules.store.read().rules}
    LaunchedEffect(knownTitles,watchlist){if(knownTitles.isNotEmpty()||watchlist.isNotEmpty())kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default){SearchIndex.updateLibrary(knownTitles);SearchIndex.updateWatchlist(watchlist)}}
    val followingTitles=remember(followingRules){followingMedia(followingRules)}
    val comingFeed by viewModel.comingUp.collectAsState()
    val comingLoading by viewModel.comingLoading.collectAsState()
    val comingError by viewModel.comingError.collectAsState()
    var today by remember{mutableStateOf(java.time.LocalDate.now())}
    val lifecycle=androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle){lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED){while(true){today=java.time.LocalDate.now();delay(60_000)}}}
    val comingEnabled=sections.any{it.id=="coming_up"&&it.enabled}
    val tmdbKey=settings.tmdbKey.orEmpty()
    LaunchedEffect(today){viewModel.refreshDay(today)}
    LaunchedEffect(followingTitles,tmdbKey,today,comingEnabled){viewModel.refreshUpcoming(if(comingEnabled)followingTitles else emptyList(),today)}
    val comingEvents=remember(comingFeed,followingRules,today){comingFeed?.let{followingUpcomingEvents(it,followingRules,today)}.orEmpty()}
    val simklEvents=remember(simklCalendarEntries,simklItems,followingRules,today){
        if(simklCalendarEntries==null)emptyList() else followingSimklEvents(simklCalendarEntries,simklItems,followingRules,today)
    }
    // Coming up only lists Auto-add titles; events from the TMDb feed and the Simkl calendar are
    // merged per title/season/episode so dated releases show and the TBA group only lists
    // Auto-add titles that genuinely have no known date.
    val effectiveFollowing=followingTitles
    val effectiveEvents=remember(comingEvents,simklEvents){
        (comingEvents+simklEvents).distinctBy{it.key}
            .sortedWith(compareBy<ReleaseEvent>{it.date}.thenBy{it.media.name}.thenBy{it.episode})
    }
    val effectiveComingLoading=comingLoading
    val effectiveComingError=comingError
    val simklConnectedForHome=simklCalendarEntries!=null
    val anticipatedMovies by viewModel.anticipatedMovies.collectAsState()
    val anticipatedSeries by viewModel.anticipatedSeries.collectAsState()
    val anticipatedLoading by viewModel.anticipatedLoading.collectAsState()
    var anticipatedType by androidx.compose.runtime.saveable.rememberSaveable{mutableStateOf("movie")}
    LaunchedEffect(tmdbKey,today){if(tmdbKey.isNotBlank())viewModel.loadAnticipated(today)}
    val recentlyAdded=remember(knownTitles){knownTitles.sortedByDescending{it.addedAt}.take(8)}
    val hasTrakt=!settings.traktClientId.isNullOrBlank()
    val watchIds = remember(watchlist) { watchlist.map { it.mediaKey }.toSet() }
    // The classic hero is a stable random slice of the user's own library; the view model then
    // swaps in the TMDb textless artwork and logo. The seed survives rotation.
    val heroSeed = androidx.compose.runtime.saveable.rememberSaveable { kotlin.random.Random.nextInt() }
    val heroBase = remember(knownTitles, continueWatching, heroSeed) {
        homeHeroBase(knownTitles, continueWatching, heroSeed)
    }
    val heroEnriched by viewModel.heroItems.collectAsState()
    LaunchedEffect(heroBase) { viewModel.loadHero(heroBase) }
    val heroItems = remember(heroEnriched, heroBase) {
        if (heroEnriched.map { it.mediaKey } == heroBase.map { it.mediaKey }) heroEnriched else heroBase
    }

    val homeScroll=androidx.compose.foundation.lazy.rememberLazyListState()
    val heroHeightDp=app.stak.nativeapp.ui.components.homeHeroHeight(androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp,androidx.compose.ui.platform.LocalDensity.current.fontScale).dp
    val heroVisible by remember{androidx.compose.runtime.derivedStateOf{homeScroll.layoutInfo.visibleItemsInfo.any{it.key=="home-hero"}}}
    // Home lends its hero colour to the app background; other screens keep the plain grid.
    val heroArt=heroItems.firstOrNull()?.let{it.cinematicArtwork ?: it.background ?: it.poster}
    val heroTint=app.stak.nativeapp.ui.components.rememberArtworkTint(heroArt)
    LaunchedEffect(heroTint.value){app.stak.nativeapp.ui.components.BackdropTint.tint=heroTint.value}
    androidx.compose.runtime.DisposableEffect(Unit){onDispose{app.stak.nativeapp.ui.components.BackdropTint.tint=null}}
    LazyColumn(
        state=homeScroll,
        modifier = Modifier.fillMaxSize().testTag("home-feed"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp)
    ) {
        if (heroItems.isNotEmpty()) {
            item(key="home-hero") {
                // Two heroes: the cover-flow deck (default) and the editorial split. The choice is
                // one setting, so the previous look is always one tap away.
                val posterHero = app.stak.nativeapp.data.NativeRuntime.settings.posterHero
                val auto = heroVisible && !homeScroll.isScrollInProgress
                if (posterHero) {
                    HeroTakeoverStage(
                        items = heroItems,
                        onOpenTitle = { onOpenTitle(it, "hero-${it.mediaKey}") },
                        reducedMotion = reducedMotion,
                        autoPlay = auto,
                        modifier = Modifier.edgeToEdge(),
                        onHeroPage = { index -> viewModel.enrichHeroWindow(index) },
                        onSearch = { onSearch("") },
                        onAccount = onOpenAccount,
                    )
                } else {
                    HeroEditorialStage(
                        heroItems, { onOpenTitle(it, "hero-${it.mediaKey}") }, reducedMotion,
                        autoPlay = auto,
                        modifier = Modifier.edgeToEdge(),
                        onHeroPage = { index -> viewModel.enrichHeroWindow(index) },
                        onSearch = { onSearch("") },
                        onAccount = onOpenAccount,
                    )
                }
            }
        } else if (feed == null) {
            item(key="home-hero"){ShimmerBox(Modifier.fillMaxWidth().height(heroHeightDp));Spacer(Modifier.height(6.dp))}
        } else {
            item(key="home-safe-inset"){Spacer(Modifier.height(app.stak.nativeapp.ui.components.safeTopInset()))}
        }
        if (feed == null) {
            item { RowSkeleton("Trending movies") }
        } else {
            val data = feed!!
            sections.filter { it.enabled }.forEach { section ->
                when (section.id) {
                    "continue" -> item {
                        val continueState=homeContinueState(continueWatching.isNotEmpty(),jellyfinConnected||simklConnectedForHome,continueLoading,continueError!=null)
                        androidx.compose.animation.Crossfade(continueState,
                            animationSpec=androidx.compose.animation.core.tween(if(reducedMotion)0 else app.stak.nativeapp.ui.components.StakMotion.Standard,easing=app.stak.nativeapp.ui.components.StakMotion.Ease),
                            modifier=Modifier.animateContentSize(),
                            label="continue-state"){state->
                            when(state){
                                HomeContinueState.Disconnected->JellyfinConnectRow(onOpenAccount)
                                HomeContinueState.Content->Column{
                                    StakSectionHeader("Continue watching", actionLabel = "See all", onAction = onOpenLibrary)
                                    Spacer(Modifier.height(12.dp))
                                    ContinueRail(continueWatching) { onOpenTitle(it, "continue-${it.mediaKey}") }
                                }
                                HomeContinueState.Placeholder->Column{
                                    StakSectionHeader("Continue watching")
                                    Spacer(Modifier.height(12.dp))
                                    Text(homeContinueText(continueLoading),fontFamily=TextFont,fontSize=11.sp,color=StakTextMuted)
                                    StakButton("Refresh",onRetryContinue)
                                }
                                HomeContinueState.Empty->Spacer(Modifier.height(0.dp))
                            }
                        }
                    }
                    "most_anticipated" -> item(key="most-anticipated"){
                        MostAnticipatedRow(
                            movies=anticipatedMovies,
                            series=anticipatedSeries,
                            type=anticipatedType,
                            loading=anticipatedLoading,
                            today=today,
                            onType={anticipatedType=it},
                            onSeeAll={onBrowseSection(if(anticipatedType=="series")"anticipated_series" else "anticipated_movie")},
                            onOpen={onOpenTitle(it,"anticipated-${it.mediaKey}")}
                        )
                    }
                    "for_you" -> if(recentlyAdded.isNotEmpty())item(key="recently-added"){
                        RecentlyAddedRow(recentlyAdded,{onOpenTitle(it,"recent-${it.mediaKey}")},onOpenLibrary)
                    }
                    "coming_up" -> if(effectiveFollowing.isNotEmpty())item(key="coming-up"){
                        ComingUpShelf(
                            titles = effectiveFollowing,
                            events = effectiveEvents,
                            today = today,
                            loading = effectiveComingLoading,
                            error = effectiveComingError,
                            retry = { viewModel.refreshUpcoming(followingTitles, today, true); onRetrySimkl() },
                            onOpen = { onOpenTitle(it, "coming-${it.mediaKey}") }
                        )
                    }
                    "watchlist" -> if (watchlist.isNotEmpty()) item {
                        HomeShelf("Your watchlist", watchlist, "home-watchlist", onOpenTitle, onOpenWatchlist, sharedScope, animatedScope, showProgress = false, watchIds = watchIds)
                    }
                    else -> data.rows.find { it.id == section.id }?.let { row ->
                        when(homeShelfSlot(loading, row.items.isNotEmpty(), row.error!=null, row.provider, hasTrakt)) {
                            HomeShelfSlot.Skeleton -> item(key=row.id){RowSkeleton(row.title)}
                            HomeShelfSlot.Shelf -> item(key = row.id) {
                                HomeShelf(row.title, row.items, "home-${row.id}", onOpenTitle, { onBrowseSection(row.id) }, sharedScope, animatedScope, error = row.error, onRetry = { viewModel.refresh() }, watchIds = watchIds, numbered=row.id.startsWith("trending_"))
                            }
                            HomeShelfSlot.Hidden -> Unit
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeShelf(
    title: String,
    items: List<MediaItem>,
    keyPrefix: String,
    onOpenTitle: (MediaItem, String) -> Unit,
    onSeeAll: () -> Unit,
    sharedScope: SharedTransitionScope?,
    animatedScope: AnimatedVisibilityScope?,
    showProgress: Boolean = false,
    error: String? = null,
    onRetry: () -> Unit = {},
    watchIds: Set<String> = emptySet(),
    numbered:Boolean=false,
    featuredLead:Boolean=false,
    showHeading:Boolean=true
) {
    Column {
        if(showHeading){StakSectionHeader(title = title, actionLabel = "See all", onAction = onSeeAll);Spacer(Modifier.height(12.dp))}
        if (error != null) {
            Text(error, fontFamily = TextFont, fontSize=11.sp, color = StakTextMuted)
            StakButton("Retry", onRetry)
        }
        if(featuredLead&&items.isNotEmpty()){
            val lead=items.first();val key="$keyPrefix-${lead.mediaKey}"
            HomeSpotlight(lead,{onOpenTitle(lead,key)},sharedScope,animatedScope,key)
            if(items.size>1)Spacer(Modifier.height(16.dp))
        }
        val railState = rememberRailState()
        LazyRow(
            state = railState,
            flingBehavior = rememberRailFling(railState),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(if(featuredLead)items.drop(1)else items, key = { _,item -> "${item.type}:${item.mediaKey}" },contentType={_,_->"poster"}) { index,item ->
                val elementKey = "$keyPrefix-${item.mediaKey}"
                StakPosterCard(
                    item = item,
                    onClick = { onOpenTitle(item, elementKey) },
                    showProgress = showProgress,
                    titleSize = 11,
                    yearSize = 9,
                    rank=if(numbered)index+(if(featuredLead)2 else 1) else null,
                    inWatchlist = item.mediaKey in watchIds,
                    modifier = stakItemMotion()
                        .width(if(numbered)144.dp else 120.dp),
                    artworkModifier=Modifier.stakSharedElement(sharedScope, animatedScope, elementKey)
                )
            }
        }
    }
}

@Composable
private fun JellyfinConnectRow(onOpenLibrary: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "Connect Jellyfin to resume watching.",
            fontFamily = TextFont,
            fontSize = 12.sp,
            lineHeight = 16.8.sp,
            color = StakTextMuted,
            modifier = Modifier.weight(1f, fill = false)
        )
        StakButton(
            label = "Connect Jellyfin",
            onClick = onOpenLibrary,
            variant = StakButtonVariant.Outlined,
            compact = false
        )
    }
}

@Composable
private fun RowSkeleton(title: String) {
    Column {
        StakSectionHeader(title)
        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(4) {
                Column(modifier = Modifier.width(126.dp)) {
                    ShimmerBox(Modifier.fillMaxWidth().aspectRatio(2f / 3f))
                    Spacer(Modifier.height(8.dp))
                    ShimmerBox(Modifier.fillMaxWidth(0.8f).height(10.dp), corner = 4)
                }
            }
        }
    }
}

private fun runtimeMinutes(runtime: String?): Int {
    if (runtime.isNullOrBlank()) return 0
    val hours = Regex("(\\d+)\\s*h").find(runtime)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
    val minutes = Regex("(\\d+)\\s*m").find(runtime)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
    return hours * 60 + minutes
}
