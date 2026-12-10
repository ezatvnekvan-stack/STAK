package app.stak.nativeapp.data.catalog
import app.stak.nativeapp.data.SourceRelease
private val uhd=Regex("(?i)2160p|\\b4K\\b")
private val fullHd=Regex("(?i)1080p")
private val hd=Regex("(?i)720p")
private val sd=Regex("(?i)480p")
private val damaged=Regex("(?i)\\b(?:CAM|HDCAM|HDTS|TELESYNC|TELECINE|SCR|SCREENER)\\b")
private val remuxName=Regex("(?i)\\bREMUX\\b")
private val discName=Regex("(?i)BLU[ -]?RAY|BDRIP|BDMV|BDREMUX")
private val webName=Regex("(?i)WEB[ -]?DL|\\bWEB\\b")
private val broadcastName=Regex("(?i)WEBRIP|HDTV")
private val losslessName=Regex("(?i)TRUE[ .-]?HD|DTS[ .-]?(?:HD|X)|\\bFLAC\\b|\\bPCM\\b")
private val fakeUhdName=Regex("(?i)\\b(?:BRRIP|BDRIP)\\b|\\bAI[ ._-]?UPSCAL")
private val hdr10PlusName=Regex("(?i)hdr10\\+|hdr10plus|hdr10[ .-]plus")
fun sourceResolutionRank(source:SourceRelease):Int {
    val text=source.resolution+" "+source.name
    return when{uhd.containsMatchIn(text)->4;fullHd.containsMatchIn(text)->3;hd.containsMatchIn(text)->2;sd.containsMatchIn(text)->1;else->0}
}
private fun sourceTier(source:SourceRelease):Int {
    val name=source.name.replace('.', ' ').replace('_',' ')
    if(damaged.containsMatchIn(name))return -1
    if(source.remux||remuxName.containsMatchIn(name))return 5
    if(discName.containsMatchIn(name))return 4
    if(source.webdl||webName.containsMatchIn(name))return 3
    if(broadcastName.containsMatchIn(name))return 2
    return 1
}
private fun losslessAudio(source:SourceRelease)=losslessName.containsMatchIn(source.name)

/** A 2160p BRRip/BDRip or an explicit AI upscale is not a real UHD release. */
private fun effectiveResolution(source:SourceRelease):Int {
    val rank=sourceResolutionRank(source)
    return if(rank>=4&&(source.upscaled||fakeUhdName.containsMatchIn(source.name)))3 else rank
}

/** Release kind: 5 remux, 4 Blu-ray, 3 WEB-DL, 2 WEBRip/HDTV, 1 anything else. */
private fun sourceKind(source:SourceRelease):Int {
    val facts=releaseFacts(source.name)
    return when{
        source.remux||facts.remux->5
        facts.bluRay->4
        source.webdl||facts.webDl->3
        facts.webRip->2
        else->1
    }
}

private fun groupCategory(kind:Int,resolution:Int):GroupCategory=when{
    kind==5->GroupCategory.REMUX
    kind<=3->GroupCategory.WEB
    resolution>=4->GroupCategory.UHD_BLURAY
    else->GroupCategory.HD_BLURAY
}

/** 3 for TRaSH tier 1, 2 for tier 2, 1 for tier 3, 0 unknown. LQ is handled as a source demotion. */
private fun groupScore(source:SourceRelease,category:GroupCategory):Int {
    val group=releaseFacts(source.name).group?:return 0
    if(isTrashLq(group))return 0
    val tier=trashTier(group,category)?:return 0
    return (4-tier).coerceIn(1,3)
}

/** HDR ladder: Dolby Vision > HDR10+ > HDR10/HLG > SDR. */
private fun dynamicRange(source:SourceRelease):Int = when {
    source.dolbyVision->3
    hdr10PlusName.containsMatchIn(source.name)->2
    source.hdr->1
    else->0
}

