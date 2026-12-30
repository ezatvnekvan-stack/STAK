package app.stak.nativeapp.ui.screens

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.stak.nativeapp.data.*
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import app.stak.nativeapp.data.library.MediaLiveSync
import app.stak.nativeapp.data.library.NowPlayingTracker
import app.stak.nativeapp.data.simkl.SimklRepository
import app.stak.nativeapp.data.simkl.mirrorJellyfinWatchedChanges

@OptIn(FlowPreview::class)
@Composable fun MediaSyncHost(library:JellyfinViewModel,tracking:TrackingViewModel,revision:Int,simkl:SimklRepository?=null){
    val owner=LocalLifecycleOwner.current;val context=LocalContext.current
    DisposableEffect(owner,revision){
        val observer=LifecycleEventObserver{_,event->when(event){Lifecycle.Event.ON_START->{MediaLiveSync.start(context)};Lifecycle.Event.ON_STOP->{MediaLiveSync.stop()};else->Unit}}
        owner.lifecycle.addObserver(observer)
        if(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)){MediaLiveSync.start(context)}
        onDispose{owner.lifecycle.removeObserver(observer);MediaLiveSync.stop()}
    }
    // Live "now playing" progress: poll the active session faster while something plays and slowly
    // while idle (so a missed PlaybackStart or an app resume still picks the session up). The local
    // clock in NowPlayingTracker keeps the ring moving between these reports.
    LaunchedEffect(owner){owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED){
        while(isActive){
            NowPlayingTracker.refreshFromSessions()
            delay(if(NowPlayingTracker.state.value!=null) 2000 else 12000)
        }
    }}
    // Automatic Jellyfin -> Simkl catch-up + quiet Simkl refresh on foreground and every minute.
    // This is what imports plays watched while the app was closed; no Settings/Sync now needed.
    LaunchedEffect(owner,simkl){owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED){
        val repo=simkl ?: return@repeatOnLifecycle
        while(isActive){
            if(repo.state.value.connected){
                val imported=runCatching{repo.reconcileRecentJellyfinWatched()}.getOrDefault(0)
                if(imported>0) runCatching{repo.syncQuietly()}
            }
            delay(60_000)
        }
    }}
    LaunchedEffect(owner,simkl){owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED){
        var lastFull=0L;var lastHistory=0L;var lastResume=0L;var lastSimkl=0L;var lastCatch=0L
        MediaLiveSync.signals.debounce(2000).collect{
            val event=MediaLiveSync.consume();val now=System.currentTimeMillis()
            val reasons=event.reasons
            val onlySession=reasons.isNotEmpty()&&reasons.all{it=="session"||it=="playback"}
            val userData="userdata" in reasons
            val watchChanged=userData||"watched" in reasons||"favorites" in reasons
            if(onlySession){
                // Playback/session traffic: refresh the live Continue rows and quietly pull Simkl
                // deltas (paused playback, watched stop) without reloading the whole library.
                if(now-lastResume>4000L){library.refreshContinue();lastResume=now}
                if(simkl!=null&&now-lastSimkl>8000L){simkl.syncQuietly();lastSimkl=now}
                if(NowPlayingTracker.state.value==null&&"playback" in reasons) launch { NowPlayingTracker.refreshFromSessions() }
                // A stop/finish marks the episode played on Jellyfin a moment later; catch up once.
                if(simkl!=null&&"playback" in reasons&&now-lastCatch>12_000L){
                    lastCatch=now;val repo=simkl
                    launch { delay(2500); runCatching{repo.reconcileRecentJellyfinWatched()}; repo.syncQuietly() }
                }
                return@collect
            }
            val full=reasons.any{it in setOf("library","reconcile","restart","permissions")}||lastFull==0L||(event.ids.isEmpty()&&now-lastFull>30_000)
            if(full){
                if(!library.loading.value)library.refresh()
                if(!tracking.loading.value)tracking.refresh()
                lastFull=now;lastHistory=now;lastResume=now
                launch { NowPlayingTracker.refreshFromSessions() }
                if(simkl!=null&&now-lastSimkl>3000L){
                    val repo=simkl
                    launch { runCatching{repo.reconcileRecentJellyfinWatched()}; repo.syncQuietly() }
                    lastSimkl=now
                }
            } else {
                // UserDataChanged carries the concrete Jellyfin item ids whose watched/progress
                // flags changed (a server-side watched toggle, a plugin write, etc.). Refresh those
                // items immediately, mirror a real Jellyfin-only watched change into Simkl, then
                // pull the Simkl delta so every screen reacts from the same state.
                if(watchChanged||now-lastResume>15_000){library.refreshLive(event.ids);lastResume=now}
                if((watchChanged||now-lastHistory>60_000)&&!tracking.loading.value){tracking.refresh();lastHistory=now}
                if(simkl!=null&&watchChanged){
                    val repo=simkl
                    val ids=event.ids
                    launch {
                        if(userData&&ids.isNotEmpty()) runCatching { mirrorJellyfinWatchedChanges(ids,repo) }
                        repo.syncQuietly()
                    }
                    lastSimkl=now
                }
            }
        }
    }}
}
