package app.stak.nativeapp.data

import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
object SourceSearch {
    suspend fun search(query:NabQuery,onPartial:suspend(AddonSearchResult)->Unit={}):AddonSearchResult=supervisorScope{
        val settings=NativeRuntime.settings
        val addons=StreamAddonStore(settings).all().filter{it.enabled}
        val indexers=TorznabStore(settings).all().filter{it.enabled}
        require(addons.isNotEmpty()||indexers.isNotEmpty()){"Torrentio is disabled and no Torznab indexer is enabled."}
        val addon=async{val result=if(addons.isEmpty())AddonSearchResult(emptyList())else try{withTimeout(25_000){AddonSourceClient({addons}).search(query.type,query.imdb,query.season,query.episode){onPartial(it)}}}catch(timeout:TimeoutCancellationException){AddonSearchResult(emptyList(),listOf("Torrentio timed out. Check the connection and retry."))}catch(cancelled:CancellationException){throw cancelled}catch(_:Exception){AddonSearchResult(emptyList(),listOf("Torrentio could not finish searching. Check the configuration and connection."))};result}
        val permits=Semaphore(3)
        val nab=indexers.map{item->async{permits.withPermit{try{AddonSearchResult(withTimeout(35_000){TorznabClient().search(item,query){onPartial(AddonSearchResult(it))}})}catch(timeout:TimeoutCancellationException){AddonSearchResult(emptyList(),listOf("${item.name}: search timed out. Showing the results that arrived first."))}catch(cancelled:CancellationException){throw cancelled}catch(error:Exception){AddonSearchResult(emptyList(),listOf("${item.name}: "+if(error is NabFailure)error.message.orEmpty()else "indexer search failed. Check the URL and API key."))}}}}
        val results=listOf(addon.await())+nab.awaitAll()
        AddonSearchResult(mergeSourceCandidates(results.flatMap{it.releases}).take(5000),results.flatMap{it.warnings})
    }
}

fun mergeSourceCandidates(items:List<SourceRelease>):List<SourceRelease> = items.groupBy{if(it.canImport)it.sourceIdentity else "${it.addonName}:${it.streamUrl}:${it.name}"}.values.map{group->
    group.sortedWith(compareByDescending<SourceRelease>{it.torrentFileUrl!=null}.thenByDescending{it.magnetUrl!=null}.thenByDescending{it.torrentSizeBytes!=null}.thenByDescending{it.sizeBytes!=null}).first()
}