/** A TRaSH LQ group drops one source step (a WEB-DL becomes WEBRip-like). */
private fun trustedKind(source:SourceRelease,kind:Int):Int {
    val group=releaseFacts(source.name).group ?: return kind
    return if(isTrashLq(group)&&kind>1)kind-1 else kind
}

/** A 2160p film under ~8 GB (or an episode under ~2.5 GB) is a micro encode, not a quality pick. */
private fun sizePlausible(source:SourceRelease,resolution:Int):Int {
    val bytes=(source.sizeBytes?:source.torrentSizeBytes)?:return 1
    if(bytes<100L*1024*1024)return 1
    val gb=bytes/1073741824.0
    val episodic=releaseEpisode(source.name)!=null
    val minimum=when{
        resolution>=4->if(episodic)2.0 else 8.0
        resolution==3->if(episodic)0.35 else 1.2
        else->0.0
    }
    return if(gb>=minimum)1 else 0
}

/** Some indexers report a placeholder 999 for every row; only 1..998 counts as a real seed count. */
private fun realSeeders(seeders:Int):Int = if(seeders in 1..998) seeders else 0

private data class QualityKey(
    val source:SourceRelease,
    val clean:Int,
    val resolution:Int,
    val kind:Int,
    val group:Int,
    val trust:Int,
    val sizeOk:Int,
    val dynamicRange:Int,
    val audio:Int,
    val atmos:Int,
    val providers:Int,
    val cached:Int,
    val alive:Int,
    val hun:Int,
    val seeders:Int
)

/**
 * Resolution first (the owner's choice), then source kind, TRaSH group tier, a size sanity check,
 * HDR/audio, how many providers carried the same infohash, cache state and finally seeders.
 *
 * The sort is stable: two releases that tie keep the provider order, so the UI never shuffles rows
 * between refreshes.
 */
fun bestQualityOrder(items:List<SourceRelease>,cached:Set<String>,preferHun:Boolean):List<SourceRelease> = items.map{source->
    val tier=sourceTier(source)
    val resolution=effectiveResolution(source)
    val kind=trustedKind(source,sourceKind(source))
    val category=groupCategory(kind,resolution)
    val seeders=realSeeders(source.seeders)
    val isCached=source.infoHash in cached
    QualityKey(
        source=source,
        clean=if(tier<0)0 else 1,
        resolution=resolution,
        kind=kind,
        group=groupScore(source,category),
        trust=if(source.trash)0 else 1,
        sizeOk=sizePlausible(source,resolution),
        dynamicRange=dynamicRange(source),
        audio=if(losslessAudio(source))1 else 0,
        atmos=if(source.atmos)1 else 0,
        providers=source.providers.size,
        cached=if(isCached)1 else 0,
        alive=if(seeders==0&&!isCached)0 else 1,
        hun=if(preferHun&&"HUN" in source.languages)1 else 0,
        seeders=seeders
    )
}.sortedWith(
    compareByDescending<QualityKey>{it.clean}
        .thenByDescending{it.resolution}
        .thenByDescending{it.kind}
        .thenByDescending{it.group}
        .thenByDescending{it.trust}
        .thenByDescending{it.sizeOk}
        .thenByDescending{it.dynamicRange}
        .thenByDescending{it.audio}
        .thenByDescending{it.atmos}
        .thenByDescending{it.providers}
        .thenByDescending{it.cached}
        .thenByDescending{it.alive}
        .thenByDescending{it.hun}
        .thenByDescending{it.seeders}
).map{it.source}
fun sourceQualitySummary(source:SourceRelease):String=listOfNotNull(
    when(sourceResolutionRank(source)){4->"4K";3->"1080p";2->"720p";1->"480p";else->null},
    if(sourceTier(source)==5)"Remux" else if(sourceTier(source)==4)"Blu-ray" else if(source.webdl)"WEB-DL" else null,
    if(source.dolbyVision)"Dolby Vision" else if(source.hdr)"HDR" else null,
    if(losslessAudio(source)&&source.atmos)"Lossless Atmos" else if(losslessAudio(source))"Lossless audio" else if(source.atmos)"Atmos" else null
).joinToString(" · ")
