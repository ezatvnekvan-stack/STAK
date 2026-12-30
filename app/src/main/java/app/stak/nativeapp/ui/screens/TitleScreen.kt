@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class,androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.stak.nativeapp.ui.screens

import app.stak.nativeapp.ui.components.StakMotion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import dev.chrisbanes.haze.*
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.stak.nativeapp.ui.components.recordGlassSource
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import app.stak.nativeapp.data.TitleDetails
import app.stak.nativeapp.data.Episode
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.catalog.CinematicArtwork
import app.stak.nativeapp.data.catalog.cinematicImage
import app.stak.nativeapp.data.catalog.ImdbRatingsCoordinator
import app.stak.nativeapp.ui.components.LocalReducedMotion
import app.stak.nativeapp.data.rules.WatchRules
import app.stak.nativeapp.ui.components.StakButton
import app.stak.nativeapp.ui.components.nothingReveal
import app.stak.nativeapp.ui.components.StakArtwork
import app.stak.nativeapp.ui.theme.DisplayFont
import app.stak.nativeapp.ui.theme.TextFont
import app.stak.nativeapp.ui.theme.StakText
import app.stak.nativeapp.ui.theme.StakTextMuted
import app.stak.nativeapp.ui.theme.StakTextSoft
import app.stak.nativeapp.data.net.number
import app.stak.nativeapp.data.net.text
import app.stak.nativeapp.data.settings.BackgroundStyle
import app.stak.nativeapp.data.tracking.runtimeMinutes
import app.stak.nativeapp.data.library.MediaLiveSync
import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.rules.autoAddMode
import app.stak.nativeapp.data.simkl.SimklRuntime
import app.stak.nativeapp.data.simkl.matchFor
import app.stak.nativeapp.data.simkl.watchedEpisodePairs
import app.stak.nativeapp.ui.theme.StakBackground
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun TitleScreen(
    item: MediaItem,
    onBack: () -> Unit,
    isWatchlisted: Boolean,
    watchlistBusy: Boolean,
    onToggleWatchlist: (MediaItem) -> Unit,
    isWatched: Boolean = false,
    onMarkWatched: ((MediaItem,Boolean) -> Unit)? = null,
    titleStates: Map<String,Boolean> = emptyMap(),
    watchedIds: Set<String> = emptySet(),
    episodeStates: Map<String, Boolean> = emptyMap(),
    onMarkEpisode: (MediaItem, Episode, Boolean, Long?) -> Unit = { _, _, _, _ -> },
    onMarkSeason: (MediaItem, List<Episode>) -> Unit = { _, _ -> },
    onSetSeasonWatched:(MediaItem,Int,List<Episode>,Boolean,Long?)->Unit={m,season,e,played,_->if(played)onMarkSeason(m,e.filter{it.season==season})},
    onOpenTitle: (MediaItem) -> Unit = {},
    onOpenSourceSettings: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenTorbox: () -> Unit = {},
    onOpenSeriesCenter:((MediaItem)->Unit)? = null,
    syncNotice:String? = null,
    simklConnected: Boolean = false,
    simklStatusRequest: Int = 0,
    viewModel: TitleViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
) {
    val detail by viewModel.detail.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val seasonLoading by viewModel.seasonLoading.collectAsState()
    val seasonError by viewModel.seasonError.collectAsState()
    val selectedSeason by viewModel.season.collectAsState()
    val currentEpisode by viewModel.episode.collectAsState()
    var restoredSeason by androidx.compose.runtime.saveable.rememberSaveable(item.mediaKey){mutableStateOf(item.season)}
    val availableSeasons=detail?.seasons.orEmpty()
    LaunchedEffect(availableSeasons){restoredSeason?.takeIf{it in availableSeasons&&it!=viewModel.season.value}?.let{viewModel.selectSeason(it)}}
    var synopsisExpanded by androidx.compose.runtime.saveable.rememberSaveable(item.mediaKey) { mutableStateOf(false) }
    var showSources by remember { mutableStateOf(false) }
    var showParental by remember { mutableStateOf(false) }
    // Which image the artwork picker is editing: the title, one season, or one episode still.
    var artworkRequest by remember(item.mediaKey){ mutableStateOf<ArtworkRequest?>(null) }
    var showAutoAdd by remember { mutableStateOf(false) }
    var showMovieAutoAdd by remember { mutableStateOf(false) }
    var trailerOpen by remember(item.mediaKey){mutableStateOf(false)}
    var gridOpen by remember(item.mediaKey){mutableStateOf(false)}
    val gridLoading by viewModel.gridLoading.collectAsState()
    val reducedMotion = LocalReducedMotion.current
    val slideShift = with(androidx.compose.ui.platform.LocalDensity.current){12.dp.roundToPx()}
    LaunchedEffect(gridOpen){if(gridOpen)viewModel.loadAllSeasonsForGrid()}
    LaunchedEffect(detail?.item?.imdbId, item.mediaKey){
        if(item.isSeries)(detail?.item?.imdbId?:item.imdbId)?.let{ImdbRatingsCoordinator.prefetchSeries(it)}
    }

    LaunchedEffect(item.type, item.mediaKey,item.jellyfinId) {
        viewModel.ensureLoaded(item.type, item.mediaKey,item)
    }

    val data = detail
    val media = data?.item?.copy(jellyfinId = item.jellyfinId, progress = item.progress, watched = item.watched, positionMs=item.positionMs, durationMs=item.durationMs, jellyfinUserDataKnown=item.jellyfinUserDataKnown,jellyfinVideoHeight=item.jellyfinVideoHeight,jellyfinHdr=item.jellyfinHdr) ?: item
    val synced by app.stak.nativeapp.data.library.MediaLiveSync.state.collectAsState()
    LaunchedEffect(synced.lastSuccessAt,media.mediaKey){if(synced.lastSuccessAt>0&&data!=null){kotlinx.coroutines.delay(1500);viewModel.refreshWatched(media)}}
    val remoteWatched by viewModel.remoteWatched.collectAsState()
    // When Simkl is connected it is the single watched-state authority for every screen. Jellyfin's
    // watched map is only a fallback when Simkl is disconnected (and never overrides an in-app
    // Simkl mark/unmark with a stale Jellyfin flag).
    val simklContext = androidx.compose.ui.platform.LocalContext.current
    val simklRepo = remember(simklContext) { SimklRuntime.get(simklContext) }
    val simklItems by simklRepo.items.collectAsState(initial = emptyList())
    val simklEpisodeRows by simklRepo.episodes.collectAsState(initial = emptyList())
    val simklItem = remember(simklItems, media.mediaKey, media.imdbId, media.id, simklConnected) {
        if (simklConnected) simklItems.matchFor(media) else null
    }
    val simklWatchedPairs = remember(simklEpisodeRows, simklItem) {
        simklItem?.let { watchedEpisodePairs(simklEpisodeRows, it.simklId) } ?: emptySet()
    }
    val titleWatched = if (simklConnected) {
        simklItem?.status == "completed"
    } else {
        remoteWatched[media.mediaKey] ?: titleStates[media.mediaKey] ?: titleStates[media.id] ?: (isWatched || media.watched || app.stak.nativeapp.ui.components.LocalPosterActions.current?.isWatched?.invoke(media)==true || media.mediaKey in watchedIds || media.id in watchedIds)
    }
    val simklTitleCompleted = simklConnected && simklItem?.status == "completed"
    val episodes = data?.episodes.orEmpty().map { ep ->
        val watched = if (simklConnected) {
            simklTitleCompleted || (ep.season to ep.episode) in simklWatchedPairs
        } else {
            remoteWatched["${media.mediaKey}:${ep.season}:${ep.episode}"] ?: episodeStates["${media.mediaKey}:${ep.season}:${ep.episode}"] ?: episodeStates["${media.id}:${ep.season}:${ep.episode}"] ?: ep.watched
        }
        ep.copy(watched = watched)
    }
    LaunchedEffect(data?.item?.mediaKey,item.season,item.episode) {data?.episodes?.firstOrNull{it.season==item.season&&it.episode==item.episode}?.let{viewModel.selectEpisode(it)}}
    var episodeDialog by remember(media.mediaKey) { mutableStateOf<Episode?>(null) }
    var titleWatchPrompt by remember(media.mediaKey) { mutableStateOf<TitleWatchPrompt?>(null) }
    val simklEpisodeDates = remember(simklEpisodeRows, simklItem) {
        val id = simklItem?.simklId
        if (id == null) emptyMap() else simklEpisodeRows.filter { it.simklId == id }
            .associate { (it.season to it.episode) to it.watchedAt }
    }
    val seasonEpisodes=episodes.filter{it.season==selectedSeason}
    // Series-wide watched count: the state maps cover every season, so the number
    // does not depend on which seasons the rail has loaded so far.
    val watchedTotal=remember(simklConnected,simklTitleCompleted,simklWatchedPairs,remoteWatched,episodeStates,media.mediaKey,media.id,data?.episodeCount,episodes.size){
        if (simklConnected) {
            if (simklTitleCompleted) (data?.episodeCount?.takeIf { it > 0 } ?: episodes.size) else simklWatchedPairs.size
        } else {
            val prefixes=listOf("${media.mediaKey}:","${media.id}:")
            val keys=HashSet<String>()
            fun add(map:Map<String,Boolean>){
                map.forEach{(key,value)->if(value&&prefixes.any{key.startsWith(it)})keys.add(key)}
            }
            add(remoteWatched);add(episodeStates);keys.size
        }
    }
    val episodeTotal=data?.episodeCount?.takeIf{it>0} ?: episodes.size
    val topInset = app.stak.nativeapp.ui.components.safeTopInset(12.dp)

    val scroll=rememberLazyListState()
    val detailScope = rememberCoroutineScope()
    val movieMinutesLeft = if (!media.isSeries && media.durationMs > media.positionMs) ((media.durationMs - media.positionMs + 59999) / 60000).toInt() else null
    // One scrollable page: the section index is the item order in the LazyColumn below.
    fun scrollToSection(key: String) {
        val keys = buildList { add("hero"); add("facts"); add("management"); add("about"); if (media.isSeries) add("seasons"); add("people"); add("more") }
        val index = keys.indexOf(key).coerceAtLeast(0)
        detailScope.launch { if (reducedMotion) scroll.scrollToItem(index) else scroll.animateScrollToItem(index) }
    }
    val chromeHaze=remember{HazeState()}
    val backgroundLayer=androidx.compose.ui.graphics.rememberGraphicsLayer()
    val backgroundStyle=app.stak.nativeapp.ui.components.LocalBackgroundStyle.current
    val backgroundSource=remember(backgroundLayer,backgroundStyle){app.stak.nativeapp.ui.components.GlassSource(backgroundLayer,preBlurred=true,static=backgroundStyle!=app.stak.nativeapp.data.settings.BackgroundStyle.Glyph,hazeState=chromeHaze)}
    val backgroundView=androidx.compose.ui.platform.LocalView.current
    val artHeight=app.stak.nativeapp.ui.components.detailArtworkHeight(androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp).dp
    // Only the textless cinematic artwork may fill the hero. Until it is known the
    // hero shows the poster-derived atmosphere, never the card's picture, so no
    // second image can appear on this screen. Without a TMDb key there is no textless
    // art at all, so those builds keep the provider image as the only option.
    val heroImage=media.cinematicArtwork
        ?: media.cinematicImage.takeIf{app.stak.nativeapp.data.NativeRuntime.settings.tmdbKey.isNullOrBlank()}
    val stickyThreshold=with(androidx.compose.ui.platform.LocalDensity.current){(artHeight-40.dp).roundToPx()}
    val showHeader by remember{androidx.compose.runtime.derivedStateOf{scroll.firstVisibleItemIndex>0||scroll.firstVisibleItemScrollOffset>stickyThreshold}}
    val artworkTint=app.stak.nativeapp.ui.components.rememberArtworkTint(heroImage ?: item.poster)
    val fallbackMotion=app.stak.nativeapp.ui.components.rememberCinematicMotion()
    val cinemaMotion=app.stak.nativeapp.ui.components.LocalCinematicMotion.current ?: fallbackMotion
    val titlePalette=app.stak.nativeapp.ui.components.rememberCinemaPalette(artworkTint.value)
    val titleSurface=titlePalette.surface.copy(alpha=.68f)
    val atmosphere=androidx.compose.runtime.rememberUpdatedState(titlePalette.glow)
    androidx.compose.runtime.CompositionLocalProvider(app.stak.nativeapp.ui.components.LocalTitleSurface provides titleSurface,app.stak.nativeapp.ui.components.LocalInlineGlassSource provides backgroundSource,app.stak.nativeapp.ui.components.LocalCinematicMotion provides cinemaMotion) {
    Box(modifier = Modifier.fillMaxSize()) {
        app.stak.nativeapp.ui.components.DetailBackdrop(
            tint=titlePalette.glow,
            paused=scroll.isScrollInProgress||showSources||trailerOpen||episodeDialog!=null,
            modifier=Modifier.recordGlassSource(backgroundSource,backgroundView){titlePalette.glow}
        )
        Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state=scroll,modifier = Modifier.fillMaxSize().testTag("detail-content"),
            contentPadding = PaddingValues(bottom = 40.dp)
        ) {
            item(key="hero",contentType="hero") {
                TitleHero(
                    media = media,
                    details = data,
                    onBack = onBack,
                    topInset = topInset,
                    image = heroImage,
                    onArtworkLongPress = { artworkRequest = ArtworkRequest() },
                    metadataLoading = viewModel.loading.collectAsState().value,
                    scrollState = scroll
                )
            }
            item(key="facts",contentType="facts") {
                val ratingsLoading = viewModel.ratingsLoaded.collectAsState().value.not()
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                        .offset(y = (-18).dp)
                        .zIndex(2f)
                ) {
                    TitleFactsCard(
                        media = media,
                        details = data,
                        ratingsLoading = ratingsLoading,
                        watched = watchedTotal,
                        total = episodeTotal,
                        gridOpen = gridOpen,
                        onToggleGrid = { gridOpen = !gridOpen },
                        modifier = Modifier.nothingReveal("title-copy:${media.mediaKey}", 3)
                    )
                    if (media.isSeries) {
                        // The grid opens right under the card that triggered it.
                        androidx.compose.animation.AnimatedVisibility(
                            visible = gridOpen,
                            enter = if (reducedMotion) androidx.compose.animation.EnterTransition.None else
                                androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(StakMotion.Standard)) +
                                androidx.compose.animation.expandVertically(androidx.compose.animation.core.tween(StakMotion.Standard)),
                            exit = if (reducedMotion) androidx.compose.animation.ExitTransition.None else
                                androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(StakMotion.Quick)) +
                                androidx.compose.animation.shrinkVertically(androidx.compose.animation.core.tween(StakMotion.Standard))
                        ) {
                            Box(Modifier.padding(top = 12.dp)) {
                                EpisodeRatingPanel(episodes, data?.item?.imdbId ?: media.imdbId, gridLoading, onOpenSettings)
                            }
                        }
                    }
                }
            }
            item(key="management",contentType="management") {
                Column(Modifier.padding(horizontal=16.dp).padding(top=8.dp).nothingReveal("title-actions:${media.mediaKey}",2).animateContentSize(),verticalArrangement=Arrangement.spacedBy(10.dp)){
                    val metadataNotice=data?.notice?:viewModel.error.collectAsState().value.orEmpty()
                    if(metadataNotice.isNotBlank())Text(metadataNotice,fontFamily=TextFont,fontSize=11.sp,lineHeight=17.sp,color=StakTextMuted)
                    if(!data?.notice.isNullOrBlank()||viewModel.error.collectAsState().value!=null)StakButton("Retry metadata",{viewModel.load(media.type,media.mediaKey,media)})
                    DetailGlassBar(
                        trailer=data?.trailerUrl!=null,
                        saved=isWatchlisted,
                        busy=watchlistBusy,
                        onSources={viewModel.setPackMode(media.isSeries);showSources=true},
                        onTrailer={trailerOpen=true},
                        onWatchlist={onToggleWatchlist(media)}
                    )
                    if (simklConnected) SimklDetailBar(
                        media = media,
                        statusRequest = simklStatusRequest,
                        onOpenSeasons = { scrollToSection("seasons") },
                        episodes = episodes,
                    )
                    val connected=app.stak.nativeapp.data.NativeRuntime.settings.jellyfinConnected
                    val available=connected&&(remoteWatched.isNotEmpty()||media.jellyfinId!=null||app.stak.nativeapp.ui.components.LocalPosterActions.current?.isInJellyfin?.invoke(media)==true)
                    val autoRevision by WatchRules.revision.collectAsState()
                    val autoRule=remember(autoRevision,media.mediaKey){
                        if(media.isSeries)WatchRules.seriesKeyOf(media)?.let{WatchRules.ruleFor(it)}
                        else media.imdbId?.takeIf{it.matches(Regex("tt\\d{3,12}"))}?.let{WatchRules.ruleFor("imdb:$it")}
                    }
                    DetailStatusChips(
                        libraryAvailable=available,
                        libraryConnected=connected,
                        autoLabel=autoRule?.let{app.stak.nativeapp.data.rules.autoAddMode(it)},
                        onAuto={if(media.isSeries)showAutoAdd=true else showMovieAutoAdd=true},
                        onLibrary=if(connected)null else onOpenSettings
                    )
                }
            }
            item(key="about", contentType="about") {
                DetailAboutTab(
                    media = media,
                    data = data,
                    episodes = episodes,
                    synopsisExpanded = synopsisExpanded,
                    onToggleSynopsis = { synopsisExpanded = !synopsisExpanded },
                    onOpenParental = { showParental = true },
                    onOpenSeasons = { scrollToSection("seasons") },
                    simklConnected = simklConnected,
                    titleWatched = titleWatched,
                    movieProgress = media.progress,
                    movieMinutesLeft = movieMinutesLeft,
                )
            }
            if (media.isSeries) {
                item(key="seasons", contentType="seasons") {
                    DetailSeasonsTab(
                        data = data,
                        episodes = episodes,
                        selectedSeason = selectedSeason,
                        seasonEpisodes = seasonEpisodes,
                        seasonLoading = seasonLoading,
                        seasonError = seasonError,
                        onSelectSeason = { season ->
                            restoredSeason = season
                            if (season != selectedSeason) viewModel.selectSeason(season)
                        },
                        onArtwork = { season -> artworkRequest = ArtworkRequest(season = season) },
                        onEpisode = { episode -> viewModel.selectEpisode(episode); episodeDialog = episode },
                        onEpisodeArtwork = { episode -> artworkRequest = ArtworkRequest(season = episode.season, episode = episode) },
                        onRetry = { viewModel.selectSeason(selectedSeason) },
                        simklConnected = simklConnected,
                        onToggleEpisodeWatched = { ep ->
                            if (ep.watched) onMarkEpisode(media, ep, false, null)
                            else titleWatchPrompt = TitleWatchPrompt(episode = ep)
                        },
                        onSetSeasonWatched = { season, watched ->
                            if (!watched) { if (episodes.isNotEmpty()) onSetSeasonWatched(media, season, episodes, false, null) }
                            else titleWatchPrompt = TitleWatchPrompt(season = season)
                        },
                        headingNumber = 1,
                        watchedDates = simklEpisodeDates,
                    )
                }
            }
            item(key="people", contentType="people") {
                DetailPeopleTab(data, media, onOpenTitle, startNumber = if (media.isSeries) 2 else 1)
            }
            item(key="more", contentType="more") {
                val peopleHeadings = (if (data?.cast.orEmpty().isNotEmpty()) 1 else 0) +
                    (if (crewGroups(data?.crew.orEmpty(), media.isSeries).isNotEmpty()) 1 else 0)
                DetailMoreTab(data, media, onOpenTitle, startNumber = (if (media.isSeries) 2 else 1) + peopleHeadings)
            }
        }
        // Overlay, not a sibling in the column: showing or hiding the header cannot shift
        // the page by its own height.
        androidx.compose.animation.AnimatedVisibility(
            visible=showHeader,
            modifier=Modifier.align(androidx.compose.ui.Alignment.TopCenter),
            enter=androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(if(app.stak.nativeapp.ui.components.LocalReducedMotion.current)0 else StakMotion.Standard)),
            exit=androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(if(app.stak.nativeapp.ui.components.LocalReducedMotion.current)0 else StakMotion.Quick))
        ){
            Column(Modifier.padding(top=topInset)){DetailHeader(media.name,chromeHaze,onBack,poster = media.poster ?: heroImage,year = media.year)}
        }

        }

    }

    }

    episodeDialog?.let { requested ->
        val fresh = episodes.firstOrNull { it.season == requested.season && it.episode == requested.episode } ?: requested
        val watchedStamp = simklEpisodeDates[fresh.season to fresh.episode] ?: simklItem?.lastWatchedAt
        EpisodeDetailsSheet(
            media, fresh,
            onDismiss = { episodeDialog = null },
            onToggleWatched = {
                if (fresh.watched) onMarkEpisode(media, fresh, false, null)
                else { episodeDialog = null; titleWatchPrompt = TitleWatchPrompt(episode = fresh) }
            },
            onFindSources = { episodeDialog = null; viewModel.setPackMode(false); showSources = true },
            showWatchedToggle = simklConnected,
            watchedAt = watchedStamp,
            onEditWatchedDate = if (fresh.watched) ({ episodeDialog = null; titleWatchPrompt = TitleWatchPrompt(episode = fresh, editing = true, initialDate = watchedStamp) }) else null,
        )
    }

    titleWatchPrompt?.let { prompt ->
        val episode = prompt.episode
        val season = prompt.season
        val subject = when {
            season != null -> "${media.name} · ${seasonLabel(season)}"
            episode != null -> "${media.name} · S%02dE%02d · ${episode.name}".format(episode.season, episode.episode)
            else -> media.name
        }
        WatchDateDialog(
            title = if (prompt.editing) "Watched on" else "When did you watch it?",
            subject = subject,
            initialDateMillis = prompt.initialDate,
            allowUnknown = true,
            confirmLabel = when {
                prompt.editing -> "Save date"
                season != null -> "Mark season watched"
                episode != null -> "Mark episode watched"
                else -> "Mark watched"
            },
            onDismiss = { titleWatchPrompt = null },
            onConfirm = { millis ->
                val target = prompt
                titleWatchPrompt = null
                when {
                    season != null -> onSetSeasonWatched(media, season, episodes, true, millis)
                    episode != null -> if (target.editing) detailScope.launch { simklRepo.editWatchedDate(media, episode, millis) }
                        else onMarkEpisode(media, episode, true, millis)
                }
            },
            onUnwatch = if (prompt.editing && episode != null) ({ titleWatchPrompt = null; onMarkEpisode(media, episode, false, null) }) else null,
        )
    }

    if(trailerOpen)data?.trailerUrl?.let{TrailerDialog(media.name,it,{trailerOpen=false})}

    if (showSources) FindSourcesSheet(media, episodes, viewModel, onDismiss = { showSources = false }, onOpenSettings = onOpenSourceSettings, onOpenLibrary = onOpenTorbox)
    if (showParental) data?.parental?.let { guide -> ParentalGuideSheet(guide) { showParental = false } }

    artworkRequest?.let { request ->
        val tmdbId = data?.item?.id?.removePrefix("tmdb:")?.takeIf { it.matches(Regex("\\d+")) }
        if (tmdbId != null && app.stak.nativeapp.data.artwork.ArtworkImages.available()) {
            ArtworkSheet(
                title = media.name,
                tmdbId = tmdbId,
                isSeries = media.isSeries,
                season = request.season,
                episode = request.episode?.episode,
                currentUrl = { kind -> currentArtwork(data, media, kind, request.season, request.episode?.episode) },
                onPick = { kind, url -> viewModel.setArtwork(kind, url, request.season, request.episode?.episode) },
                onDismiss = { artworkRequest = null }
            )
        }
    }

    if (showAutoAdd) AutoAddSheet(media, data?.seasons.orEmpty().ifEmpty { listOf(1) }, onDismiss = { showAutoAdd = false }, onOpenSettings = onOpenSettings)
    if (showMovieAutoAdd) AutoAddMovieSheet(media, onDismiss = { showMovieAutoAdd = false }, onOpenSettings = onOpenSettings)

}

