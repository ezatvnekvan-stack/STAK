package app.stak.nativeapp.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.stak.nativeapp.data.net.canImport
import app.stak.nativeapp.data.net.sourceIdentity
import app.stak.nativeapp.data.Episode
import app.stak.nativeapp.data.catalog.MediaRepository
import app.stak.nativeapp.data.TitleDetails
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import app.stak.nativeapp.data.acquisition.CachedSourceSession
import app.stak.nativeapp.data.acquisition.CachedSourceSnapshot
import app.stak.nativeapp.data.acquisition.PreparedSource
import app.stak.nativeapp.data.acquisition.seasonPackMatches
import app.stak.nativeapp.data.acquisition.SourceMaterials
import app.stak.nativeapp.data.acquisition.SourceRepository
import app.stak.nativeapp.data.acquisition.SourceSearch
import app.stak.nativeapp.data.acquisition.UnconfirmedTorrentMutation
import app.stak.nativeapp.data.library.DeliveryTracking
import app.stak.nativeapp.data.library.JellyfinPlayback
import app.stak.nativeapp.data.library.TorviaLibrary
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.net.AddonSearchResult
import app.stak.nativeapp.data.net.NabFailure
import app.stak.nativeapp.data.net.NabQuery
import app.stak.nativeapp.data.net.sharedMdbList
import app.stak.nativeapp.data.net.StreamAddonStore
import app.stak.nativeapp.data.net.TorznabStore
import app.stak.nativeapp.data.settings.warnings
import app.stak.nativeapp.data.SourceRelease
import app.stak.nativeapp.data.tracking.credentialScope
import app.stak.nativeapp.data.tracking.jellyfinScope
import app.stak.nativeapp.data.tracking.torboxScope

class TitleViewModel(private val acquisition: app.stak.nativeapp.data.acquisition.AcquisitionSettings = app.stak.nativeapp.data.acquisition.StoredAcquisitionSettings(), private val library: app.stak.nativeapp.data.library.LibrarySettings = app.stak.nativeapp.data.library.StoredLibrarySettings(), private val repository: MediaRepository = MediaRepository(), private val detailsLoader: suspend (String, String) -> TitleDetails = repository::fastDetails, private val sourceLoader: (suspend (String, String, Episode?) -> List<app.stak.nativeapp.data.SourceRelease>)? = null, private val cacheLoader:suspend(List<String>,String)->Set<String> = app.stak.nativeapp.data.acquisition.SourceRepository::cached, private val addLoader:suspend(app.stak.nativeapp.data.SourceRelease,String)->String = app.stak.nativeapp.data.acquisition.SourceRepository::add,private val uncachedAddLoader:suspend(app.stak.nativeapp.data.SourceRelease,String)->String = { source, key -> app.stak.nativeapp.data.acquisition.SourceRepository.add(source, key, requireCached = false) },private val packSizeLoader:suspend(List<String>,String)->Map<String,Long> = app.stak.nativeapp.data.acquisition.SourceRepository::torrentSizes,private val materialLoader:suspend(app.stak.nativeapp.data.SourceRelease,String)->app.stak.nativeapp.data.acquisition.PreparedSource=app.stak.nativeapp.data.acquisition.SourceMaterials::prepare,private val seasonLoader:suspend(String,Int)->List<Episode> = repository::seasonDetails,private val progressiveSearch:(suspend(app.stak.nativeapp.data.net.NabQuery,suspend(app.stak.nativeapp.data.net.AddonSearchResult)->Unit)->app.stak.nativeapp.data.net.AddonSearchResult)?=null) : ViewModel() {
    private val _detail = MutableStateFlow<TitleDetails?>(null)
    val detail: StateFlow<TitleDetails?> = _detail
    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading
    private val _ratingsLoaded = MutableStateFlow(false)
    val ratingsLoaded: StateFlow<Boolean> = _ratingsLoaded
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error
    private val _remoteWatched=MutableStateFlow<Map<String,Boolean>>(emptyMap())
    val remoteWatched:StateFlow<Map<String,Boolean>> = _remoteWatched
    private var remoteJob:kotlinx.coroutines.Job?=null
    private val _season = MutableStateFlow(1)
    val season: StateFlow<Int> = _season
    private val _episode = MutableStateFlow<Episode?>(null)
    val episode: StateFlow<Episode?> = _episode

