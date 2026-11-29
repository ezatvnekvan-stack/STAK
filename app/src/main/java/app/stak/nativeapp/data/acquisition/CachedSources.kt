package app.stak.nativeapp.data.acquisition
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import app.stak.nativeapp.data.catalog.bestQualityOrder
import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.net.NabFailure
import app.stak.nativeapp.data.net.NabMaterial
import app.stak.nativeapp.data.net.TorznabClient
import app.stak.nativeapp.data.net.TorznabIndexer
import app.stak.nativeapp.data.net.TorznabStore
import app.stak.nativeapp.data.settings.normalized
import app.stak.nativeapp.data.SourceRelease
import app.stak.nativeapp.data.tracking.credentialScope
import app.stak.nativeapp.data.net.canImport
import app.stak.nativeapp.data.net.sourceIdentity

data class PreparedSource(val source:SourceRelease,val material:NabMaterial)

/** Small, RAM-only private torrent cache, partitioned by account and indexer credentials. */
object SourceMaterials {
    private data class Entry(val at:Long,val material:NabMaterial,val bytes:Int)
    private val entries=linkedMapOf<String,Entry>()
    private val permits=Semaphore(6)
    private val indexerPermits=java.util.concurrent.ConcurrentHashMap<String,Semaphore>()
    private fun identity(source:SourceRelease,key:String,indexer:TorznabIndexer)=credentialScope("${credentialScope(key)}|${indexer.id}|${indexer.url}|${indexer.apiKey}|${source.sourceToken?:source.torrentFileUrl}")
    private fun material(source:SourceRelease,entry:NabMaterial):PreparedSource {
        val hash=when(entry){is NabMaterial.Torrent->torrentInfoHash(entry.upload);is NabMaterial.Magnet->entry.input.identity}
        if(!hash.matches(Regex("[a-f0-9]{40}")))throw NabFailure("No supported TorBox cache identifier was available.")
        if(source.infoHash!=null&&source.infoHash.lowercase()!=hash)throw NabFailure("Torrent metadata changed. Refresh sources before adding.")
        return PreparedSource(source.copy(infoHash=hash),entry)
    }
    suspend fun prepare(source:SourceRelease,key:String):PreparedSource=withContext(Dispatchers.Default){
        val torznabId=source.torznabIndexerId
        val torrentUrl=source.torrentFileUrl
        if(torznabId==null||torrentUrl==null){
            val input=parseMagnetInput(source.magnetUrl?:source.infoHash?:throw NabFailure("No torrent metadata was available."))
            return@withContext material(source,NabMaterial.Magnet(input))
        }
        val indexer=TorznabStore(NativeRuntime.settings).read().firstOrNull{it.id==torznabId&&it.enabled}?:throw NabFailure("This indexer is no longer enabled. Refresh sources.")
        val id=identity(source,key,indexer)
        val gateKey=credentialScope(indexer.id+indexer.url+indexer.apiKey)
        val fetch:suspend()->NabMaterial={TorznabClient().torrent(indexer,source)}
        synchronized(entries){entries.entries.removeAll{System.currentTimeMillis()-it.value.at>120000};entries[id]}?.let{return@withContext material(source,it.material)}
        permits.withPermit{indexerPermits.getOrPut(gateKey){Semaphore(1)}.withPermit indexer@{
            synchronized(entries){entries[id]}?.let{return@indexer material(source,it.material)}
            currentCoroutineContext().ensureActive()
            val fetched=fetch()
            currentCoroutineContext().ensureActive()
            val ready=material(source,fetched)
            val size=if(fetched is NabMaterial.Torrent)fetched.upload.bytes.size else (fetched as NabMaterial.Magnet).input.magnet.length
            synchronized(entries){
                entries[id]=Entry(System.currentTimeMillis(),fetched,size)
                while(entries.size>32||entries.values.sumOf{it.bytes}>16*1024*1024)entries.remove(entries.keys.first())
            };ready
        }}
    }
}

