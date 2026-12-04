package app.stak.nativeapp.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.stak.nativeapp.data.HomeFeed
import app.stak.nativeapp.data.catalog.MediaRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.withPermit
import app.stak.nativeapp.data.*
import java.time.LocalDate
import app.stak.nativeapp.data.catalog.ArtworkIndex
import app.stak.nativeapp.data.catalog.CalendarRepository
import app.stak.nativeapp.data.catalog.ReleaseFeed
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.UpcomingRelease

class HomeViewModel(private val repository: MediaRepository = MediaRepository(),private val feedLoader:(suspend()->HomeFeed)? = null, private val calendar:CalendarRepository=CalendarRepository(), private val releaseLoader:suspend(List<MediaItem>,LocalDate,Boolean)->ReleaseFeed = {items,date,force->calendar.upcoming(items,date,force=force)},private val brandLoader:suspend(MediaItem)->MediaItem={repository.branding(it)}) : ViewModel() {
    private val _feed = MutableStateFlow<HomeFeed?>(null)
    val feed: StateFlow<HomeFeed?> = _feed
    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val _heroItems = MutableStateFlow<List<MediaItem>>(emptyList())
    val heroItems: StateFlow<List<MediaItem>> = _heroItems
    private var heroJob: Job? = null
    private var heroGeneration = 0

    /**
     * The classic hero is a random slice of the library, enriched with the same textless artwork,
     * logo and certification the old global hero used. The raw Jellyfin items show first; the
     * enriched list replaces them when the (cached) metadata arrives. Order is preserved.
     */
    fun loadHero(items: List<MediaItem>) {
        val token = ++heroGeneration
        heroJob?.cancel()
        if (items.isEmpty()) {
            _heroItems.value = emptyList()
            return
        }
        _heroItems.value = items
        heroJob = viewModelScope.launch {
            val permits = kotlinx.coroutines.sync.Semaphore(2)
            val enriched = items.map { item ->
                async {
                    val branded = try {
                        permits.withPermit { brandLoader(item) }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        item
                    }
                    // TMDb may have no certification; keep the server's OfficialRating then.
                    branded.copy(certification = branded.certification ?: item.certification)
                }
            }.awaitAll()
            if (token == heroGeneration) _heroItems.value = enriched
        }
    }

    private val _comingUp=MutableStateFlow<ReleaseFeed?>(null);val comingUp:StateFlow<ReleaseFeed?> = _comingUp
    private val _comingLoading=MutableStateFlow(false);val comingLoading:StateFlow<Boolean> = _comingLoading
    private val _comingError=MutableStateFlow<String?>(null);val comingError:StateFlow<String?> = _comingError
    private var comingJob:Job?=null;private var comingGeneration=0
    private val _anticipatedMovies=MutableStateFlow<List<UpcomingRelease>>(emptyList());val anticipatedMovies:StateFlow<List<UpcomingRelease>> = _anticipatedMovies
    private val _anticipatedSeries=MutableStateFlow<List<UpcomingRelease>>(emptyList());val anticipatedSeries:StateFlow<List<UpcomingRelease>> = _anticipatedSeries
    private val _anticipatedLoading=MutableStateFlow(false);val anticipatedLoading:StateFlow<Boolean> = _anticipatedLoading
    private var anticipatedJob:Job?=null
    fun loadAnticipated(today:LocalDate,force:Boolean=false){
        if(_anticipatedLoading.value)return
        if(!force&&(_anticipatedMovies.value.isNotEmpty()||_anticipatedSeries.value.isNotEmpty()))return
        anticipatedJob?.cancel()
        anticipatedJob=viewModelScope.launch{
            _anticipatedLoading.value=true
            try{
                val tmdb=repository.anticipated(today)
                val dates=tmdb.associateBy{it.media.mediaKey}
                suspend fun fromTrakt(type:String):List<UpcomingRelease>{
                    val listed=repository.traktAnticipated(type)
                    if(listed.isEmpty())return emptyList()
                    return listed.take(10).mapIndexed{i,media->UpcomingRelease(media,dates[media.mediaKey]?.date,i+1)}
                }
                _anticipatedMovies.value=fromTrakt("movie").ifEmpty{tmdb.filter{it.media.type=="movie"}.take(10)}
                _anticipatedSeries.value=fromTrakt("series").ifEmpty{tmdb.filter{it.media.type=="series"}.take(10)}
            }
            catch(cancelled:CancellationException){throw cancelled}
            catch(_:Exception){}
            finally{_anticipatedLoading.value=false}
        }
    }
    fun refreshUpcoming(items:List<MediaItem>,today:LocalDate,force:Boolean=false){
        val token=++comingGeneration;comingJob?.cancel();_comingUp.value=null;_comingError.value=null;_comingLoading.value=false
        if(items.isEmpty())return
        comingJob=viewModelScope.launch{_comingLoading.value=true;try{val result=releaseLoader(items,today,force);if(token==comingGeneration)_comingUp.value=result}
        catch(cancelled:CancellationException){throw cancelled}catch(_:Exception){if(token==comingGeneration)_comingError.value="Coming up could not load. Check TMDb in Metadata & ratings."}
        finally{if(token==comingGeneration)_comingLoading.value=false}}
    }


    private var generation=0
    private var feedDay=LocalDate.now()
    fun refreshDay(day:LocalDate){if(day!=feedDay&&!_loading.value){feedDay=day;refresh()}}
    private var brandingJob:Job?=null
    private var artworkJob:Job?=null
    init { refresh() }
    fun refresh() {
        if (_loading.value) return
        val token=++generation;brandingJob?.cancel()
        viewModelScope.launch {
            _loading.value = true
            _error.value = null
            runCatching { feedLoader?.invoke() ?: repository.home { partial -> _feed.value=partial } }
                .onSuccess { feed->
                    _feed.value=ArtworkIndex.apply(feed)
                    val row=feed.rows.firstOrNull{it.id=="trending_movie"}
                    val first=row?.items?.firstOrNull()
                    if(first!=null&&first.logo==null)brandingJob=viewModelScope.launch{
                        val branded=try{brandLoader(first)}catch(c:CancellationException){throw c}catch(_:Exception){first}
                        if(token==generation)_feed.value=_feed.value?.let{current->current.copy(rows=current.rows.map{r->if(r.id==row?.id&&r.items.firstOrNull()?.mediaKey==first.mediaKey)r.copy(items=listOf(branded)+r.items.drop(1))else r})}
                    }
                    // Warm the textless artwork and logo for the cards the reader can see,
                    // so the details screen opens on the right image with no swap.
                    artworkJob?.cancel()
                    val targets=ArtworkIndex.targets(feed.hero.take(6)+feed.rows.flatMap{it.items.take(4)})
                    if(targets.isNotEmpty())artworkJob=viewModelScope.launch{
                        kotlinx.coroutines.delay(250)
                        val permits=kotlinx.coroutines.sync.Semaphore(2)
                        val branded=targets.map{item->async{permits.withPermit{runCatching{brandLoader(item)}.getOrNull()}}}.awaitAll().filterNotNull()
                        branded.forEach{ArtworkIndex.remember(it)}
                        if(token==generation&&branded.isNotEmpty())_feed.value=_feed.value?.let{ArtworkIndex.apply(it)}
                    }
                }
                .onFailure { _error.value = it.message ?: "Could not load Home" }
            _loading.value = false
        }
    }
}
