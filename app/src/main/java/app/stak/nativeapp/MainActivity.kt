package app.stak.nativeapp

import androidx.compose.foundation.shape.RoundedCornerShape
import android.os.Bundle
import dev.chrisbanes.haze.*
import androidx.lifecycle.lifecycleScope
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import app.stak.nativeapp.ui.components.recordGlassSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import okhttp3.HttpUrl.Companion.toHttpUrl
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import app.stak.nativeapp.ui.components.LocalReducedMotion
import app.stak.nativeapp.ui.components.StakMotion
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.stak.nativeapp.data.DatabaseProvider
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.sameIdentity
import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.settings.SettingsStore
import app.stak.nativeapp.data.catalog.KnownTitles
import app.stak.nativeapp.data.tracking.TrackingRepository
import app.stak.nativeapp.ui.components.rememberReducedMotion
import app.stak.nativeapp.ui.components.stakHaptic
import app.stak.nativeapp.ui.screens.AccountScreen
import app.stak.nativeapp.ui.screens.AccountViewModel
import app.stak.nativeapp.ui.screens.DiscoverScreen
import app.stak.nativeapp.ui.screens.DiscoverExploreViewModel
import app.stak.nativeapp.ui.screens.DiscoverViewModel
import app.stak.nativeapp.ui.screens.HomeScreen
import app.stak.nativeapp.ui.screens.HomeViewModel
import app.stak.nativeapp.ui.screens.JellyfinViewModel
import app.stak.nativeapp.ui.screens.LibraryScreen
import app.stak.nativeapp.ui.screens.PersonScreen
import app.stak.nativeapp.ui.screens.StreamingServiceScreen
import app.stak.nativeapp.ui.screens.StreamingServiceViewModel
import app.stak.nativeapp.ui.screens.TitleScreen
import app.stak.nativeapp.ui.screens.TorBoxScreen
import app.stak.nativeapp.ui.screens.TrackingScreen
import app.stak.nativeapp.ui.screens.TrackingViewModel
import app.stak.nativeapp.ui.screens.SimklTrackingScreen
import app.stak.nativeapp.ui.screens.SimklListsScreen
import app.stak.nativeapp.data.library.MediaLiveSync
import app.stak.nativeapp.data.library.NowPlayingTracker
import app.stak.nativeapp.data.library.arrangeContinueWatching
import app.stak.nativeapp.data.simkl.SimklCalendarEntry
import app.stak.nativeapp.data.simkl.SimklRepository
import app.stak.nativeapp.data.simkl.SimklRuntime
import app.stak.nativeapp.data.simkl.activePlaybackRows
import app.stak.nativeapp.data.simkl.matchFor
import app.stak.nativeapp.data.simkl.simklTrackingEntities
import app.stak.nativeapp.data.simkl.toMediaItem
import app.stak.nativeapp.data.autoAddSimklIds
import app.stak.nativeapp.data.rules.WatchRules
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import app.stak.nativeapp.ui.screens.WatchlistScreen
import app.stak.nativeapp.ui.screens.WatchlistViewModel
import app.stak.nativeapp.ui.theme.Lucide
import app.stak.nativeapp.ui.theme.StakAccent
import app.stak.nativeapp.ui.theme.StakBackground
import app.stak.nativeapp.ui.theme.StakText
import app.stak.nativeapp.ui.theme.StakTheme
import app.stak.nativeapp.ui.theme.TextFont
import kotlinx.coroutines.launch
import app.stak.nativeapp.data.settings.BackgroundStyle
import app.stak.nativeapp.data.StakLog
import app.stak.nativeapp.data.catalog.HomeSections
import app.stak.nativeapp.data.catalog.ImdbRatingsCache
import app.stak.nativeapp.data.catalog.PosterIdentityIndex
import app.stak.nativeapp.data.catalog.PublicMetadataCache
import app.stak.nativeapp.data.cloud.CloudAccountController
import app.stak.nativeapp.data.library.LibraryApprovals
import app.stak.nativeapp.data.library.syncMessage
import app.stak.nativeapp.data.net.DirectJellyfin
import app.stak.nativeapp.data.settings.removeRetiredAcquisition
import app.stak.nativeapp.data.tracking.jellyfinScope
import app.stak.nativeapp.data.tracking.serverTrackingStates
import app.stak.nativeapp.data.tracking.TrackerStore
import app.stak.nativeapp.data.tracking.trackingEntity

/** Flipped by StakApp once its first real frame is drawn; the splash holds until then. */
private val stakFirstFrame = mutableStateOf(false)