private data class TitleWatchPrompt(
    val episode: Episode? = null,
    val season: Int? = null,
    val editing: Boolean = false,
    val initialDate: Long? = null,
)

@Composable
private fun TitleHero(
    media:MediaItem,details:TitleDetails?,onBack:()->Unit,topInset:androidx.compose.ui.unit.Dp,image:String?,
    metadataLoading:Boolean=false,
    scrollState:androidx.compose.foundation.lazy.LazyListState?=null,
    onArtworkLongPress:()->Unit={}
){
    val imageHeight=app.stak.nativeapp.ui.components.detailArtworkHeight(androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp).dp
    val reduced=LocalReducedMotion.current
    // The item is only as tall as the artwork box; the extra 108 dp of fading art paints below it
    // (requiredHeight escapes the fixed parent height) so the facts card can tuck under the edge.
    Box(Modifier.fillMaxWidth().height(imageHeight).testTag("detail-hero")){
        // A single, stable image: the textless artwork only. Until it arrives the hero
        // stays on the poster-derived atmosphere, so no card picture ever flashes in.
        // The artwork runs past the logo, behind genres/facts/ratings, and dissolves just below
        // the ratings. The mask lives on the image itself (a wrapper box lost it inside the
        // AnimatedVisibility layer and cut the poster on a straight line).
        val artHeight=imageHeight+108.dp
        androidx.compose.animation.AnimatedVisibility(
            visible=image!=null,
            enter=androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(if(reduced)0 else StakMotion.Slow,easing=app.stak.nativeapp.ui.components.StakMotion.Ease)),
            exit=androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(if(reduced)0 else StakMotion.Quick))
        ){
            StakArtwork(
                image,
                null,
                Modifier.fillMaxWidth().requiredHeight(artHeight)
                    .graphicsLayer{
                        compositingStrategy=CompositingStrategy.Offscreen
                        val limit=artHeight.toPx().coerceAtLeast(1f)
                        val raw=when{
                            scrollState==null->0f
                            scrollState.firstVisibleItemIndex>0->limit
                            else->scrollState.firstVisibleItemScrollOffset.toFloat()
                        }
                        val p=(raw/limit).coerceIn(0f,1f)
                        val eased=p*p*(3-2*p)
                        // Parallax zoom: the artwork grows under a fixed top edge while the
                        // page scrolls over it, so the hero feels deeper rather than smaller.
                        transformOrigin=androidx.compose.ui.graphics.TransformOrigin(.5f,0f)
                        scaleX=1f+eased*.32f; scaleY=1f+eased*.32f
                        translationY=-eased*limit*.10f
                        alpha=1f-eased*.45f
                    }
                    .drawWithContent{
                        drawContent()
                        drawRect(
                            Brush.verticalGradient(
                                0f to Color.White,
                                .60f to Color.White,
                                .86f to Color.White.copy(alpha=.40f),
                                .97f to Color.White.copy(alpha=.10f),
                                1f to Color.Transparent
                            ),
                            blendMode=BlendMode.DstIn
                        )
                    },
                alignment=Alignment.TopCenter
            )
        }
        // Vignette over the same height; it ends at zero, so it cannot draw an edge.
        Box(Modifier.fillMaxWidth().requiredHeight(artHeight).background(Brush.verticalGradient(0f to Color.Black.copy(alpha=.10f),.4f to Color.Transparent,1f to Color.Transparent)))
        Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally){
            Box(
                Modifier.fillMaxWidth().height(imageHeight)
                    // Long press only: no ripple and no click, so scrolling and the back button keep
                    // their behaviour while any held touch opens the artwork picker.
                    .pointerInput(onArtworkLongPress){
                        detectTapGestures(onLongPress = { onArtworkLongPress() })
                    }
                    .testTag("detail-hero-artwork")
            ){
                app.stak.nativeapp.ui.components.StakIconButton(onBack,Modifier.align(Alignment.TopStart).padding(start=12.dp,top=topInset+8.dp)){
                    Icon(Icons.AutoMirrored.Filled.ArrowBack,"Back",tint=StakText,modifier=Modifier.size(21.dp))
                }
                val logo=app.stak.nativeapp.data.artwork.artworkLogo(media.mediaKey, details?.logo?:media.logo)
                var logoFailed by remember(logo){mutableStateOf(false)}
                var logoReady by remember(logo){mutableStateOf(false)}
                val logoAlpha by androidx.compose.animation.core.animateFloatAsState(
                    if(logoReady)1f else 0f,
                    androidx.compose.animation.core.tween(if(reduced)0 else StakMotion.Standard),label="title-logo-fade")
                val brandLayer=Modifier.align(Alignment.BottomCenter).padding(horizontal=28.dp).padding(bottom=40.dp)
                    .fillMaxWidth().heightIn(min=72.dp).nothingReveal("title-brand:${media.mediaKey}",2).testTag("detail-title-brand")
                    .graphicsLayer{
                        val limit=imageHeight.toPx().coerceAtLeast(1f)
                        val raw=when{
                            scrollState==null->0f
                            scrollState.firstVisibleItemIndex>0->limit
                            else->scrollState.firstVisibleItemScrollOffset.toFloat()
                        }
                        val p=(raw/limit).coerceIn(0f,1f)
                        val eased=p*p*(3-2*p)
                        scaleX=1f-eased*.16f; scaleY=1f-eased*.16f
                        translationY=-eased*limit*.18f
                        alpha=1f-eased*1.45f
                    }
                Box(brandLayer,contentAlignment=Alignment.Center){
                    // Only the logo appears; the title is never drawn first and swapped later.
                    if(logo!=null&&!logoFailed)AsyncImage(CinematicArtwork.original(logo),media.name,onError={logoFailed=true},
                        onSuccess={logoReady=true},contentScale=ContentScale.Fit,alignment=Alignment.Center,
                        modifier=Modifier.widthIn(max=310.dp).fillMaxWidth().height(92.dp).graphicsLayer{alpha=logoAlpha})
                    else if(details!=null&&!metadataLoading)Text(media.name,fontFamily=DisplayFont,fontWeight=FontWeight.Black,fontSize=30.sp,lineHeight=36.sp,color=StakText,maxLines=3,overflow=TextOverflow.Ellipsis,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
        }
    }
}

internal fun runtimeMinutes(raw: String): String {
    val hours = Regex("(\\d+)\\s*h", RegexOption.IGNORE_CASE).find(raw)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    val minutes = Regex("(\\d+)\\s*m", RegexOption.IGNORE_CASE).find(raw)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    val total = hours * 60 + minutes
    return if (total > 0) "$total min" else raw
}

/** Which image the artwork picker edits: the title itself, one season, or one episode still. */
private data class ArtworkRequest(val season: Int? = null, val episode: app.stak.nativeapp.data.Episode? = null)

/** The image a slot shows right now, so the picker can tick it and reset back to it. */
private fun currentArtwork(
    details: app.stak.nativeapp.data.TitleDetails?,
    media: app.stak.nativeapp.data.MediaItem,
    kind: app.stak.nativeapp.data.artwork.ArtworkKind,
    season: Int?,
    episode: Int?
): String? = when (kind) {
    app.stak.nativeapp.data.artwork.ArtworkKind.Poster -> details?.item?.poster ?: media.poster
    app.stak.nativeapp.data.artwork.ArtworkKind.Backdrop -> details?.item?.cinematicArtwork ?: details?.item?.background
    app.stak.nativeapp.data.artwork.ArtworkKind.Logo -> details?.logo ?: media.logo
    app.stak.nativeapp.data.artwork.ArtworkKind.SeasonPoster -> details?.seasonCards?.firstOrNull { it.number == season }?.poster
    app.stak.nativeapp.data.artwork.ArtworkKind.Still -> details?.episodes?.firstOrNull { it.season == season && it.episode == episode }?.image
}