    /** Simkl connected means Jellyfin's watched map is no longer an input for Details. */
    private fun simklConnectionActive(): Boolean = runCatching {
        val ctx = app.stak.nativeapp.data.NativeRuntime.settings.applicationContext
        app.stak.nativeapp.data.simkl.SimklRuntime.get(ctx).state.value.connected
    }.getOrDefault(false)
    private var ratingsJob:kotlinx.coroutines.Job?=null
    private var seasonGeneration=0
    private var seasonJob: kotlinx.coroutines.Job? = null
    private val loadedSeasons = mutableSetOf<Int>()
    private var preferredEpisode:Pair<Int,Int>?=null
    private val _seasonLoading = MutableStateFlow(false)
    val seasonLoading:StateFlow<Boolean> = _seasonLoading
    private val _seasonError = MutableStateFlow<String?>(null)
    val seasonError:StateFlow<String?> = _seasonError
    private var detailToken = 0
    private var detailJob: kotlinx.coroutines.Job? = null
    private var seasonArtJob: kotlinx.coroutines.Job? = null
    // The image each slot showed before the owner overrode it, so RESET restores the provider's
    // own choice instead of freezing on the override.
    private val originalArtwork = mutableMapOf<String, String?>()
    private var gridJob: kotlinx.coroutines.Job? = null
    private val _gridLoading = MutableStateFlow(false)
    val gridLoading: StateFlow<Boolean> = _gridLoading
    private var sourceToken = 0
    private var sourceJob: kotlinx.coroutines.Job? = null
    private var addedScope:String?=null
    private var requestedIdentity:String?=null
    fun ensureLoaded(type:String,id:String,source:app.stak.nativeapp.data.MediaItem?=null){
        val identity="$type:$id:${source?.jellyfinId.orEmpty()}"
        if(requestedIdentity!=identity)load(type,id,source)
    }
    fun load(type: String, id: String, source:app.stak.nativeapp.data.MediaItem?=null) {
        requestedIdentity="$type:$id:${source?.jellyfinId.orEmpty()}"
        preferredEpisode=source?.season?.let { season -> source.episode?.let { season to it } }
        val token = ++detailToken
        searchFinishedAt=0L;searchFingerprint=""
        seasonGeneration++;ratingsJob?.cancel();seasonJob?.cancel();loadedSeasons.clear();_seasonLoading.value=false;_seasonError.value=null
        seasonArtJob?.cancel();originalArtwork.clear()
        remoteJob?.cancel();_remoteWatched.value=emptyMap()
        sourceToken++
        sourceJob?.cancel()
        _cacheLoading.value=false;_cacheError.value=null;_cached.value=emptySet()
        _sources.value = emptyList();_foundSources.value=0
        _sourceError.value = null;_sourceWarnings.value=emptyList()
        _sourceLoading.value = false
        detailJob?.cancel()
        detailJob = viewModelScope.launch {
            _loading.value = true
            _error.value = null
            _ratingsLoaded.value = false
            _detail.value = source?.let { TitleDetails(it, it.genres, logo=it.logo) }
            // If the identity is already an IMDb id, warm the critic scores while the
            // metadata loads, so the ratings row fills in without a second wait.
            val quickImdb=source?.imdbId?.takeIf{it.matches(Regex("tt\\d+"))} ?: id.takeIf{it.matches(Regex("tt\\d+"))}
            if(quickImdb!=null&&type.isNotBlank())viewModelScope.launch{runCatching{app.stak.nativeapp.data.net.sharedMdbList.prefetch(quickImdb,type)}}
            runCatching { detailsLoader(type, id) }
                .onSuccess {
                    if (token != detailToken) return@onSuccess
                    val loadedDetails = it.copy(item=it.item.copy(poster=it.item.poster ?: source?.poster,background=it.item.background ?: source?.background,cinematicArtwork=it.item.cinematicArtwork ?: source?.cinematicArtwork),logo=it.logo ?: source?.logo)
                    _detail.value = applyStoredArtwork(loadedDetails)
                    startSeasonPosterLookup(loadedDetails, token)
                    loadedSeasons.addAll(it.episodes.map { ep -> ep.season })
                    _season.value = titleInitialSeason(source?.season,it.seasons)
                    _episode.value = titleInitialEpisode(it.episodes,_season.value,preferredEpisode)
                    if(it.item.isSeries && it.seasons.isNotEmpty() && _episode.value==null) selectSeason(_season.value)
                    ratingsJob=viewModelScope.launch {
                        try {
                            val enriched=repository.enrichRatings(it){ partial->
                                if(token==detailToken)_detail.value=_detail.value?.copy(imdbRating=partial.imdbRating)
                            }
                            if(token==detailToken)_detail.value=_detail.value?.copy(imdbRating=enriched.imdbRating,tomatoes=enriched.tomatoes,tomatoesReviews=enriched.tomatoesReviews,metacritic=enriched.metacritic,metacriticReviews=enriched.metacriticReviews,letterboxd=enriched.letterboxd,letterboxdVotes=enriched.letterboxdVotes,awards=enriched.awards,parental=enriched.parental)
                        }catch(c:kotlinx.coroutines.CancellationException){throw c}catch(_:Exception){}finally{
                            if(token==detailToken)_ratingsLoaded.value=true
                        }
                    }
                    if(runCatching{library.jellyfinConnected()}.getOrDefault(false) && !simklConnectionActive()) {
                        val sourceId=if(source?.isSeries==true&&source.episode!=null)source.jellyfinSeriesId else source?.jellyfinId
                        val media=it.item.copy(jellyfinId=sourceId ?: it.item.jellyfinId,jellyfinSeriesId=source?.jellyfinSeriesId ?: it.item.jellyfinSeriesId)
                        remoteJob=viewModelScope.launch {try {val states=app.stak.nativeapp.data.library.JellyfinPlayback.watchedStates(media);if(token==detailToken)_remoteWatched.value=states}catch(cancelled:kotlinx.coroutines.CancellationException){throw cancelled}catch(_:Exception){}}
                        // Resolve the streams while the user is still reading, so the first play
                        // in any Jellyfin client does not pay the remote probe.
                        val warmId=if(media.isSeries)app.stak.nativeapp.data.library.JellyfinPlayback.resolve(media,_episode.value) else media.jellyfinId
                        if(warmId!=null)viewModelScope.launch{runCatching{app.stak.nativeapp.data.library.JellyfinIntelligence.warmPlayback(warmId)}}
                    }
                }
                .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; if (token == detailToken) _error.value = "Could not load this title. Check the metadata settings and retry." }
            if (token == detailToken) _loading.value = false
        }
    }

    // ---- artwork: the owner's own picks, and textless season posters ----

    private fun overrides() = app.stak.nativeapp.data.artwork.ArtworkStore

    private fun slotUrl(current: TitleDetails, kind: app.stak.nativeapp.data.artwork.ArtworkKind, season: Int?, episode: Int?): String? =
        when (kind) {
            app.stak.nativeapp.data.artwork.ArtworkKind.Poster -> current.item.cinematicArtwork
            app.stak.nativeapp.data.artwork.ArtworkKind.Backdrop -> current.item.background
            app.stak.nativeapp.data.artwork.ArtworkKind.Logo -> current.logo ?: current.item.logo
            app.stak.nativeapp.data.artwork.ArtworkKind.SeasonPoster -> current.seasonCards.firstOrNull { it.number == season }?.poster
            app.stak.nativeapp.data.artwork.ArtworkKind.Still -> current.episodes.firstOrNull { it.season == season && it.episode == episode }?.image
        }

    /** Re-applies every stored choice over freshly loaded metadata. */
    private fun applyStoredArtwork(details: TitleDetails): TitleDetails {
        val store = overrides()
        val key = details.item.mediaKey
        fun pick(kind: app.stak.nativeapp.data.artwork.ArtworkKind, current: String?, season: Int? = null, episode: Int? = null): String? {
            val slot = app.stak.nativeapp.data.artwork.artworkKey(kind, key, season, episode)
            val chosen = store.get(slot) ?: return current
            originalArtwork.putIfAbsent(slot, current)
            return chosen
        }
        val hero = pick(app.stak.nativeapp.data.artwork.ArtworkKind.Poster, current = details.item.cinematicArtwork)
        val backdrop = pick(app.stak.nativeapp.data.artwork.ArtworkKind.Backdrop, current = details.item.background)
        val logo = pick(app.stak.nativeapp.data.artwork.ArtworkKind.Logo, current = details.logo ?: details.item.logo)
        return details.copy(
            item = details.item.copy(cinematicArtwork = hero, background = backdrop, logo = logo),
            logo = logo,
            seasonCards = details.seasonCards.map { card ->
                pick(app.stak.nativeapp.data.artwork.ArtworkKind.SeasonPoster, current = card.poster, season = card.number)
                    ?.let { card.copy(poster = it) } ?: card
            },
            episodes = details.episodes.map { ep ->
                pick(app.stak.nativeapp.data.artwork.ArtworkKind.Still, current = ep.image, season = ep.season, episode = ep.episode)
                    ?.let { ep.copy(image = it) } ?: ep
            }
        )
    }

    /** A null url clears the choice and hands the slot back to the provider. */
    fun setArtwork(kind: app.stak.nativeapp.data.artwork.ArtworkKind, url: String?, season: Int? = null, episode: Int? = null) {
        val current = _detail.value ?: return
        val slot = app.stak.nativeapp.data.artwork.artworkKey(kind, current.item.mediaKey, season, episode)
        if (slot !in originalArtwork) originalArtwork[slot] = slotUrl(current, kind, season, episode)
        overrides().put(slot, url)
        val value = if (url == null) originalArtwork[slot] else url
        _detail.value = when (kind) {
            app.stak.nativeapp.data.artwork.ArtworkKind.Poster ->
                current.copy(item = current.item.copy(cinematicArtwork = value))
            app.stak.nativeapp.data.artwork.ArtworkKind.Backdrop ->
                current.copy(item = current.item.copy(background = value))
            app.stak.nativeapp.data.artwork.ArtworkKind.Logo ->
                current.copy(logo = value ?: current.item.logo, item = current.item.copy(logo = value ?: current.item.logo))
            app.stak.nativeapp.data.artwork.ArtworkKind.SeasonPoster ->
                current.copy(seasonCards = current.seasonCards.map { if (it.number == season) it.copy(poster = value ?: it.poster) else it })
            app.stak.nativeapp.data.artwork.ArtworkKind.Still ->
                current.copy(episodes = current.episodes.map { if (it.season == season && it.episode == episode) it.copy(image = value ?: it.image) else it })
        }
    }

    /**
     * Season posters in the rail should be textless, but `/tv/{id}` only carries the titled default,
     * so each season is asked once and the answer is cached for a week. A season the owner already
     * chose is never touched.
     */
    private fun startSeasonPosterLookup(details: TitleDetails, token: Int) {
        if (!details.item.isSeries || details.seasonCards.isEmpty()) return
        if (!app.stak.nativeapp.data.artwork.ArtworkImages.available()) return
        val tmdbId = details.item.id.removePrefix("tmdb:").takeIf { it.matches(Regex("\\d+")) } ?: return
        val mediaKey = details.item.mediaKey
        val store = overrides()
        val cache = app.stak.nativeapp.data.artwork.SeasonPosterCache(NativeRuntime.settings)
        seasonArtJob?.cancel()
        seasonArtJob = viewModelScope.launch {
            val seasons = details.seasonCards.map { it.number }
                .filter { store.get(app.stak.nativeapp.data.artwork.artworkKey(app.stak.nativeapp.data.artwork.ArtworkKind.SeasonPoster, mediaKey, season = it)) == null }
            seasons.forEach { season ->
                cache.get(tmdbId, season)?.let { patchSeasonPoster(token, season, it) }
            }
            val pending = seasons.filter { !cache.fresh(tmdbId, it) }
            for (chunk in pending.chunked(2)) {
                kotlinx.coroutines.coroutineScope {
                    chunk.map { season ->
                        async {
                            val url = app.stak.nativeapp.data.artwork.ArtworkImages.textlessSeasonPoster(tmdbId, season)
                            cache.remember(tmdbId, season, url)
                            season to url
                        }
                    }.map { it.await() }.forEach { pair -> pair.second?.let { patchSeasonPoster(token, pair.first, it) } }
                }
            }
        }
    }

    private fun patchSeasonPoster(token: Int, season: Int, url: String) {
        if (token != detailToken) return
        _detail.value = _detail.value?.let { current ->
            current.copy(seasonCards = current.seasonCards.map { if (it.number == season) it.copy(poster = url) else it })
        }
    }

    private val _sources = MutableStateFlow<List<app.stak.nativeapp.data.SourceRelease>>(emptyList())
    val sources: StateFlow<List<app.stak.nativeapp.data.SourceRelease>> = _sources
    private val _sourceLoading = MutableStateFlow(false)
    val sourceLoading: StateFlow<Boolean> = _sourceLoading
    private val _sourceError = MutableStateFlow<String?>(null)
    val sourceError: StateFlow<String?> = _sourceError
    private val _sourceWarnings=MutableStateFlow<List<String>>(emptyList())
    val sourceWarnings:StateFlow<List<String>> = _sourceWarnings
    private val _cached=MutableStateFlow<Set<String>>(emptySet())
    val cached:StateFlow<Set<String>> = _cached
    private val _cacheLoading=MutableStateFlow(false)
    val cacheLoading:StateFlow<Boolean> = _cacheLoading
    private val _cacheError=MutableStateFlow<String?>(null)
    val cacheError:StateFlow<String?> = _cacheError
    private val _remainingSources=MutableStateFlow(0)
    val remainingSources:StateFlow<Int> = _remainingSources
    private val _foundSources=MutableStateFlow(0)
    val foundSources:StateFlow<Int> = _foundSources
    private val _cacheProgress=MutableStateFlow(0)
    val cacheProgress:StateFlow<Int> = _cacheProgress
    private var cacheSession:app.stak.nativeapp.data.acquisition.CachedSourceSession?=null
    private var sourceAccount=""
    private var sessionKey=""
    private var providerWarnings=emptyList<String>()
    private var packSizes=emptyMap<String,Long>()
    private val cacheMemo=linkedMapOf<String,Pair<Long,Boolean>>()
    private suspend fun memoCheck(hashes:List<String>,key:String):Set<String>{
        val account=app.stak.nativeapp.data.tracking.credentialScope(key);val now=System.currentTimeMillis()
        cacheMemo.entries.removeAll{now-it.value.first>300000}
        val fresh=hashes.filter{"$account:$it" !in cacheMemo}
        if(fresh.isNotEmpty()){
            val result=cacheLoader(fresh,key)
            fresh.forEach{cacheMemo["$account:$it"]=System.currentTimeMillis() to (it in result)}
            while(cacheMemo.size>5000)cacheMemo.remove(cacheMemo.keys.first())
        }
        return hashes.filter{cacheMemo["$account:$it"]?.second==true}.toSet()
    }
    private val _packMode=MutableStateFlow(false)
    val packMode:StateFlow<Boolean> = _packMode
    private val _added=MutableStateFlow<Map<String,String>>(emptyMap())
    val added:StateFlow<Map<String,String>> = _added
    private val _adding=MutableStateFlow<String?>(null)
    val adding:StateFlow<String?> = _adding
    private val _addError=MutableStateFlow<String?>(null)
    val addError:StateFlow<String?> = _addError

    private fun publishSources(snapshot:app.stak.nativeapp.data.acquisition.CachedSourceSnapshot,token:Int){
        if(token!=sourceToken)return
        if(sourceAccount!=app.stak.nativeapp.data.tracking.torboxScope()){
            _sources.value=emptyList();_cached.value=emptySet();_remainingSources.value=0;_foundSources.value=0
            throw kotlinx.coroutines.CancellationException("TorBox account changed")
        }
        _sources.value=snapshot.releases.map{it.copy(torrentSizeBytes=packSizes[it.infoHash]?:it.torrentSizeBytes)}
        _cached.value=snapshot.hashes;_remainingSources.value=snapshot.remaining;_cacheProgress.value=snapshot.checked;_foundSources.value=snapshot.found
        _sourceWarnings.value=providerWarnings+if(snapshot.metadataFailures>0)listOf("${snapshot.metadataFailures} releases could not be verified from torrent metadata. They remain hidden.")else emptyList()
    }
    private suspend fun packSizes(token:Int,type:String){
        if(type!="series")return
        val hashes=_sources.value.filter{app.stak.nativeapp.data.acquisition.seasonPackMatches(it.name,_season.value)&&it.infoHash !in packSizes}.mapNotNull{it.infoHash}.distinct()
        if(hashes.isEmpty())return
        val sizes=try{packSizeLoader(hashes,sessionKey)}catch(c:kotlinx.coroutines.CancellationException){throw c}catch(_:Exception){emptyMap()}
        if(token==sourceToken){packSizes=packSizes+sizes;cacheSession?.snapshot()?.let{publishSources(it,token)}}
    }
    private var searchFingerprint=""
    private var searchFinishedAt=0L
    fun loadSources(type:String,id:String,force:Boolean=false){
        val account=app.stak.nativeapp.data.tracking.torboxScope();val settings=app.stak.nativeapp.data.NativeRuntime.settings;val key=acquisition.torboxKey()
        val config=app.stak.nativeapp.data.tracking.credentialScope(com.google.gson.Gson().toJson(app.stak.nativeapp.data.net.StreamAddonStore(settings).all())+com.google.gson.Gson().toJson(app.stak.nativeapp.data.net.TorznabStore(settings).all()))
        val fingerprint=titleSourceFingerprint(account,config,type,id,_season.value,_episode.value?.episode,_packMode.value)
        if(sourceSearchInterrupted(_sourceLoading.value||_cacheLoading.value,searchFingerprint,fingerprint))invalidateSources()
        if(_sourceLoading.value||_cacheLoading.value)return
        if(!sourceRefreshDue(searchFingerprint,fingerprint,searchFinishedAt,System.currentTimeMillis(),force,_cacheError.value!=null||_sourceError.value!=null))return
        if(force)cacheMemo.clear()
        searchFingerprint=fingerprint;searchFinishedAt=0L
        if(addedScope!=account){_added.value=emptyMap();addedScope=account}
        val token=++sourceToken;sourceAccount=account;sessionKey=key
        sourceJob?.cancel()
        sourceJob=viewModelScope.launch{
            _sourceLoading.value=true;_cacheLoading.value=true;_sourceError.value=null;_cacheError.value=null
            _sources.value=emptyList();_cached.value=emptySet();_sourceWarnings.value=emptyList();providerWarnings=emptyList()
            _remainingSources.value=0;_foundSources.value=0;_cacheProgress.value=0;packSizes=emptyMap()
            if(key.isBlank()){_sourceError.value="Configure TorBox in Settings to find confirmed cached sources.";_sourceLoading.value=false;_cacheLoading.value=false;return@launch}
            val episode=if(type=="series"&&_packMode.value)_detail.value?.episodes?.firstOrNull{it.season==_season.value}else _episode.value
            val resolveFilter=sourceMatchesRequest(type,_packMode.value,_season.value,_episode.value)
            val session=app.stak.nativeapp.data.acquisition.CachedSourceSession(key,::memoCheck,materialLoader,resolveFilter);cacheSession=session
            val batches=kotlinx.coroutines.channels.Channel<app.stak.nativeapp.data.net.AddonSearchResult>(16)
            val metadata=kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.CONFLATED)
            val verifier=launch{
                var totalAttempted=0
                for(signal in metadata){
                    val deadline=System.currentTimeMillis()+20_000
                    try{
                        while(session.snapshot().remaining>0&&System.currentTimeMillis()<deadline&&totalAttempted<100){
                            val processed=session.more(12){publishSources(it,token)}
                            if(processed<=0)break
                            totalAttempted+=processed
                        }
                    }
                    catch(c:kotlinx.coroutines.CancellationException){throw c}
                    catch(_:Exception){if(token==sourceToken){publishSources(session.snapshot(),token);_cacheError.value="Some releases could not be verified. Only confirmed releases are shown."}}
                }
            }
            val producer=launch{
                try{
                    val result=if(sourceLoader!=null)app.stak.nativeapp.data.net.AddonSearchResult(sourceLoader.invoke(type,id,episode))
                    else (progressiveSearch?:{ q, emit -> app.stak.nativeapp.data.acquisition.SourceSearch.search(q,emit) })(app.stak.nativeapp.data.net.NabQuery(type,id,_detail.value?.item?.name,_detail.value?.item?.year,episode?.season,episode?.episode,_packMode.value)){batches.send(it)}
                    batches.send(result)
                }catch(c:kotlinx.coroutines.CancellationException){throw c}catch(e:Exception){batches.close(e)}finally{batches.close()}
            }
            try{
                for(batch in batches){
                    providerWarnings=(providerWarnings+batch.warnings).distinct().take(12)
                    session.accept(batch.releases);metadata.trySend(Unit)
                    session.known{publishSources(it,token)}
                }
                if(token==sourceToken)_sourceLoading.value=false
                metadata.close();verifier.join()
                packSizes(token,type)
                if(token==sourceToken&&_cacheError.value==null)searchFinishedAt=System.currentTimeMillis()
            }catch(c:kotlinx.coroutines.CancellationException){throw c}
            catch(_:Exception){if(token==sourceToken){publishSources(session.snapshot(),token);_cacheError.value="Source or TorBox cache verification could not finish. Only confirmed releases are shown. Retry search."}}
            finally{producer.cancel();metadata.cancel();verifier.cancel();if(token==sourceToken){_sourceLoading.value=false;_cacheLoading.value=false}}
        }
    }
    fun checkMoreSources(){
        if(_sourceLoading.value||_cacheLoading.value||_remainingSources.value==0)return
        val session=cacheSession?:return;val token=sourceToken
        _cacheLoading.value=true;_cacheError.value=null
        sourceJob=viewModelScope.launch{
            try{
                val deadline=System.currentTimeMillis()+20_000
                var attempted=0
                while(session.snapshot().remaining>0&&System.currentTimeMillis()<deadline&&attempted<100){
                    val processed=session.more(12){publishSources(it,token)}
                    if(processed<=0)break
                    attempted+=processed
                }
                packSizes(token,_detail.value?.item?.type?:"movie")
            }
            catch(c:kotlinx.coroutines.CancellationException){throw c}
            catch(_:Exception){if(token==sourceToken){publishSources(session.snapshot(),token);_cacheError.value="Could not verify the next releases. Only confirmed releases are shown."}}
            finally{if(token==sourceToken)_cacheLoading.value=false}
        }
    }

    fun refreshWatched(media:app.stak.nativeapp.data.MediaItem){
        if(!library.jellyfinConnected() || simklConnectionActive())return
        val token=detailToken;val account=app.stak.nativeapp.data.tracking.jellyfinScope()
        remoteJob?.cancel();remoteJob=viewModelScope.launch{try{val values=app.stak.nativeapp.data.library.JellyfinPlayback.watchedStates(media);if(token==detailToken&&account==app.stak.nativeapp.data.tracking.jellyfinScope())_remoteWatched.value=values}catch(cancelled:kotlinx.coroutines.CancellationException){throw cancelled}catch(_:Exception){}}
    }
    fun selectSeason(season: Int) {
        invalidateSources()
        _season.value = season
        _episode.value = _detail.value?.episodes?.firstOrNull { it.season == season }
        val request=++seasonGeneration
        seasonJob?.cancel();_seasonLoading.value=false;_seasonError.value=null
        val current=_detail.value ?: return
        if(season in loadedSeasons || !current.item.isSeries) return
        val token=detailToken
        _seasonLoading.value=true
        seasonJob=viewModelScope.launch {
            try {
                val rows=seasonLoader(current.item.id,season)
                if(token==detailToken && request==seasonGeneration && _season.value==season){
                    loadedSeasons+=season
                    _detail.value=_detail.value?.let { it.copy(episodes=(it.episodes.filterNot { ep -> ep.season==season }+rows).sortedWith(compareBy({ep->ep.season},{ep->ep.episode}))) }
                    _episode.value=rows.firstOrNull{ep->preferredEpisode==(ep.season to ep.episode)} ?: rows.firstOrNull()
                }
            } catch(c:kotlinx.coroutines.CancellationException){throw c}
            catch(_:Exception){if(token==detailToken && request==seasonGeneration)_seasonError.value="This season could not load. Tap to retry."}
            finally{if(token==detailToken && request==seasonGeneration && _season.value==season)_seasonLoading.value=false}
        }
    }

    /** Loads the remaining seasons for the rating grid without changing the visible season. */
    fun loadAllSeasonsForGrid() {
        val current = _detail.value ?: return
        if (!current.item.isSeries) return
        val missing = titleMissingSeasons(current.seasons,loadedSeasons)
        if (missing.isEmpty() || _gridLoading.value) return
        val token = detailToken
        gridJob?.cancel()
        _gridLoading.value = true
        gridJob = viewModelScope.launch {
            try {
                for (season in missing) {
                    if (token != detailToken) return@launch
                    try {
                        val rows = seasonLoader(current.item.id, season)
                        if (token != detailToken) return@launch
                        loadedSeasons += season
                        _detail.value = _detail.value?.let {
                            it.copy(episodes = (it.episodes.filterNot { ep -> ep.season == season } + rows)
                                .sortedWith(compareBy({ ep -> ep.season }, { ep -> ep.episode })))
                        }
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                    }
                }
            } finally {
                if (token == detailToken) _gridLoading.value = false
            }
        }
    }

    fun selectEpisode(episode: Episode) {
        invalidateSources()
        _season.value = episode.season
        _episode.value = episode
    }
    private fun invalidateSources() {
        searchFinishedAt=0L;searchFingerprint=""
        sourceToken++
        sourceJob?.cancel();cacheSession=null;_remainingSources.value=0;_foundSources.value=0;_cacheProgress.value=0
        _sources.value = emptyList()
        _sourceError.value = null;_sourceWarnings.value=emptyList()
        _sourceLoading.value = false
        _cacheLoading.value=false;_cacheError.value=null;_cached.value=emptySet()
    }
    fun setPackMode(value:Boolean) { if(value!=_packMode.value){invalidateSources();_packMode.value=value} }
    fun addSource(source:app.stak.nativeapp.data.SourceRelease,allowUncached:Boolean=false) {
        val isCached=source.infoHash in _cached.value
        if(!app.stak.nativeapp.data.acquisition.canAddSource(source.canImport,isCached,sourceAccount==app.stak.nativeapp.data.tracking.torboxScope(),allowUncached))return
        val hash=source.sourceIdentity
        if(_adding.value!=null||hash in _added.value)return
        _adding.value=hash;_addError.value=null
        val selectedMedia=_detail.value?.item;val selectedEpisode=_episode.value
        val accountScope=app.stak.nativeapp.data.tracking.torboxScope();val addKey=acquisition.torboxKey()
        viewModelScope.launch {
            try { val id=if(allowUncached&&!isCached)uncachedAddLoader(source,addKey) else addLoader(source,addKey);if(accountScope==app.stak.nativeapp.data.tracking.torboxScope()){
                    _added.value=_added.value+(hash to id)
                    runCatching{app.stak.nativeapp.data.library.DeliveryTracking.record(id,acquisition.torboxKey(),selectedMedia,selectedEpisode,source)}.onFailure{_addError.value="Added to TorBox, but the local delivery record could not be saved. Do not add it again."}
                    // STAK library: tag the confirmed add, then start the sync chain in the
                    // background (the Library screen reloads when Jellyfin indexes it).
                    runCatching{app.stak.nativeapp.data.library.TorviaLibrary.afterAdd(id,selectedMedia?.isSeries==true)}
                } }
            catch(cancelled:kotlinx.coroutines.CancellationException){throw cancelled}
            catch(error:app.stak.nativeapp.data.net.NabFailure){_addError.value=error.message}
            catch(_:app.stak.nativeapp.data.acquisition.UnconfirmedTorrentMutation){_addError.value="The request may have reached TorBox. Refresh your TorBox library before attempting to add it again."}
            catch(_:Exception){_addError.value="Could not add this release to TorBox. Check your key, account limits and connection."}
            finally{_adding.value=null}
        }
    }
}