class MainActivity : ComponentActivity() {
    /** Fullscreen: hide the status and navigation bars, swipe brings them back for a moment. */
    private fun applyImmersive() {
        val controller = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
        controller.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    override fun onResume(){
        super.onResume()
        window.decorView.post{
            applyImmersive()
            app.stak.nativeapp.performance.requestSmoothDisplay(window, NativeRuntime.settings?.highRefreshRate != false)
        }
    }
    override fun onWindowFocusChanged(hasFocus: Boolean){
        super.onWindowFocusChanged(hasFocus)
        if(hasFocus) applyImmersive()
    }
    /** Debug-build only: strict mode plus jank frames in the StakLog ring buffer. */
    private fun installDebugDiagnostics() {
        android.os.StrictMode.setThreadPolicy(
            android.os.StrictMode.ThreadPolicy.Builder()
                .detectDiskReads().detectDiskWrites().detectNetwork()
                .penaltyLog().build()
        )
        android.os.StrictMode.setVmPolicy(
            android.os.StrictMode.VmPolicy.Builder()
                .detectLeakedClosableObjects().detectLeakedSqlLiteObjects()
                .penaltyLog().build()
        )
        androidx.metrics.performance.JankStats.createAndTrack(window) { frame ->
            if (frame.isJank) {
                app.stak.nativeapp.data.StakLog.d("jank", "frame ${frame.frameDurationUiNanos / 1_000_000} ms")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Hold the system splash until StakApp has drawn its first real frame; a recreated
        // activity skips the hold so rotation/restore never waits on it.
        val splash = installSplashScreen()
        val recreated = savedInstanceState != null
        splash.setKeepOnScreenCondition { if(recreated) false else !stakFirstFrame.value }
        splash.setOnExitAnimationListener { view ->
            view.view.animate().alpha(0f).setDuration(160).withEndAction { view.remove() }.start()
        }
        val cloudRestored=intent.getBooleanExtra("stak_cloud_restored",false)||
            intent.getBooleanExtra("stak_data_restored",false)
        intent.removeExtra("stak_cloud_restored")
        intent.removeExtra("stak_data_restored")
        super.onCreate(if(cloudRestored)null else savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        applyImmersive()
        NativeRuntime.settings = SettingsStore(this)
        NativeRuntime.context = applicationContext
        // One-time: resolve the streams of titles added before the warm-up existed.
        if (!NativeRuntime.settings.libraryWarmDone && NativeRuntime.settings.jellyfinConnected) {
            app.stak.nativeapp.data.library.LibraryWarmWorker.enqueue(applicationContext)
        }
        app.stak.nativeapp.notifications.ReminderNotifications.ensureChannel(this)
        app.stak.nativeapp.notifications.ReminderScheduler.apply(this, NativeRuntime.settings.dailyReminder)
        lifecycleScope.launch {
            runCatching { app.stak.nativeapp.data.settings.removeRetiredAcquisition(applicationContext) }
            runCatching { NativeRuntime.settings.removeRetiredHomeStyle() }
        }
        app.stak.nativeapp.data.catalog.PublicMetadataCache.directory = java.io.File(cacheDir, "public-metadata")
        app.stak.nativeapp.data.catalog.ImdbRatingsCache.directory = java.io.File(cacheDir, "imdb-ratings")
        // Post-start background work: keep the daily ratings job registered and refresh a
        // stale snapshot even if the periodic run was skipped while the app was closed.
        lifecycleScope.launch {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val ratings = NativeRuntime.settings
                    if (ratings.imdbDailyRatingsEnabled) {
                        app.stak.nativeapp.data.catalog.ImdbRatingsScheduler.apply(applicationContext, true, ratings.imdbRatingsWifiOnly)
                        app.stak.nativeapp.data.catalog.ImdbRatingsCoordinator.ensureFreshSync(ratings)
                    }
                }
            }
        }
        if (BuildConfig.DEBUG) installDebugDiagnostics()
        coil.Coil.setImageLoader(coil.ImageLoader.Builder(this).okHttpClient {
            okhttp3.OkHttpClient.Builder().addNetworkInterceptor { chain ->
                val request = chain.request()
                val settings = NativeRuntime.settings
                val server = runCatching { okhttp3.HttpUrl.Companion.run { settings.jellyfinUrl?.toHttpUrl() } }.getOrNull()
                val matches = server != null && request.url.scheme == server.scheme && request.url.host == server.host && request.url.port == server.port && request.url.encodedPath.startsWith(server.encodedPath.trimEnd('/') + "/Items/")
                val builder = request.newBuilder().removeHeader("X-Emby-Token").removeHeader("X-Emby-Authorization").removeHeader("Authorization")
                if (matches) settings.jellyfinToken?.let { token -> app.stak.nativeapp.data.net.DirectJellyfin.authorizationHeaders(token).forEach { (name, value) -> builder.header(name, value) } }
                chain.proceed(builder.build())
            }.build()
        }.memoryCache {
            val memoryClass = (getSystemService(android.app.ActivityManager::class.java)?.memoryClass ?: 256)
            coil.memory.MemoryCache.Builder(this)
                .maxSizePercent(if (memoryClass <= 256) 0.12 else 0.22)
                .build()
        }
            .diskCache { coil.disk.DiskCache.Builder().directory(java.io.File(cacheDir,"artwork-v2")).maxSizeBytes(160L*1024*1024).build() }
            .crossfade(120).build())
        setContent { StakTheme { StakApp() } }
    }
}

sealed interface Dest {
    data object Home : Dest
    data object Discover : Dest
    data object Search : Dest
    data object Watchlist : Dest
    data object Library : Dest
    data object Tracking : Dest
    data object SimklLists : Dest
    data object SeriesTracking : Dest
    data class SeriesCenter(val item:MediaItem) : Dest
    data object Account : Dest
    data object TorBox : Dest
    data class Title(val item: MediaItem) : Dest
    data class Person(val id: String) : Dest
    data class StreamingService(val providerIds: String, val name: String, val logo: String?, val region: String) : Dest
}

internal data class NavTab(val dest: Dest, val label: String, val icon: ImageVector, val id: String)

private val navTabs = listOf(
    NavTab(Dest.Home, "Home", Lucide.House, "home"),
    NavTab(Dest.Discover, "Discover", Lucide.Compass, "discover"),
    NavTab(Dest.Watchlist, "Watchlist", Lucide.Bookmark, "watchlist"),
    NavTab(Dest.Tracking, "Tracking", Lucide.Tracking, "tracking"),
    NavTab(Dest.Library, "Library", Lucide.Library, "library"),
    NavTab(Dest.Account, "Settings", Lucide.Settings, "account"),
    NavTab(Dest.TorBox, "TorBox", Lucide.Database, "torbox")
)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun StakApp() {
    val context = LocalContext.current
    // The splash is held until this frame is on screen, so the first thing the owner sees is
    // the real UI rather than a blank flash.
    LaunchedEffect(Unit){
        withFrameNanos{}
        withFrameNanos{}
        stakFirstFrame.value = true
    }
    val settings = remember(context) { SettingsStore(context) }
    NativeRuntime.settings = settings
    val cloud=remember(context){app.stak.nativeapp.data.cloud.CloudAccountController.get(context)}
    var recoveryReady by remember{mutableStateOf(false)}
    var recoveryError by remember{mutableStateOf(false)}
    var recoveryAttempt by remember{mutableIntStateOf(0)}
    LaunchedEffect(cloud,recoveryAttempt){
        recoveryError=false
        try{cloud.recoverPending();cloud.start();recoveryReady=true}
        catch(cancelled:kotlinx.coroutines.CancellationException){throw cancelled}
        catch(_:Exception){recoveryError=true}
    }
    if(!recoveryReady){
        Column(Modifier.fillMaxSize().padding(24.dp),verticalArrangement=Arrangement.Center){
            Text(if(recoveryError)"Could not finish restoring your data."else "Opening STAK…",fontFamily=app.stak.nativeapp.ui.theme.TextFont,color=StakText)
            if(recoveryError)app.stak.nativeapp.ui.components.StakButton("Retry",{recoveryAttempt++})
        }
        return
    }
    remember { StakAccent = Color(settings.accentColor.toInt()) }

    val hostContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val accountViewModel: AccountViewModel = viewModel { AccountViewModel(
        settings,
        onDailyReminder = { enabled ->
            app.stak.nativeapp.notifications.ReminderScheduler.apply(hostContext, enabled, reschedule = true)
        },
        onTestReminder = { app.stak.nativeapp.notifications.ReminderScheduler.sendTest(hostContext) }
    ) }
    var setup by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(!settings.setupComplete) }
    if(setup){
        androidx.compose.runtime.CompositionLocalProvider(LocalReducedMotion provides rememberReducedMotion(settings.reducedMotion)) {
            app.stak.nativeapp.ui.screens.SetupScreen(settings,accountViewModel.services,onFinish={settings.finishSetup();accountViewModel.setReducedMotion(settings.reducedMotion);accountViewModel.setAmbient(settings.ambientEnabled);setup=false})
        }
        return
    }
    val homeViewModel: HomeViewModel = viewModel()
    val discoverViewModel: DiscoverViewModel = viewModel()
    val discoverExploreViewModel: DiscoverExploreViewModel = viewModel()
    val searchResultsViewModel: DiscoverViewModel = viewModel(key="global-search")
    val watchlistViewModel: WatchlistViewModel = viewModel {
        WatchlistViewModel(DatabaseProvider.get(context).watchlistDao(), simkl = SimklRuntime.get(context))
    }
    val jellyfinViewModel: JellyfinViewModel = viewModel()
    val trackingViewModel: TrackingViewModel = viewModel()
    val simklRepository = remember(context) { SimklRuntime.get(context) }
    val simklConnectedFlow = remember(simklRepository) { simklRepository.state.map { it.connected }.distinctUntilChanged() }
    val simklConnected by simklConnectedFlow.collectAsState(initial = simklRepository.state.value.connected)
    val simklTrackingFlow = remember(simklRepository) { simklRepository.trackingEntities }
    val simklTracking by simklTrackingFlow.collectAsState(initial = emptyList())
    var simklStatusRequest by remember { mutableStateOf(0) }
    val simklLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(Unit) { simklRepository.syncQuietly() }
    DisposableEffect(simklLifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) simklRepository.syncQuietly()
        }
        simklLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { simklLifecycleOwner.lifecycle.removeObserver(observer) }
    }
    // Simkl has no push channel: while the app is in the foreground, quietly reconcile the cheap
    // /sync/activities snapshot so changes from another device, the website or the Jellyfin plugin
    // land without a manual refresh. The Jellyfin catch-up runs more often in MediaSyncHost.
    LaunchedEffect(simklConnected, simklLifecycleOwner) {
        if (!simklConnected) return@LaunchedEffect
        simklLifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            while (true) {
                delay(75_000)
                simklRepository.syncQuietly()
            }
        }
    }
    val personalTracker = remember(context) {app.stak.nativeapp.data.tracking.TrackerStore(DatabaseProvider.get(context))}
    val trackingRepository = remember(context) {
        TrackingRepository(DatabaseProvider.get(context).trackingDao(),personalTracker)
    }
    val scope = rememberCoroutineScope()

    val watchlist by watchlistViewModel.saved.collectAsState()
    val watchlistBusy by watchlistViewModel.busy.collectAsState()

    val navigation by accountViewModel.navigation.collectAsState()
    val visibleTabs = navigation.mapNotNull { id -> navTabs.find { it.id == id } }
    val torboxKey by accountViewModel.torboxKey.collectAsState()
    val jellyfinUrl by accountViewModel.jellyfinUrl.collectAsState()
    val jellyfinConnected by accountViewModel.jellyfinConnected.collectAsState()
    val reducedOverride by accountViewModel.reducedMotion.collectAsState()
    val haptics by accountViewModel.haptics.collectAsState()
    val ambient by accountViewModel.ambient.collectAsState()
    val backgroundStyle by accountViewModel.backgroundStyle.collectAsState()
    val allLocalTracking by trackingRepository.observe().collectAsState(initial = emptyList())
    val journalScope=if(settings.jellyfinConnected)app.stak.nativeapp.data.tracking.jellyfinScope(settings) else "local"
    LaunchedEffect(personalTracker,journalScope){trackingViewModel.attach(personalTracker,journalScope)}
    LaunchedEffect(allLocalTracking){trackingViewModel.importLegacy(allLocalTracking)}
    val jellyfinItems by jellyfinViewModel.items.collectAsState()
    val jellyfinResume by jellyfinViewModel.resume.collectAsState()
    val observedPersonal by trackingViewModel.personal.collectAsState()
    val observedRemote by trackingViewModel.remote.collectAsState()
    val libraryObservedAt=remember(jellyfinItems){System.currentTimeMillis()}
    val resumeObservedAt=remember(jellyfinResume){System.currentTimeMillis()}
    val serverStates=remember(observedPersonal.remote,observedRemote,jellyfinItems,jellyfinResume,journalScope){app.stak.nativeapp.data.tracking.serverTrackingStates(journalScope,observedPersonal.remote+observedRemote+app.stak.nativeapp.data.tracking.serverTrackingStates(journalScope,emptyList(),jellyfinResume,resumeObservedAt)+app.stak.nativeapp.data.tracking.serverTrackingStates(journalScope,emptyList(),jellyfinItems,libraryObservedAt))}
    val localTracking=remember(serverStates){serverStates.map{entry->app.stak.nativeapp.data.tracking.trackingEntity(entry.media,null,entry.played,entry.watchedAt?:0,entry.scope).copy(progress=entry.media.progress,lastPlayed=entry.watchedAt,updatedAt=entry.updatedAt)}}
    val activeTracking=if(simklConnected)simklTracking else localTracking
    val jellyfinResumeLoading by jellyfinViewModel.resumeLoading.collectAsState()
    val jellyfinResumeError by jellyfinViewModel.resumeError.collectAsState()
    val jellyfinSyncMessage by jellyfinViewModel.syncMessage.collectAsState()
    val credentialRevision by accountViewModel.credentialRevision.collectAsState()
    LaunchedEffect(credentialRevision){jellyfinViewModel.refresh();trackingViewModel.refresh();runCatching{app.stak.nativeapp.data.library.LibraryApprovals.sync()}}
    app.stak.nativeapp.ui.screens.MediaSyncHost(jellyfinViewModel,trackingViewModel,credentialRevision,simklRepository)
    LaunchedEffect(activeTracking, jellyfinItems) {
        discoverViewModel.setKnownTitles(activeTracking.filter { it.played && it.type != "episode" }.map { it.id }.toSet(), jellyfinItems.map { it.mediaKey }.toSet())
        searchResultsViewModel.setKnownTitles(activeTracking.filter { it.played && it.type != "episode" }.map { it.id }.toSet(), jellyfinItems.map { it.mediaKey }.toSet())
    }
    val localItems = remember(activeTracking) {
        activeTracking.filter { it.type != "episode" && (it.played||it.progress>0f) }.map { entry ->
            MediaItem(
                id = entry.id,
                imdbId = entry.id,
                type = entry.type,
                name = entry.name,
                progress = entry.progress,
                watched = entry.played
            )
        }
    }
    val reduced = rememberReducedMotion(reducedOverride)
    val duration = if (reduced) 100 else StakMotion.Standard
    val screenStates=rememberSaveableStateHolder()
    var stack by remember { mutableStateOf(listOf<Dest>(Dest.Home)) }
    var direction by remember { mutableIntStateOf(1) }
    var searchSeed by remember { mutableStateOf("") }
    var accountSection by remember { mutableStateOf<String?>(null) }
    val current = stack.last()
    val miniPlaying by remember { NowPlayingTracker.state.map { it != null }.distinctUntilChanged() }.collectAsState(initial = false)
    val rootView=androidx.compose.ui.platform.LocalView.current

    fun tap() {
        if (haptics) rootView.stakHaptic(app.stak.nativeapp.ui.components.Haptic.Tap)
    }

    fun push(dest: Dest) {
        direction = 1
        stack = stack + dest
    }

    fun pop() {
        if (stack.size > 1) {
            direction = -1
            stack = stack.dropLast(1)
        }
    }

    fun switchTab(dest: Dest) {
        if (current == dest) return
        val from=visibleTabs.indexOfFirst{it.dest==current}
        val to=visibleTabs.indexOfFirst{it.dest==dest}
        direction=if(from>=0&&to>=0&&to<from)-1 else 1
        stack = listOf(dest)
    }

    BackHandler(enabled = stack.size > 1) { pop() }
    // Poster state used to be resolved by scanning Jellyfin, tracking and watchlist for
    // every visible poster on every recomposition. The index answers each poster with
    // hash lookups; it is rebuilt only when one of those collections actually changes.
    val posterIndex=remember(jellyfinItems,activeTracking,watchlist,simklConnected){
        app.stak.nativeapp.data.catalog.PosterIdentityIndex(jellyfinItems,activeTracking,watchlist,simklAuthority=simklConnected)
    }
    val settingsJellyfinConnected=settings.jellyfinConnected
    // Derived watched sets were rebuilt on every recomposition of StakApp (which fires on
    // every sync, watchlist and navigation change). Cache them per tracking emit instead.
    val playedIds=remember(activeTracking){activeTracking.filter{it.played}.map{it.id}.toSet()}
    val watchedIds=remember(activeTracking){activeTracking.filter{it.played&&it.type!="episode"}.map{it.id}.toSet()}
    val titleStates=remember(activeTracking){activeTracking.filter{it.type!="episode"}.associate{it.id to it.played}}
    val episodeStates=remember(activeTracking){activeTracking.filter{it.type=="episode"}.associate{it.id to it.played}}
    val unwatchedIds=remember(activeTracking){activeTracking.filter{!it.played&&it.type!="episode"}.map{it.id}.toSet()}
    val watchIds=remember(watchlist){watchlist.map{it.mediaKey}.toSet()}
    LaunchedEffect(watchedIds, jellyfinItems, watchIds) {
        discoverExploreViewModel.setKnownTitles(KnownTitles(watchedIds, jellyfinItems.map { it.mediaKey }.toSet(), watchIds))
    }
    val libraryWatchedIds=remember(jellyfinItems,simklConnected,watchedIds,unwatchedIds){
        if (simklConnected) watchedIds
        else (jellyfinItems.asSequence().filter{it.watched}.map{it.mediaKey}.toSet()+watchedIds)-unwatchedIds
    }
    // PosterActions lives in a static CompositionLocal: handing it a new instance on
    // every recomposition rebuilt the whole screen tree. Remember it so unrelated
    // state changes (navigation, sync, toasts) stop recomposing every poster.
    val posterActions=remember(posterIndex,jellyfinItems,settingsJellyfinConnected,settings,haptics,rootView,simklConnected,simklRepository){
    app.stak.nativeapp.ui.components.PosterActions(
        isWatchlisted=posterIndex::isWatchlisted,
        isWatched=posterIndex::isWatched,
        isInJellyfin={media->settingsJellyfinConnected&&posterIndex.isInJellyfin(media)},
        toggleWatchlist={media->
            if(haptics)rootView.stakHaptic(if(posterIndex.isWatchlisted(media))app.stak.nativeapp.ui.components.Haptic.Tap else app.stak.nativeapp.ui.components.Haptic.Confirm)
            if(simklConnected){
                scope.launch{
                    val existing=simklRepository.cachedItemFor(media)
                    // Bookmark = Simkl Plan to Watch; anything not plantowatch is moved there,
                    // an already saved title is removed from the watchlist.
                    if(existing?.status=="plantowatch")simklRepository.removeFromLibrary(media)
                    else simklRepository.setStatus(media,"plantowatch")
                }
            } else watchlistViewModel.toggle(media)
        },

    )
    }
    val backdrop=rememberGraphicsLayer()
    val glassSource=remember(backdrop){app.stak.nativeapp.ui.components.GlassSource(backdrop,crossWindow=true,hazeState=HazeState()).also{it.ownerView=rootView}}
    val glyphSignals=remember{app.stak.nativeapp.ui.components.GlyphSignals()}
    val glyphLayout=when(current){
        Dest.Home -> app.stak.nativeapp.ui.components.GlyphLayout.Home
        is Dest.Title -> app.stak.nativeapp.ui.components.GlyphLayout.Detail
        else -> app.stak.nativeapp.ui.components.GlyphLayout.General
    }
    val cinemaMotion=app.stak.nativeapp.ui.components.rememberCinematicMotion()
    val cinemaPalette=remember{mutableStateOf<String?>(null)}
    val ambientLayer=rememberGraphicsLayer()
    // Keep the original static glass capture. Glyph records only its small vector
    // background when a glass consumer requests it, including brief light signals.
    val inlineSource=remember(ambientLayer,ambient,backgroundStyle){app.stak.nativeapp.ui.components.GlassSource(ambientLayer,preBlurred=true,static=backgroundStyle!=app.stak.nativeapp.data.settings.BackgroundStyle.Glyph)}
    // Predictive back: while the system back gesture runs, the screen recedes with
    // the gesture instead of waiting for the finger to lift.
    var backProgress by remember { mutableFloatStateOf(0f) }
    // The recede layer is only attached during a gesture: a permanent graphicsLayer
    // around the whole app costs a full-screen render layer on every frame.
    var backGestureActive by remember { mutableStateOf(false) }
    if (stack.size > 1) {
        androidx.activity.compose.PredictiveBackHandler(true) { progress ->
            backGestureActive = true
            try {
                progress.collect { event -> backProgress = event.progress }
                pop()
            } finally {
                backProgress = 0f
                backGestureActive = false
            }
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(app.stak.nativeapp.ui.components.LocalPosterActions provides posterActions, LocalReducedMotion provides reduced,app.stak.nativeapp.ui.components.LocalGlassSource provides glassSource,app.stak.nativeapp.ui.components.LocalInlineGlassSource provides inlineSource,app.stak.nativeapp.ui.components.LocalCinematicMotion provides cinemaMotion,app.stak.nativeapp.ui.components.LocalCinematicPalette provides cinemaPalette,app.stak.nativeapp.ui.components.LocalCinematicHome provides (current==Dest.Home),app.stak.nativeapp.ui.components.LocalCinematicEnabled provides ambient,app.stak.nativeapp.ui.components.LocalBackgroundStyle provides backgroundStyle,app.stak.nativeapp.ui.components.LocalGlyphLayout provides glyphLayout,app.stak.nativeapp.ui.components.LocalGlyphRoute provides current,app.stak.nativeapp.ui.components.LocalGlyphSignals provides glyphSignals) {
    Box(modifier = Modifier.fillMaxSize().nestedScroll(cinemaMotion.connection).background(StakBackground).then(
        if (!reduced && backGestureActive) Modifier.graphicsLayer {
            // Follow the system back gesture: the screen recedes while the finger drags.
            val ease = backProgress * backProgress
            scaleX = 1f - .04f * ease
            scaleY = scaleX
            translationX = 18.dp.toPx() * ease
        } else Modifier
    )) {
        Box(Modifier.fillMaxSize().onGloballyPositioned{coordinates->val location=IntArray(2);rootView.getLocationOnScreen(location);glassSource.origin.value=androidx.compose.ui.geometry.Offset(location[0].toFloat(),location[1].toFloat())+coordinates.positionInRoot()}.drawWithContent {
            if(glassSource.requests.intValue==0)drawContent() else {
                backdrop.record { this@drawWithContent.drawContent() }
                drawLayer(backdrop)
                glassSource.changed()
            }
        }.haze(glassSource.hazeState!!)) {
        Box(Modifier.fillMaxSize().recordGlassSource(inlineSource,rootView)) {
            if(backgroundStyle==app.stak.nativeapp.data.settings.BackgroundStyle.Glyph)Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()){app.stak.nativeapp.ui.components.GlyphBackground()}
            // The dot-matrix backdrop is the app-wide surface (tint comes from BackdropTint).
            // The retired "ambient" light animation is ignored on purpose.
            else app.stak.nativeapp.ui.components.StakBackdrop(Modifier.fillMaxSize())
        }
        SharedTransitionLayout {
            val sharedScope = this
            AnimatedContent(
                targetState = current,
                transitionSpec = {
                    if (direction > 0) {
                        (slideInHorizontally(tween(duration,easing=StakMotion.Ease)) { if(reduced)0 else it / 12 } + fadeIn(tween(duration,easing=StakMotion.Ease))) togetherWith
                            (slideOutHorizontally(tween(duration,easing=StakMotion.Ease)) { if(reduced)0 else -it / 12 } + fadeOut(tween(duration,easing=StakMotion.Ease)))
                    } else {
                        (slideInHorizontally(tween(duration,easing=StakMotion.Ease)) { if(reduced)0 else -it / 12 } + fadeIn(tween(duration,easing=StakMotion.Ease))) togetherWith
                            (slideOutHorizontally(tween(duration,easing=StakMotion.Ease)) { if(reduced)0 else it / 12 } + fadeOut(tween(duration,easing=StakMotion.Ease)))
                    }
                },
                label = "screen"
            ) { dest ->
                val animatedScope = this
                val stateKey=if(dest is Dest.Title)"title:${dest.item.type}:${dest.item.mediaKey}" else if(dest is Dest.SeriesCenter)"series-center:${dest.item.mediaKey}" else if(dest is Dest.StreamingService)"service:${dest.providerIds}:${dest.region}" else dest.javaClass.simpleName
                screenStates.SaveableStateProvider(stateKey) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if(dest==Dest.Home||dest is Dest.Title)Modifier else Modifier.padding(top=app.stak.nativeapp.ui.components.safeTopInset()))
                ) {
                    when (dest) {
                        Dest.Home -> SimklHomeRoute(
                            repository = simklRepository,
                            jellyfinResume = jellyfinResume,
                            jellyfinResumeLoading = jellyfinResumeLoading,
                            jellyfinResumeError = jellyfinResumeError,
                            jellyfinConnected = jellyfinConnected,
                            torboxConnected = torboxKey.isNotBlank(),
                            watchlist = watchlist,
                            knownTitles = jellyfinItems,
                            reducedMotion = reduced,
                            viewModel = homeViewModel,
                            sharedScope = sharedScope,
                            animatedScope = animatedScope,
                            onOpenTitle = { item, key ->
                                tap()
                                push(Dest.Title(item))
                            },
                            onSearch = { query ->
                                searchSeed = query
                                searchResultsViewModel.search(query)
                                push(Dest.Search)
                            },
                            onOpenAccount = { switchTab(Dest.Account) },
                            onOpenLibrary = { switchTab(Dest.Library) },
                            onOpenWatchlist = { switchTab(Dest.Watchlist) },
                            onBrowseSection = { id ->
                                app.stak.nativeapp.data.catalog.HomeSections.defaults().find { it.id == id }?.let { section ->
                                    searchSeed = ""
                                    searchResultsViewModel.browse(section)
                                    push(Dest.Search)
                                }
                            },
                            onOpenTrakt = { accountSection = "metadata"; switchTab(Dest.Account) },
                            onRetryJellyfinContinue = { jellyfinViewModel.refresh() },
                        )

                        Dest.Search -> app.stak.nativeapp.ui.screens.SearchScreen(
                            viewModel = searchResultsViewModel,
                            onBack = { pop() },
                            onOpenTitle = { item, key -> push(Dest.Title(item)) },
                            watchIds = watchIds,
                            sharedScope = sharedScope,
                            animatedScope = animatedScope,
                            onOpenPerson = { push(Dest.Person(it)) }
                        )

                        Dest.Discover -> DiscoverScreen(
                            onOpenTitle = { item, key ->
                                tap()
                                push(Dest.Title(item))
                            },
                            sharedScope = sharedScope,
                            animatedScope = animatedScope,
                            initialQuery = "",
                            watchIds = watchIds,
                            viewModel = discoverViewModel,
                            explore = discoverExploreViewModel,
                            onOpenPerson = { push(Dest.Person(it)) },
                            onOpenService = { option ->
                                push(Dest.StreamingService(option.id, option.name, option.logo, discoverExploreViewModel.region.value))
                            }
                        )

                        is Dest.StreamingService -> StreamingServiceScreen(
                            name = dest.name,
                            providerIds = dest.providerIds,
                            logo = dest.logo,
                            region = dest.region,
                            onBack = { pop() },
                            onOpenTitle = { item, _ ->
                                tap()
                                push(Dest.Title(item))
                            },
                            watchIds = watchIds,
                            sharedScope = sharedScope,
                            animatedScope = animatedScope,
                            viewModel = viewModel(key = "service:${dest.providerIds}:${dest.region}") {
                                StreamingServiceViewModel(
                                    providerName = dest.name,
                                    providerIds = dest.providerIds,
                                    region = dest.region,
                                    known = KnownTitles(watchedIds, jellyfinItems.map { it.mediaKey }.toSet(), watchIds),
                                )
                            },
                        )

                        Dest.Watchlist -> WatchlistScreen(
                            onOpenTitle = { item, key ->
                                tap()
                                push(Dest.Title(item))
                            },
                            onBrowseDiscover = { switchTab(Dest.Discover) },
                            viewModel = watchlistViewModel,
                            watchedIds = libraryWatchedIds,
                            sharedScope = sharedScope,
                            animatedScope = animatedScope
                        )

                        Dest.Library -> LibraryScreen(
                            onOpenTitle = { item, key ->
                                tap()
                                push(Dest.Title(item))
                            },
                            onOpenTorBox = { switchTab(Dest.TorBox) },
                            onOpenAutoAdd = { switchTab(Dest.SeriesTracking) },
                            connected = jellyfinConnected,
                            viewModel = jellyfinViewModel,
                            onOpenAccount = { switchTab(Dest.Account) },
                            sharedScope = sharedScope,
                            animatedScope = animatedScope,
                            simklConnected = simklConnected
                        )

                        Dest.Tracking -> if (simklConnected) SimklTrackingScreen(
                            repository = simklRepository,
                            onOpenTitle = { item -> push(Dest.Title(item)) },
                            onOpenAccount = { accountSection = "simkl"; switchTab(Dest.Account) },
                            onOpenLists = { push(Dest.SimklLists) },
                        ) else TrackingScreen(
                            onOpenTitle = { item -> push(Dest.Title(item)) },
                            viewModel = trackingViewModel,
                            syncNotice = null,
                            onRetrySync = {jellyfinViewModel.refresh();trackingViewModel.refresh()},
                            onPlanToWatch = {media->if(watchlist.none{it.sameIdentity(media)})watchlistViewModel.toggle(media)},
                            localEntries = localTracking,
                            followed = watchlist,
                            continueWatching = jellyfinResume,
                            knownLibrary = jellyfinItems,
                            onOpenAccount = {accountSection="jellyfin";switchTab(Dest.Account)}
                        )

                        Dest.SimklLists -> SimklListsScreen(
                            repository = simklRepository,
                            onBack = { pop() },
                            onOpenTitle = { push(Dest.Title(it)) },
                        )

                        Dest.SeriesTracking -> app.stak.nativeapp.ui.screens.AutoAddOverviewScreen(onLibrary={switchTab(Dest.Library)},onTorBox={switchTab(Dest.TorBox)},onSettings={accountSection="tracking";switchTab(Dest.Account)},onOpenTitle={push(Dest.Title(it))},knownSeries=jellyfinItems)

                        is Dest.SeriesCenter -> app.stak.nativeapp.ui.screens.SeriesCenterScreen(
                            onLibrary={switchTab(Dest.Library)},onTorBox={switchTab(Dest.TorBox)},
                            onSettings={accountSection="tracking";switchTab(Dest.Account)},
                            onOpenTitle={push(Dest.Title(it))},knownSeries=jellyfinItems,
                            onSourceSettings={accountSection="account";switchTab(Dest.Account)},onRefreshLibrary={jellyfinViewModel.refresh()},initialSeries=(dest as? Dest.SeriesCenter)?.item,onExit={pop()},
                            libraryBusy=jellyfinViewModel.loading.collectAsState().value,libraryIssue=jellyfinViewModel.error.collectAsState().value)

                        Dest.TorBox -> TorBoxScreen(
                            onOpenTitle = { item -> push(Dest.Title(item)) },
                            onOpenLibrary = { switchTab(Dest.Library) },
                            onOpenAutoAdd = { switchTab(Dest.SeriesTracking) },
                            torboxKey = torboxKey,
                            onOpenAccount = { accountSection = "account"; switchTab(Dest.Account) }
                        )

                        Dest.Account -> AccountScreen(viewModel = accountViewModel, initialSection = accountSection, onSetup={setup=true},onOpenAutoAdd={switchTab(Dest.SeriesTracking)},onOpenSimklLists={push(Dest.SimklLists)})

                        is Dest.Person -> PersonScreen(
                            id = dest.id,
                            onBack = { pop() },
                            onOpenTitle = { push(Dest.Title(it)) }
                        )

                        is Dest.Title -> {
                            val watched = dest.item.mediaKey in playedIds
                            TitleScreen(
                                item = dest.item,
                                viewModel = androidx.lifecycle.viewmodel.compose.viewModel(key="detail:$journalScope:${dest.item.type}:${dest.item.mediaKey}"),
                                onBack = { pop() },
                                isWatchlisted = posterIndex.isWatchlisted(dest.item),
                                watchlistBusy = watchlistBusy,
                                onToggleWatchlist = { media ->
                                    tap()
                                    if (simklConnected) {
                                        scope.launch {
                                            val existing = simklRepository.cachedItemFor(media)
                                            if (existing?.status == "plantowatch") simklRepository.removeFromLibrary(media)
                                            else simklRepository.setStatus(media, "plantowatch")
                                        }
                                    } else watchlistViewModel.toggle(media)
                                },
                                isWatched = watched,
                                watchedIds = watchedIds,
                                titleStates = titleStates,
                                episodeStates = episodeStates,
                                onMarkEpisode = { m, ep, played, watchedAt ->
                                    if (simklConnected) scope.launch { simklRepository.setEpisodeWatched(m, ep.season, ep.episode, played, watchedAt) }
                                },
                                onSetSeasonWatched = { m, season, allEpisodes, played, watchedAt ->
                                    if (simklConnected) scope.launch { simklRepository.setSeasonWatched(m, season, played, allEpisodes, watchedAt) }
                                },
                                onOpenTitle = { push(Dest.Title(it)) },
                                onOpenSourceSettings = {accountSection="account";switchTab(Dest.Account)},
                                onOpenSettings = {accountSection="simkl";switchTab(Dest.Account)},
                                onOpenTorbox = {push(Dest.TorBox)},
                                onOpenSeriesCenter = {push(Dest.SeriesCenter(it))},
                                syncNotice = null,
                                simklConnected = simklConnected,
                                simklStatusRequest = simklStatusRequest,

                            )
                        }
                    }
                }
                }
            }
        }

        }
        AnimatedVisibility(
            visible = current !is Dest.Title,
            enter = fadeIn(tween(if(reduced)0 else 180)) + slideInVertically(tween(if(reduced)0 else 240,easing=StakMotion.Ease)) { it / 2 },
            exit = fadeOut(tween(if(reduced)0 else 120)) + slideOutVertically(tween(if(reduced)0 else 180,easing=StakMotion.Ease)) { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            StakBottomBar(
                current = current,
                backdrop = backdrop,
                tabs = visibleTabs,
                onSelect = { tab ->
                    tap()
                    if (tab == Dest.Account) accountSection = null
                    // Returning to Discover preserves its query, filters and scroll position.
                    switchTab(tab)
                }
            )
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = miniPlaying && current !is Dest.Title,
            enter = fadeIn(tween(if(reduced)0 else StakMotion.Standard)) + slideInVertically(tween(if(reduced)0 else StakMotion.Standard,easing=StakMotion.Ease)) { it / 2 },
            exit = fadeOut(tween(if(reduced)0 else StakMotion.Quick)) + slideOutVertically(tween(if(reduced)0 else StakMotion.Quick)) { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start=12.dp,end=12.dp,bottom=84.dp)
        ) {
            app.stak.nativeapp.ui.screens.NowPlayingMiniPlayer(onOpen = { media -> tap(); push(Dest.Title(media)) })
        }
        if (backGestureActive) {
            // Drawn, not composed: the scrim follows the gesture without recomposing the app.
            Box(Modifier.fillMaxSize().drawBehind {
                drawRect(Color.Black, alpha = .26f * backProgress)
            })
        }
    }
}

}