data class CachedSourceSnapshot(val releases:List<SourceRelease>,val hashes:Set<String>,val remaining:Int,val checked:Int,val metadataFailures:Int,val found:Int=0)

/** Verified results stream independently of provider and metadata completion order. */
class CachedSourceSession(private val key:String,private val check:suspend(List<String>,String)->Set<String>,private val prepare:suspend(SourceRelease,String)->PreparedSource=SourceMaterials::prepare,private val resolveFilter:(SourceRelease)->Boolean={true}){
    private val guard=Any()
    private val checking=kotlinx.coroutines.sync.Mutex()
    private val resolving=kotlinx.coroutines.sync.Mutex()
    private val candidates=linkedMapOf<String,SourceRelease>()
    private val checked=mutableSetOf<String>();private val cached=mutableSetOf<String>();private val attempted=mutableSetOf<String>();private var failures=0
    fun accept(items:List<SourceRelease>)=synchronized(guard){
        for(source in items.filter{it.canImport}){
            val id=source.sourceIdentity
            if(candidates.size<5000||id in candidates)candidates[id]=candidates[id]?.let{old->
                val normalized=if(old.infoHash!=null&&source.infoHash==null)source.copy(infoHash=old.infoHash)else source
                mergeSourceCandidates(listOf(old,normalized)).single()
            }?:source
        }
    }
    /**
     * Every candidate that resolved to an infohash, cached or not. The sheet's `cachedOnly` filter
     * decides what is shown, so the CACHED / ALL switch never needs a second search.
     */
    fun snapshot():CachedSourceSnapshot=synchronized(guard){CachedSourceSnapshot(mergeSourceCandidates(candidates.values.filter{it.infoHash!=null}),cached.toSet(),candidates.count{(id,s)->s.infoHash==null&&id !in attempted&&resolveFilter(s)},checked.size,failures,candidates.size)}
    suspend fun known(update:suspend(CachedSourceSnapshot)->Unit){
        checking.lock()
        try{
            val hashes=synchronized(guard){bestQualityOrder(candidates.values.toList(),emptySet(),false).mapNotNull{it.infoHash?.lowercase()}.filter{it.matches(Regex("[a-f0-9]{40}"))&&it !in checked}.distinct()}
            for(batch in hashes.chunked(80)){
                currentCoroutineContext().ensureActive()
                val result=check(batch,key).intersect(batch.toSet())
                synchronized(guard){checked+=batch;cached+=result}
                update(snapshot())
            }
            update(snapshot())
        }finally{checking.unlock()}
    }
    suspend fun more(limit:Int=8,update:suspend(CachedSourceSnapshot)->Unit):Int{
        resolving.lock()
        try{
            val next=synchronized(guard){
                bestQualityOrder(candidates.filter{(id,s)->s.infoHash==null&&id !in attempted&&resolveFilter(s)}.values.toList(),emptySet(),false).take(limit.coerceIn(0,32)).also{rows->rows.forEach{attempted+=it.sourceIdentity}}
            }
            for(group in next.chunked(6))supervisorScope{
                val completed=kotlinx.coroutines.channels.Channel<Pair<String,SourceRelease?>>(3)
                val check=kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.CONFLATED)
                val cacheWorker=async{
                    for(ignored in check){delay(150);known(update)}
                }
                val jobs=group.map{source->launch{
                    val result=try{prepare(source,key).source}catch(c:CancellationException){throw c}catch(_:Exception){null}
                    completed.send(source.sourceIdentity to result)
                }}
                try{
                    repeat(group.size){
                        val (id,source)=completed.receive()
                        synchronized(guard){if(source==null)failures++ else candidates[id]=source}
                        check.trySend(Unit)
                    }
                }finally{check.close();jobs.forEach{it.cancel()};completed.cancel()}
                cacheWorker.await()
            }
            return next.size
        }finally{resolving.unlock()}
    }
}
