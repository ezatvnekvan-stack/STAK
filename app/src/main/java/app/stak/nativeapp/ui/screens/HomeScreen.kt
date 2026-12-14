@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class,androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package app.stak.nativeapp.ui.screens

import app.stak.nativeapp.ui.components.edgeToEdge
import app.stak.nativeapp.ui.components.rememberRailFling
import app.stak.nativeapp.ui.components.rememberRailState
import androidx.compose.animation.animateContentSize
import app.stak.nativeapp.ui.components.MediaTypeSelector
import app.stak.nativeapp.data.rules.WatchRules
import app.stak.nativeapp.data.followingMedia
import app.stak.nativeapp.data.followingUpcomingEvents
import app.stak.nativeapp.data.catalog.SearchIndex

import androidx.compose.foundation.shape.RoundedCornerShape
import app.stak.nativeapp.ui.components.recordGlassSource
import app.stak.nativeapp.ui.components.stakItemMotion
import app.stak.nativeapp.ui.components.pressMotion

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import app.stak.nativeapp.R
import app.stak.nativeapp.data.HomeFeed
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.ui.components.GlassCard
import app.stak.nativeapp.ui.components.RatingBadge
import app.stak.nativeapp.ui.components.ShimmerBox
import app.stak.nativeapp.ui.components.StakIconButton
import app.stak.nativeapp.ui.components.StakButton
import app.stak.nativeapp.ui.components.StakButtonVariant
import app.stak.nativeapp.ui.components.StakChip
import app.stak.nativeapp.ui.components.StakPosterCard
import app.stak.nativeapp.ui.components.StakProgress
import app.stak.nativeapp.ui.components.StakSectionHeader
import app.stak.nativeapp.ui.components.StakTextField
import app.stak.nativeapp.ui.components.stakSharedElement
import app.stak.nativeapp.ui.theme.DisplayFont
import app.stak.nativeapp.ui.theme.Lucide
import app.stak.nativeapp.ui.theme.TextFont
import app.stak.nativeapp.ui.theme.StakAccent
import app.stak.nativeapp.ui.theme.StakBorder
import app.stak.nativeapp.ui.theme.StakSurface2
import app.stak.nativeapp.ui.theme.StakSuccess
import app.stak.nativeapp.ui.theme.StakText
import app.stak.nativeapp.ui.theme.StakTextFaint
import app.stak.nativeapp.ui.theme.StakTextMuted
import app.stak.nativeapp.ui.theme.StakTextSoft
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.lifecycle.repeatOnLifecycle
import app.stak.nativeapp.data.net.text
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
    if(parseHomeStyle(settings.homeStyle)=="wall"){
        HomeWall(
            items=knownTitles,
            continueItem=continueWatching.firstOrNull(),
            coming=comingEvents.firstOrNull(),
            onOpenTitle=onOpenTitle,
            onSearch={onSearch("")},
            onOpenSettings=onOpenAccount,
            onOpenLibrary=onOpenLibrary,
            reducedMotion=reducedMotion,
            loading=knownTitles.isEmpty()&&(continueLoading||continueWatching.isEmpty())
        )
        return
    }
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
                val coverFlow = app.stak.nativeapp.data.NativeRuntime.settings.coverFlowHero
                val auto = heroVisible && !homeScroll.isScrollInProgress
                if (coverFlow) {
                    HeroCoverFlowStage(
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
                        val continueState=homeContinueState(continueWatching.isNotEmpty(),jellyfinConnected,continueLoading,continueError!=null)
                        androidx.compose.animation.Crossfade(continueState,
                            animationSpec=androidx.compose.animation.core.tween(if(reducedMotion)0 else app.stak.nativeapp.ui.components.StakMotion.Standard,easing=app.stak.nativeapp.ui.components.StakMotion.Ease),
                            modifier=Modifier.animateContentSize(),
                            label="continue-state"){state->
                            when(state){
                                HomeContinueState.Disconnected->JellyfinConnectRow(onOpenAccount)
                                HomeContinueState.Content->Column{
                                    StakSectionHeader("Up next", actionLabel = "See all", onAction = onOpenLibrary)
                                    Spacer(Modifier.height(12.dp))
                                    ContinueRail(continueWatching) { onOpenTitle(it, "continue-${it.mediaKey}") }
                                }
                                HomeContinueState.Placeholder->Column{
                                    StakSectionHeader("Up next")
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
                    "coming_up" -> if(followingTitles.isNotEmpty())item(key="coming-up"){
                        ComingUpShelf(
                            titles = followingTitles,
                            events = comingEvents,
                            today = today,
                            loading = comingLoading,
                            error = comingError,
                            retry = { viewModel.refreshUpcoming(followingTitles, today, true) },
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
private fun HeroSkeleton() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(394.dp)
            .clip(RoundedCornerShape(24.dp))
    ) {
        ShimmerBox(Modifier.fillMaxSize(), corner = 24)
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

@Composable
private fun JellyfinSummary(onOpenLibrary: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StakSurface2)
            .border(1.dp, StakBorder, RoundedCornerShape(12.dp))
            .clickable { onOpenLibrary() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(StakAccent))
        Spacer(Modifier.width(8.dp))
        Text(
            "JELLYFIN LIBRARY",
            fontFamily = TextFont,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            letterSpacing = 0.8.sp,
            color = StakTextMuted
        )
        Spacer(Modifier.weight(1f))
        Text(
            "MANAGE →",
            fontFamily = TextFont,
            fontWeight = FontWeight.Bold,
            fontSize = 8.sp,
            letterSpacing = 0.6.sp,
            color = StakTextFaint
        )
    }
}

private fun runtimeMinutes(runtime: String?): Int {
    if (runtime.isNullOrBlank()) return 0
    val hours = Regex("(\\d+)\\s*h").find(runtime)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
    val minutes = Regex("(\\d+)\\s*m").find(runtime)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
    return hours * 60 + minutes
}

@Composable
private fun TonightCard(pool: List<MediaItem>, onOpenTitle: (MediaItem) -> Unit) {
    var type by remember { mutableStateOf("any") }
    var short by remember { mutableStateOf(false) }
    var seed by remember { mutableIntStateOf(0) }
    val candidates = remember(pool, type, short) {
        pool.filter { item ->
            val matchesType = type == "any" || item.type == type
            val fits = !short || runtimeMinutes(item.runtime).let { it in 1..90 }
            matchesType && fits
        }
    }
    val pick = if (candidates.isEmpty()) null else candidates[seed.mod(candidates.size)]

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF151313), StakSurface2)
                )
            )
            .border(1.dp, StakBorder, RoundedCornerShape(22.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("TONIGHT", fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, lineHeight = 19.sp, letterSpacing = .3.sp, color = StakText)
        }
        Spacer(Modifier.height(8.dp))
        MediaTypeSelector(listOf("any" to "Any", "movie" to "Movies", "series" to "Series"), type, { type = it })
        StakChip("≤ 90", selected = short, onClick = { short = !short })
        Spacer(Modifier.height(12.dp))
        if (pick == null) {
            Text(
                "No matching suggestion. Try another filter or shuffle.",
                fontFamily = TextFont,
                fontSize = 12.sp,
                color = StakTextMuted
            )
        } else {
            Row {
                AsyncImage(
                    model = pick.poster,
                    contentDescription = pick.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(82.dp)
                        .height(123.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenTitle(pick) }
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        pick.name,
                        fontFamily = DisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        lineHeight = 24.sp,
                        color = StakText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        listOfNotNull(pick.year, pick.runtime, pick.genres.firstOrNull()).joinToString("  ·  "),
                        fontFamily = TextFont,
                        fontSize = 9.sp,
                        color = StakTextMuted,
                        maxLines = 1
                    )
                    if (!pick.overview.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            pick.overview,
                            fontFamily = TextFont,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = StakTextSoft,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StakButton(
                            label = "Open",
                            onClick = { onOpenTitle(pick) },
                            variant = app.stak.nativeapp.ui.components.StakButtonVariant.Primary,
                            compact = true
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0x14FFFFFF))
                                .border(1.dp, StakBorder, CircleShape)
                                .clickable { seed++ },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Shuffle, contentDescription = "Shuffle", tint = StakTextMuted, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }
    }
}