private fun simklNextEpisode(value: String?): Pair<Int, Int>? {
    val match = Regex("S(\\d+)E(\\d+)", RegexOption.IGNORE_CASE).find(value ?: return null) ?: return null
    return match.groupValues[1].toIntOrNull()?.let { season -> match.groupValues[2].toIntOrNull()?.let { episode -> season to episode } }
}

@OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
@Composable
private fun SimklHomeRoute(
    repository: SimklRepository,
    jellyfinResume: List<MediaItem>,
    jellyfinResumeLoading: Boolean,
    jellyfinResumeError: String?,
    jellyfinConnected: Boolean,
    torboxConnected: Boolean,
    watchlist: List<MediaItem>,
    knownTitles: List<MediaItem>,
    reducedMotion: Boolean,
    viewModel: HomeViewModel,
    sharedScope: androidx.compose.animation.SharedTransitionScope?,
    animatedScope: androidx.compose.animation.AnimatedVisibilityScope?,
    onOpenTitle: (MediaItem, String) -> Unit,
    onSearch: (String) -> Unit,
    onOpenAccount: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenWatchlist: () -> Unit,
    onBrowseSection: (String) -> Unit,
    onOpenTrakt: () -> Unit,
    onRetryJellyfinContinue: () -> Unit,
) {
    val simklConnectedFlow = remember(repository) { repository.state.map { it.connected }.distinctUntilChanged() }
    val simklConnected by simklConnectedFlow.collectAsState(initial = repository.state.value.connected)
    val simklItems by repository.items.collectAsState(initial = emptyList())
    val simklPlayback by repository.playback.collectAsState(initial = emptyList())
    val simklEpisodeRows by repository.episodes.collectAsState(initial = emptyList())
    val simklWatchedByShow = remember(simklEpisodeRows) {
        simklEpisodeRows.groupBy { it.simklId }.mapValues { (_, rows) -> rows.filter { it.watchedAt != null }.map { it.season to it.episode }.toSet() }
    }
    var simklCalendarEntries by remember { mutableStateOf<List<SimklCalendarEntry>>(emptyList()) }
    var simklCalendarReload by remember { mutableIntStateOf(0) }
    val watchRulesRevision by WatchRules.revision.collectAsState()
    val watchRules = remember(watchRulesRevision) { WatchRules.store.read().rules }
    val autoAddIds = remember(watchRules, simklItems) { autoAddSimklIds(watchRules, simklItems) }
    val simklCalendarSignature = remember(simklItems, autoAddIds) {
        simklItems.filter { it.simklId in autoAddIds }.sortedBy { it.simklId }
            .joinToString(",") { "${it.simklId}:${it.status}" }
    }
    LaunchedEffect(simklConnected, simklCalendarSignature, simklCalendarReload) {
        if (simklConnected) {
            runCatching { simklCalendarEntries = repository.upcomingCalendar(ids = autoAddIds) }
        } else simklCalendarEntries = emptyList()
    }
    val simklContinue = remember(simklConnected, simklPlayback, simklItems, simklWatchedByShow) {
        if (!simklConnected) emptyList() else {
            val rows = mutableListOf<MediaItem>()
            val activePlayback = activePlaybackRows(simklPlayback, simklItems, simklWatchedByShow)
            activePlayback.forEach { pb -> rows += pb.toMediaItem(simklItems.firstOrNull { it.simklId == pb.simklId }) }
            val playbackIds = activePlayback.map { it.simklId }.toSet()
            simklItems.filter { it.status == "watching" && it.nextToWatch != null && it.simklId !in playbackIds }
                .sortedByDescending { it.lastWatchedAt ?: 0L }
                .forEach { item ->
                    val next = simklNextEpisode(item.nextToWatch)
                    rows += item.toMediaItem(progress = 0f, watched = false).copy(season = next?.first, episode = next?.second, nextUp = true)
                }
            rows
        }
    }
    val nowPlayingMedia by remember {
        NowPlayingTracker.state.map { it?.media }.distinctUntilChanged()
    }.collectAsState(initial = null)
    // Simkl connected: Continue Watching comes only from Simkl (no Jellyfin resume/next-up rows).
    // Jellyfin disconnected fallback keeps its feed; the live session overlays the top row in both.
    val continueBase = if (simklConnected) simklContinue else jellyfinResume
    val mergedContinue = remember(continueBase, nowPlayingMedia, simklConnected) {
        arrangeContinueWatching(continueBase, nowPlayingMedia)
    }
    HomeScreen(
        onOpenTitle = onOpenTitle,
        onSearch = onSearch,
        onOpenAccount = onOpenAccount,
        onOpenLibrary = onOpenLibrary,
        onOpenWatchlist = onOpenWatchlist,
        onBrowseSection = onBrowseSection,
        continueWatching = mergedContinue,
        jellyfinConnected = jellyfinConnected,
        continueLoading = if (simklConnected) simklContinue.isEmpty() && nowPlayingMedia == null && jellyfinResumeLoading else jellyfinResumeLoading,
        continueError = if (simklConnected) null else jellyfinResumeError,
        onRetryContinue = {
            onRetryJellyfinContinue()
            if (simklConnected) repository.syncQuietly()
        },
        torboxConnected = torboxConnected,
        watchlist = watchlist,
        knownTitles = knownTitles,
        simklCalendarEntries = if (simklConnected) simklCalendarEntries else null,
        simklItems = simklItems,
        onRetrySimkl = { simklCalendarReload++ },
        sharedScope = sharedScope,
        animatedScope = animatedScope,
        reducedMotion = reducedMotion,
        viewModel = viewModel,
        onOpenTrakt = onOpenTrakt,
    ).also { LaunchedEffect(Unit) { viewModel.refresh() } }
}

