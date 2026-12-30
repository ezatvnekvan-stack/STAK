package app.stak.nativeapp.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.stak.nativeapp.data.*
import app.stak.nativeapp.data.db.*
import com.google.gson.Gson
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import app.stak.nativeapp.data.acquisition.SourceRepository
import app.stak.nativeapp.data.catalog.ImdbRatingsCache
import app.stak.nativeapp.data.db.WatchlistDao
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.net.DirectCatalog
import app.stak.nativeapp.data.net.DirectServices
import app.stak.nativeapp.data.net.sharedMdbList
import app.stak.nativeapp.data.rules.WatchlistRepository
import app.stak.nativeapp.data.simkl.SimklItem
import app.stak.nativeapp.data.simkl.SimklRepository
import app.stak.nativeapp.data.simkl.matchFor
import app.stak.nativeapp.data.simkl.planToWatchItems
import app.stak.nativeapp.data.simkl.toMediaItem
import app.stak.nativeapp.data.tracking.WatchlistPreferences

class WatchlistViewModel(
    dao:WatchlistDao,
    private val repository:WatchlistRepository=WatchlistRepository(dao),
    private val cacheLoader:suspend(MediaItem,String)->Boolean={item,key->
        val imdb=DirectCatalog().imdbIdentity(item) ?: item.mediaKey.takeIf{it.matches(Regex("tt\\d+"))} ?: throw IllegalArgumentException("IMDb identity unavailable")
        val sources=DirectServices.sources(item.type,imdb,if(item.isSeries)1 else null,if(item.isSeries)1 else null)
        SourceRepository.cached(sources.mapNotNull{it.infoHash},key).isNotEmpty()
    },
    private val ratingLoader:suspend(MediaItem)->MediaItem={item->
        val imdb=DirectCatalog().imdbIdentity(item) ?: item.mediaKey.takeIf{it.matches(Regex("tt\\d+"))}
        if(imdb==null)item else item.copy(imdbId=imdb,rating=ImdbRatingsCache.title(imdb)?.rating ?: sharedMdbList.imdbScore(imdb,item.type))
    },
    private val simkl:SimklRepository?=null
):ViewModel() {
    private val _prefs=MutableStateFlow(runCatching{Gson().fromJson(NativeRuntime.settings.watchlistPreferences,WatchlistPreferences::class.java)}.getOrNull() ?: WatchlistPreferences())
    val preferences:StateFlow<WatchlistPreferences> = _prefs
    private val simklItemsFlow:Flow<List<SimklItem>> = simkl?.items ?: flowOf(emptyList())
    private val simklStateFlow:Flow<Boolean> = simkl?.state?.map{it.connected} ?: flowOf(false)
    val items:StateFlow<List<MediaItem>> = combine(repository.observe(), simklItemsFlow, simklStateFlow, _prefs){local,remote,connected,_->
        // Simkl mode: the watchlist is the Simkl "Plan to Watch" status only, so watched/watching
        // titles never stay on the Watchlist screen. Local mode keeps the saved table.
        if(connected) planToWatchItems(remote).map{it.toMediaItem(watched=false)}
        else local
    }.stateIn(viewModelScope,SharingStarted.WhileSubscribed(5000),emptyList())
    /** The complete saved set, independent of the Watchlist screen's status filter. */
    val saved:StateFlow<List<MediaItem>> = combine(repository.observe(), simklItemsFlow, simklStateFlow){local,remote,connected->
        if(connected) planToWatchItems(remote).map{it.toMediaItem(watched=false)}
        else local
    }.stateIn(viewModelScope,SharingStarted.WhileSubscribed(5000),emptyList())
    val simklConnected:StateFlow<Boolean> = simklStateFlow.stateIn(viewModelScope,SharingStarted.WhileSubscribed(5000),false)
    val simklStatuses:StateFlow<Map<String,String>> = simklItemsFlow.map{list->list.filter{it.status!=null}.associate{it.toMediaItem().mediaKey to it.status.orEmpty()}}.stateIn(viewModelScope,SharingStarted.WhileSubscribed(5000),emptyMap())
    private var remoteSnapshot:List<SimklItem> = emptyList()
    init {
        viewModelScope.launch { simklItemsFlow.collect { remoteSnapshot = it } }
        refresh()
    }
    fun preferences(value:WatchlistPreferences){_prefs.value=value;NativeRuntime.settings.watchlistPreferences=Gson().toJson(value)}
    private val _busy=MutableStateFlow(false);val busy:StateFlow<Boolean> = _busy
    private val _error=MutableStateFlow<String?>(null);val error:StateFlow<String?> = _error
    private val _cached=MutableStateFlow<Set<String>>(emptySet());val cached:StateFlow<Set<String>> = _cached
    private val _checking=MutableStateFlow(false);val checking:StateFlow<Boolean> = _checking
    private val _cacheFailures=MutableStateFlow(0);val cacheFailures:StateFlow<Int> = _cacheFailures
    private val _ratingsLoading=MutableStateFlow(false);val ratingsLoading:StateFlow<Boolean> = _ratingsLoading
    private var cacheJob:Job?=null;private var cacheGeneration=0;private var ratingJob:Job?=null
    fun refresh(){viewModelScope.launch{
        try{
            val repo=simkl
            if(repo!=null&&simklConnected.value){
                val imported=runCatching{repo.reconcileRecentJellyfinWatched()}.getOrDefault(0)
                repo.syncNow()
                if(imported>0)runCatching{repo.syncQuietly()}
            } else repository.refreshFromBackend()
            _error.value=null
        }catch(cancelled:CancellationException){throw cancelled}catch(_:Exception){_error.value="Could not read the saved watchlist. Retry."}
    }}
    fun seed(items:List<MediaItem>){viewModelScope.launch{repository.seed(items)}}
    fun toggle(item:MediaItem){
        if(_busy.value)return;_busy.value=true
        viewModelScope.launch{
            try{
                val repo=simkl
                if(repo!=null&&simklConnected.value){
                    val existing=remoteSnapshot.matchFor(item)
                    // Bookmark = Simkl Plan to Watch. Adding sets plantowatch even when the title is
                    // currently watching/completed; tapping it again removes it from the watchlist.
                    if(existing?.status=="plantowatch") repo.removeFromLibrary(item)
                    else repo.setStatus(item,"plantowatch")
                } else repository.toggle(item)
                _error.value=null
            }catch(cancelled:CancellationException){throw cancelled}
            catch(_:Exception){_error.value="Could not update the watchlist. Retry."}
            finally{_busy.value=false}
        }
    }
    fun remove(item:MediaItem){
        if(_busy.value)return;_busy.value=true
        viewModelScope.launch{
            try{
                val repo=simkl
                if(repo!=null&&simklConnected.value){
                    if(remoteSnapshot.matchFor(item)!=null) repo.removeFromLibrary(item)
                } else repository.remove(item)
                _error.value=null
            }catch(cancelled:CancellationException){throw cancelled}
            catch(_:Exception){_error.value="Could not remove this title. Retry."}
            finally{_busy.value=false}
        }
    }
    fun checkCache(titles:List<MediaItem>,key:String,enabled:Boolean) {
        if(!enabled||key.isBlank()){
            if(_cached.value.isNotEmpty()||_checking.value||_cacheFailures.value!=0){cacheGeneration++;cacheJob?.cancel();_cached.value=emptySet();_cacheFailures.value=0;_checking.value=false}
            return
        }
        val token=++cacheGeneration;cacheJob?.cancel();_cached.value=emptySet();_cacheFailures.value=0;_checking.value=false
        cacheJob=viewModelScope.launch {
            _checking.value=true;val permits=Semaphore(3)
            try {titles.map{item->async{permits.withPermit{try{if(cacheLoader(item,key)&&token==cacheGeneration)_cached.value=_cached.value+"${item.type}:${item.mediaKey}"}catch(cancelled:CancellationException){throw cancelled}catch(_:Exception){if(token==cacheGeneration)_cacheFailures.value++}}}}.awaitAll()}
            finally{if(token==cacheGeneration)_checking.value=false}
        }
    }
    fun loadRatings(titles:List<MediaItem>) {
        val daily=ImdbRatingsCache.snapshot()
        val remote=NativeRuntime.settings.effectiveMdbListKey.isNotBlank()
        if(ratingJob?.isActive==true||(daily==null&&!remote)||!NativeRuntime.settings.ratingsEnabled)return
        ratingJob=viewModelScope.launch {
            _ratingsLoading.value=true;var failed=false;val permits=Semaphore(3)
            try{titles.filter{it.rating==null}.map{item->async{permits.withPermit{try{repository.updateMetadata(ratingLoader(item))}catch(cancelled:CancellationException){throw cancelled}catch(_:Exception){failed=true}}}}.awaitAll();if(failed)_error.value="Some IMDb ratings could not load. Retry from Metadata & ratings."}
            finally{_ratingsLoading.value=false}
        }
    }
}
