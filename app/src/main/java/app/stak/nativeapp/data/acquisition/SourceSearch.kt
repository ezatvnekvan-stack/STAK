package app.stak.nativeapp.data.acquisition
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import app.stak.nativeapp.data.net.AddonSearchResult
import app.stak.nativeapp.data.net.AddonSourceClient
import app.stak.nativeapp.data.net.NabFailure
import app.stak.nativeapp.data.net.NabQuery
import app.stak.nativeapp.data.net.TorznabClient
import app.stak.nativeapp.data.net.TorznabIndexer
import app.stak.nativeapp.data.SourceRelease
import app.stak.nativeapp.data.net.canImport
import app.stak.nativeapp.data.net.sourceIdentity
import app.stak.nativeapp.data.settings.warnings
object SourceSearch {
    suspend fun search(query:NabQuery,onPartial:suspend(AddonSearchResult)->Unit={},sources:SourceSettings=StoredSourceSettings()):AddonSearchResult=supervisorScope{
        val addons=listOfNotNull(sources.torrentio()?.takeIf{it.enabled})
        val comet=sources.comet()?.takeIf{it.enabled&&it.url.isNotBlank()}
        val builtInComet=comet?.let{TorznabIndexer(id="comet-builtin",name="Comet",url=it.url,apiKey="",enabled=true)}
        val indexers=(enabledIndexers(sources.indexers())+listOfNotNull(builtInComet)).distinctBy{it.id}
        require(addons.isNotEmpty()||indexers.isNotEmpty()){NO_SOURCE_ENABLED}
        val addon=async{val result=if(addons.isEmpty())AddonSearchResult(emptyList())else try{withTimeout(25_000){AddonSourceClient({addons}).search(query.type,query.imdb,query.season,query.episode){onPartial(it)}}}catch(timeout:TimeoutCancellationException){AddonSearchResult(emptyList(),listOf("Torrentio timed out. Check the connection and retry."))}catch(cancelled:CancellationException){throw cancelled}catch(_:Exception){AddonSearchResult(emptyList(),listOf("Torrentio could not finish searching. Check the configuration and connection."))};result}
        val permits=Semaphore(3)
        val nab=indexers.map{item->async{permits.withPermit{try{AddonSearchResult(withTimeout(35_000){TorznabClient().search(item,query){onPartial(AddonSearchResult(it))}})}catch(timeout:TimeoutCancellationException){AddonSearchResult(emptyList(),listOf("${item.name}: search timed out. Showing the results that arrived first."))}catch(cancelled:CancellationException){throw cancelled}catch(error:Exception){AddonSearchResult(emptyList(),listOf("${item.name}: "+if(error is NabFailure)error.message.orEmpty()else "indexer search failed. Check the URL and API key."))}}}}
        val results=listOfNotNull(addon.await())+nab.awaitAll()
        AddonSearchResult(mergeSourceCandidates(results.flatMap{it.releases}).take(5000),results.flatMap{it.warnings})
    }
}

/**
 * One row per infohash. The surviving row keeps the richest metadata, and every provider that
 * returned the hash is remembered: `providers` is a confidence signal the ranker reads.
 */
fun mergeSourceCandidates(items:List<SourceRelease>):List<SourceRelease> = items.groupBy{if(it.canImport)it.sourceIdentity else "${it.addonName}:${it.streamUrl}:${it.name}"}.values.map{group->
    val best=group.sortedWith(compareByDescending<SourceRelease>{it.torrentFileUrl!=null}.thenByDescending{it.magnetUrl!=null}.thenByDescending{it.torrentSizeBytes!=null}.thenByDescending{it.sizeBytes!=null}).first()
    val providers=group.flatMap{row->row.providers+listOfNotNull(row.addonName ?: row.indexer)}.filter{it.isNotBlank()}.toSet()
    best.copy(providers=providers)
}