@Composable
internal fun StakBottomBar(current: Dest, backdrop: androidx.compose.ui.graphics.layer.GraphicsLayer, tabs: List<NavTab>, onSelect: (Dest) -> Unit) {
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(22.dp))) {
    Box(Modifier.matchParentSize().background(Color(0xFF0C0D0F)))
    val shape = RoundedCornerShape(22.dp)
    val activeDestination=tabs.find{it.dest==current}?.dest ?: if(current==Dest.TorBox||current==Dest.SeriesTracking||current is Dest.SeriesCenter)Dest.Library else if(current is Dest.StreamingService)Dest.Discover else if(current==Dest.SimklLists)Dest.Tracking else current
    val activeIndex=tabs.indexOfFirst{it.dest==activeDestination}
    val cell=(maxWidth-8.dp)/tabs.size.coerceAtLeast(1)
    val lineX=androidx.compose.animation.core.animateDpAsState(4.dp+cell*activeIndex.coerceAtLeast(0)+(cell-22.dp)/2,if(LocalReducedMotion.current)androidx.compose.animation.core.snap() else androidx.compose.animation.core.spring(dampingRatio=.9f,stiffness=600f),label="navigation-line")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(shape)
            .background(Color.Transparent)
            .border(1.dp, Color(0x29FFFFFF), shape)
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEach { tab ->
            val active = activeDestination == tab.dest
            val lift=androidx.compose.animation.core.animateFloatAsState(if(active)1f else 0f,if(LocalReducedMotion.current)androidx.compose.animation.core.snap() else androidx.compose.animation.core.spring(dampingRatio=.72f,stiffness=650f),label="navigation-icon-lift")
            val activeTint by animateColorAsState(if(active)StakAccent else Color(0xFFA3A3A3),tween(if(LocalReducedMotion.current)0 else StakMotion.Quick),label="tab-ink")
            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(62.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .selectable(selected=active,role=androidx.compose.ui.semantics.Role.Tab){onSelect(tab.dest)}
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically)
            ) {
                Box(
                    modifier = Modifier
                        .offset(y = (-2).dp)
                        .size(width = 36.dp, height = 30.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Transparent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        tab.icon,
                        contentDescription = tab.label,
                        tint = activeTint,
                        modifier = Modifier.size(19.dp).graphicsLayer{translationY=-2.dp.toPx()*lift.value;scaleX=1f+.08f*lift.value;scaleY=scaleX}
                    )
                }
                Text(
                    tab.label.uppercase(),
                    fontFamily = TextFont,
                    fontWeight = FontWeight.Normal,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    letterSpacing = (-0.36).sp,
                    color = activeTint,
                    maxLines = 1
                )
            }
        }
    }
    if(activeIndex>=0)Box(Modifier.offset(x=lineX.value,y=61.dp).width(22.dp).height(2.dp).background(StakAccent).testTag("nav-selection-line"))
}
}
