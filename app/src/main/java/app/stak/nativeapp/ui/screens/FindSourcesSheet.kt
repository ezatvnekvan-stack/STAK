@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class,androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package app.stak.nativeapp.ui.screens
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import com.skydoves.flexible.bottomsheet.material3.FlexibleBottomSheet
import com.skydoves.flexible.core.*
import dev.chrisbanes.haze.HazeState
import app.stak.nativeapp.ui.components.recordGlassSource

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import app.stak.nativeapp.data.*
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import coil.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import app.stak.nativeapp.data.acquisition.filteredSources
import app.stak.nativeapp.data.acquisition.resolutionStamp
import app.stak.nativeapp.data.acquisition.seasonPackMatches
import app.stak.nativeapp.data.acquisition.SourceFilters
import app.stak.nativeapp.data.acquisition.SourceSpecs
import app.stak.nativeapp.data.catalog.QualityReport
import app.stak.nativeapp.data.catalog.sourceQualityReport
import app.stak.nativeapp.data.Episode
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.net.DirectServices
import app.stak.nativeapp.data.net.number
import app.stak.nativeapp.data.net.text
import app.stak.nativeapp.data.net.TorBoxFile
import app.stak.nativeapp.data.SourceRelease
import app.stak.nativeapp.data.net.canImport
import app.stak.nativeapp.data.net.sourceIdentity
import app.stak.nativeapp.data.acquisition.sourceSpecs

@Composable fun FindSourcesSheet(media:MediaItem,episodes:List<Episode>,viewModel:TitleViewModel,onDismiss:()->Unit,onOpenSettings:()->Unit,onOpenLibrary:()->Unit) {
    var qualityReport by remember{mutableStateOf<QualityReport?>(null)}
    val all by viewModel.sources.collectAsState();val loading by viewModel.sourceLoading.collectAsState();val error by viewModel.sourceError.collectAsState()
    val remaining by viewModel.remainingSources.collectAsState();val checkedCount by viewModel.cacheProgress.collectAsState();val found by viewModel.foundSources.collectAsState()
    val cached by viewModel.cached.collectAsState();val checking by viewModel.cacheLoading.collectAsState();val cacheError by viewModel.cacheError.collectAsState()
    val season by viewModel.season.collectAsState();val episode by viewModel.episode.collectAsState();val packs by viewModel.packMode.collectAsState()
    val added by viewModel.added.collectAsState();val adding by viewModel.adding.collectAsState();val addError by viewModel.addError.collectAsState()
    val glyphSignals=LocalGlyphSignals.current
    val sheetOverlay=app.stak.nativeapp.ui.components.LocalSheetOverlay.current
    DisposableEffect(Unit){sheetOverlay.open=true;onDispose{sheetOverlay.open=false}}
    var acknowledgedAdds by remember(media.mediaKey){mutableStateOf(added.toMap())}
    LaunchedEffect(added){
        if(added.any{(source,id)->acknowledgedAdds[source]!=id})glyphSignals?.added()
        acknowledgedAdds=added.toMap()
    }
    var filters by remember(media.mediaKey){mutableStateOf(SourceFilters())};var advanced by remember{mutableStateOf(false)};var showAll by remember(season){mutableStateOf(false)}
    var fileId by remember{mutableStateOf<String?>(null)};var files by remember{mutableStateOf<List<TorBoxFile>>(emptyList())};var fileBusy by remember{mutableStateOf(false)};var fileError by remember{mutableStateOf<String?>(null)}
    var confirmUncached by remember{mutableStateOf<app.stak.nativeapp.data.SourceRelease?>(null)}
    val scope=rememberCoroutineScope();val context=LocalContext.current
    val key=remember{app.stak.nativeapp.data.acquisition.StoredAcquisitionSettings().torboxKey()}
    val shown=remember(all,cached,filters,season,packs,showAll,media.isSeries){filteredSources(all,cached,filters,season,packs&&media.isSeries,showAll)}
    LaunchedEffect(media.mediaKey,season,episode?.episode,packs){viewModel.loadSources(media.type,media.mediaKey)}
    fun refresh(){viewModel.loadSources(media.type,media.mediaKey,force=true)}
    val sourceWarnings by viewModel.sourceWarnings.collectAsState()
    var manageSources by remember{mutableStateOf(false)}
    val sheetLayer=androidx.compose.ui.graphics.rememberGraphicsLayer()
    val sheetSource=remember(sheetLayer){app.stak.nativeapp.ui.components.GlassSource(sheetLayer,crossWindow=true,hazeState=HazeState())}
    val reduced=LocalReducedMotion.current
    val listState=rememberLazyListState()
    val sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)
    val listMaxHeight=androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp*.85f

    androidx.compose.runtime.CompositionLocalProvider(app.stak.nativeapp.ui.components.LocalGlassSource provides sheetSource) {
    ModalBottomSheet(
        onDismissRequest=onDismiss,
        sheetState=sheetState,
        containerColor=StakSurface2,
        contentColor=StakText,
        shape=RoundedCornerShape(topStart=24.dp,topEnd=24.dp),
        dragHandle={
            Row(Modifier.fillMaxWidth().height(32.dp),horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically){
                Box(Modifier.width(36.dp).height(3.dp).clip(CircleShape).background(Color(0x55FFFFFF)))
            }
        }
    ) {
        app.stak.nativeapp.ui.components.SmoothDialogWindow()
        val sheetContentView=androidx.compose.ui.platform.LocalView.current
        if(manageSources)Box(Modifier.fillMaxWidth().heightIn(max=listMaxHeight)){SourcesSettings(onBack={manageSources=false;refresh()})} else LazyColumn(
            state=listState,
            modifier=Modifier.fillMaxWidth().heightIn(max=listMaxHeight).recordGlassSource(sheetSource,sheetContentView).background(StakSurface2),
            contentPadding=PaddingValues(14.dp,6.dp,14.dp,140.dp),
            verticalArrangement=Arrangement.spacedBy(10.dp)
        ) {
            item(key="header") {
                SourceSheetHeader(media,loading,checking,onDismiss,::refresh)
            }
            if(media.isSeries)item(key="series") {
                val seasons=(viewModel.detail.value?.seasons.orEmpty()+episodes.map{it.season}+season).distinct().sorted()
                SegmentedBar(
                    items=seasons,
                    selected=season,
                    label={if(it==0)"SP" else "S$it"},
                    onSelect={viewModel.selectSeason(it)},
                    accessibilityLabel={if(it==0)"Specials" else "Season $it"},
                    testTagPrefix="sheet-season"
                )
                Spacer(Modifier.height(8.dp))
                StakTabs(listOf("packs" to "Season packs","episode" to "Episode"),if(packs)"packs"else "episode",{viewModel.setPackMode(it=="packs")})
                if(!packs){
                    Spacer(Modifier.height(8.dp))
                    val numbers=episodes.filter{it.season==season}.map{it.episode}.distinct().sorted()
                    if(numbers.isNotEmpty())SegmentedBar(
                        items=numbers,
                        selected=episode?.episode ?: numbers.first(),
                        label={"E$it"},
                        onSelect={number->episodes.firstOrNull{it.season==season&&it.episode==number}?.let{viewModel.selectEpisode(it)}},
                        accessibilityLabel={"Episode $it"},
                        testTagPrefix="sheet-episode"
                    )
                }
            }
            item(key="filters") {
                SourceFilterMarks(all,cached,filters,{filters=it},{manageSources=true},{advanced=true})
            }
            item(key="count") {
                Row(Modifier.fillMaxWidth().padding(top=2.dp),verticalAlignment=Alignment.Bottom){
                    Text("RELEASES",fontFamily=DotoFont,fontWeight=FontWeight.Bold,fontSize=15.sp,color=StakText)
                    Spacer(Modifier.weight(1f))
                    Text(sourcesCountLabel(shown.size,found,filters.cachedOnly),fontFamily=SpaceMonoFont,fontSize=9.5.sp,color=StakTextMuted)
                }
            }
            if(key.isBlank())item(key="nokey") {Text("Set your TorBox API key in Settings to check cache and add torrents.",fontFamily=SpaceMonoFont,fontSize=11.sp,color=StakTextMuted);StakButton("Configure TorBox",{onDismiss();onOpenSettings()})}
            if(loading||checking)item(key="busy") {Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){StakLottie(StakAnimation.Search,Modifier.size(30.dp),loop=true);Text(if(loading)"Searching torrent sources…" else "Checking TorBox cache…",fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=16.sp,color=StakTextMuted)}}
            if(loading||checking)item(key="provider-progress"){
                val progress=sourcesProviderProgress(all)
                if(progress!=null)Text(progress,fontFamily=SpaceMonoFont,fontSize=9.5.sp,lineHeight=14.sp,color=StakTextMuted)
            }
            (error ?: cacheError)?.let{message->item(key="error") {Text(message,fontFamily=SpaceMonoFont,fontSize=11.sp,color=Color(0xFFFFB86B));StakButton("Retry search",::refresh,enabled=!loading&&!checking)}}
            if(remaining>0&&!loading)item(key="more-checks"){StakButton(sourcesRemainingLabel(remaining),{viewModel.checkMoreSources()},enabled=!checking,compact=true);Text(sourcesRemainingNote(remaining),fontFamily=SpaceMonoFont,fontSize=11.sp,color=StakTextMuted)}
            sourceWarnings.forEach{warning->item(key="warn:$warning"){Text(warning,fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=18.sp,color=Color(0xFFFFB86B))}}
            addError?.let{message->item(key="add-error"){Text(message,fontFamily=SpaceMonoFont,fontSize=11.sp,color=StakAccentInk)}}
            if(!loading&&!checking&&shown.isEmpty())item(key="empty") {
                Text(sourcesEmptyTitle(filters,packs,media.isSeries,showAll,remaining),fontFamily=DotoFont,fontWeight=FontWeight.Bold,fontSize=21.sp,color=StakText)
                Text(sourcesEmptyBody(found),fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=17.sp,color=StakTextMuted)
                StakButton("Clear source filters",{filters=SourceFilters(cachedOnly=filters.cachedOnly);showAll=true})
            }
            itemsIndexed(shown,key={_,source->source.sourceIdentity}){_,source->
                val torrentId=added[source.sourceIdentity]
                SourceReleaseCard(source,source.infoHash in cached,torrentId!=null,adding==source.sourceIdentity,onAdd={if(source.infoHash in cached)viewModel.addSource(source) else confirmUncached=source},onFiles={
                    if(torrentId!=null){fileId=torrentId;files=emptyList();fileBusy=true;fileError=null;scope.launch{try{files=DirectServices.torrents(key).firstOrNull{it.id==torrentId}?.files.orEmpty()}catch(cancelled:CancellationException){throw cancelled}catch(_:Exception){fileError="Could not load the added release. Open your TorBox library or retry."}finally{fileBusy=false}}}

                },canAdd=key.isNotBlank()&&source.canImport&&(source.infoHash in cached||!filters.cachedOnly),suggested=false,season=if(media.isSeries)season else null,episodeCount=episodes.count{it.season==season},onInspect={qualityReport=sourceQualityReport(source.copy(cached=source.infoHash in cached))})
            }
            if(media.isSeries&&packs)item(key="showall") {
                val hidden=sourcesHiddenEpisodes(all,cached,filters,season)
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text(if(showAll)"All matching releases" else "Show individual episodes ($hidden)",fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=16.sp,color=StakTextMuted,modifier=Modifier.weight(1f))
                    Text(if(showAll)"Packs only" else "Show all",fontFamily=SpaceMonoFont,fontSize=11.sp,color=StakText,modifier=Modifier.clickable{showAll=!showAll}.padding(vertical=10.dp))
                }
            }
        }
    }
    qualityReport?.let{val comparisons=remember(all,cached){all.take(200).map{release->sourceQualityReport(release.copy(cached=release.infoHash in cached))}};MediaQualityDialog(it,{qualityReport=null},comparisons)}
    confirmUncached?.let{source->GlassAlertDialog(
        onDismissRequest={confirmUncached=null},
        title={Text("Download this release?")},
        text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("This release is not confirmed in the TorBox cache.",fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=17.sp)
            Text("TorBox will download it from peers: it can take hours, may stall at 0%, and a download with no progress is removed after two days. Files are kept for 30 days after the last download.",fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=17.sp,color=StakTextMuted)
            Text(source.name,fontFamily=SpaceMonoFont,fontSize=10.5.sp,lineHeight=15.sp,color=StakTextMuted,maxLines=3)
        }},
        confirmButton={StakButton("Add uncached",{val target=source;confirmUncached=null;viewModel.addSource(target,allowUncached=true)})},
        dismissButton={StakButton("Cancel",{confirmUncached=null})}
    )}
    if(advanced)GlassAlertDialog(onDismissRequest={advanced=false},title={Text("Source filters")},text={Column{
        StakChip("Dolby Vision",filters.dv,{filters=filters.copy(dv=!filters.dv)})
        StakChip("HUN first",filters.preferHun,{filters=filters.copy(preferHun=!filters.preferHun)})
        StakChip("Show uncached",!filters.cachedOnly,{filters=filters.copy(cachedOnly=!filters.cachedOnly)})
        Spacer(Modifier.height(8.dp));DiscoverySelect("Maximum source size",filters.maxGb?.toString().orEmpty(),listOf("" to "Any size")+listOf(5,10,20,50).map{it.toString() to "≤ $it GB"},{filters=filters.copy(maxGb=it.toIntOrNull())})
        Text(if(filters.cachedOnly)"TorBox cached only" else "All releases, cached or not",fontFamily=SpaceMonoFont,fontSize=11.sp,color=StakText)
        Text(if(filters.cachedOnly)"Unconfirmed releases stay hidden. The RELEASES line shows how many releases the sources returned. Quality badges are inferred from release names; cache badges require a successful TorBox check." else "An uncached release starts a TorBox download from peers when you add it, and asks for confirmation first. TorBox removes a download with no progress after two days.",fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=17.sp)
    }},confirmButton={StakButton("Done",{advanced=false})},dismissButton={StakButton("Reset",{filters=SourceFilters()})})
    fileId?.let{id->GlassAlertDialog(onDismissRequest={if(!fileBusy)fileId=null},title={Text("Choose a file")},text={Column{
        if(fileBusy)Text("Preparing files…")
        fileError?.let{Text(it)}
        if(!fileBusy&&files.isEmpty())Text("TorBox is preparing this release. Check the library again shortly.")
        files.forEach{file->Text(file.name,fontFamily=SpaceMonoFont,fontSize=11.sp,color=StakText,modifier=Modifier.fillMaxWidth().padding(vertical=12.dp))}
    }},confirmButton={StakButton("Open TorBox library",{fileId=null;onDismiss();onOpenLibrary()})},dismissButton={StakButton("Close",{fileId=null},enabled=!fileBusy)})}
    }
}

/** Poster-tinted sheet header, so the sheet has the same identity as the title page. */
@Composable private fun SourceSheetHeader(media:MediaItem,loading:Boolean,checking:Boolean,onDismiss:()->Unit,onRefresh:()->Unit){
    Row(Modifier.fillMaxWidth().nothingReveal("find-header:${media.mediaKey}",1),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) {
        AsyncImage(media.poster,null,contentScale=ContentScale.Crop,modifier=Modifier.width(46.dp).height(62.dp).clip(RoundedCornerShape(9.dp)).background(StakSurface))
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)) {
            Text(media.name,fontFamily=DotoFont,fontWeight=FontWeight.Black,fontSize=20.sp,color=StakText,maxLines=2,overflow=TextOverflow.Ellipsis)
            Text(listOfNotNull(media.year,if(media.isSeries)"Series" else "Movie",media.runtime).joinToString(" · "),fontFamily=SpaceMonoFont,fontSize=10.sp,lineHeight=14.sp,color=StakTextMuted)
        }
        Row {
            SourceCircle(Lucide.X,"Close",onDismiss)
            SourceCircle(Lucide.Refresh,"Refresh torrent sources",onRefresh,!loading&&!checking)
        }
    }
}

private enum class MarkKind { Quality, Dolby, Trait, Source }

/**
 * The filter marks are the same visual language as the badges on a release card:
 * quality filled, Dolby/HDR outlined, the source quiet.
 */
@Composable private fun SourceFilterMarks(
    all:List<SourceRelease>,cached:Set<String>,filters:SourceFilters,
    onChange:(SourceFilters)->Unit,onManage:()->Unit,onAdvanced:()->Unit
){
    fun count(value:String)=sourcesFilterCount(all,cached,filters.cachedOnly,value)
    Column(Modifier.fillMaxWidth().nothingReveal("find-filters",2),verticalArrangement=Arrangement.spacedBy(8.dp)){
        // One glass surface per row, like the Details action and season bars.
        GlassBarSurface(Modifier.fillMaxWidth()){
            FilterCell("4K",count("2160p"),filters.resolution=="2160p",Modifier.weight(1f)){onChange(filters.copy(resolution=if(filters.resolution=="2160p")"All" else "2160p"))}
            GlassBarDivider()
            FilterCell("1080P",count("1080p"),filters.resolution=="1080p",Modifier.weight(1f)){onChange(filters.copy(resolution=if(filters.resolution=="1080p")"All" else "1080p"))}
            GlassBarDivider()
            Box(Modifier.width(40.dp).heightIn(min=38.dp).clickable(role=Role.Button,onClick=onManage).semantics{contentDescription="Source providers"},contentAlignment=Alignment.Center){Icon(Lucide.Radio,null,tint=StakTextMuted,modifier=Modifier.size(16.dp))}
            GlassBarDivider()
            Box(Modifier.width(40.dp).heightIn(min=38.dp).clickable(role=Role.Button,onClick=onAdvanced).semantics{contentDescription="Filters and sorting"},contentAlignment=Alignment.Center){Icon(Lucide.Sliders,null,tint=StakTextMuted,modifier=Modifier.size(16.dp))}
        }
        GlassBarSurface(Modifier.fillMaxWidth()){
            FilterCell("HDR",null,filters.hdr,Modifier.weight(1f)){onChange(filters.copy(hdr=!filters.hdr))}
            GlassBarDivider()
            FilterCell("DV",null,filters.dv,Modifier.weight(1f),true){onChange(filters.copy(dv=!filters.dv))}
            GlassBarDivider()
            FilterCell("ATMOS",null,filters.atmos,Modifier.weight(1.2f),true){onChange(filters.copy(atmos=!filters.atmos))}
            GlassBarDivider()
            FilterCell("WEB-DL",null,filters.webdl,Modifier.weight(1.3f)){onChange(filters.copy(webdl=!filters.webdl))}
            GlassBarDivider()
            FilterCell("REMUX",null,filters.remux,Modifier.weight(1.2f)){onChange(filters.copy(remux=!filters.remux))}
        }
    }
}

/** One cell of a filter bar: label, optional count, filled when selected. */
@Composable private fun FilterCell(label:String,count:Int?,selected:Boolean,modifier:Modifier=Modifier,dolby:Boolean=false,onClick:()->Unit){
    val reduced=LocalReducedMotion.current
    val bg by androidx.compose.animation.animateColorAsState(if(selected)StakText else Color.Transparent,if(reduced)snap() else tween(150),label="filter-cell")
    val ink by androidx.compose.animation.animateColorAsState(if(selected)Color(0xFF0A0B0C) else StakTextSoft,if(reduced)snap() else tween(150),label="filter-ink")
    Box(
        modifier.heightIn(min=38.dp).clip(RoundedCornerShape(8.dp)).background(bg)
            .clickable(role=Role.Button,onClick=onClick)
            .semantics{this.selected=selected;contentDescription=label},
        contentAlignment=Alignment.Center
    ){
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
            if(dolby)DolbyArcs(ink)
            Text(label,fontFamily=SpaceMonoFont,fontWeight=FontWeight.Bold,fontSize=9.5.sp,letterSpacing=.5.sp,color=ink,maxLines=1)
            count?.let{Text("$it",fontFamily=SpaceMonoFont,fontSize=8.5.sp,color=ink.copy(alpha=.62f))}
        }
    }
}


@Composable private fun MarkBadge(label:String,kind:MarkKind,selected:Boolean,onClick:()->Unit,count:Int?=null){
    val reduced=LocalReducedMotion.current
    val filled=selected
    val fill by androidx.compose.animation.animateColorAsState(
        when{
            filled->StakText
            kind==MarkKind.Dolby||kind==MarkKind.Trait->Color(0xFF161616)
            kind==MarkKind.Quality->Color(0xFF141414)
            else->Color.Transparent
        },
        if(reduced)snap() else tween(150),label="mark-fill"
    )
    val edge by androidx.compose.animation.animateColorAsState(
        when{
            filled->Color.Transparent
            kind==MarkKind.Quality->Color.White.copy(alpha=.34f)
            kind==MarkKind.Dolby->Color.White.copy(alpha=.30f)
            kind==MarkKind.Trait->Color.White.copy(alpha=.22f)
            else->Color.White.copy(alpha=.12f)
        },
        if(reduced)snap() else tween(150),label="mark-edge"
    )
    val ink by androidx.compose.animation.animateColorAsState(
        when{
            filled->Color(0xFF0A0B0C)
            kind==MarkKind.Source->StakTextSoft
            else->StakText
        },
        if(reduced)snap() else tween(150),label="mark-ink"
    )
    val shape=RoundedCornerShape(6.dp)
    Row(
        Modifier.heightIn(min=32.dp).clip(shape).background(fill).border(1.dp,edge,shape)
            .clickable(role=androidx.compose.ui.semantics.Role.Checkbox,onClick=onClick)
            .semantics{this.selected=filled}
            .padding(horizontal=9.dp,vertical=6.dp),
        verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(5.dp)
    ){
        if(kind==MarkKind.Dolby)DolbyArcs(ink)
        Text(label,fontFamily=SpaceMonoFont,fontWeight=FontWeight.Bold,fontSize=9.sp,lineHeight=12.sp,letterSpacing=.4.sp,color=ink,maxLines=1)
        count?.let{Text(it.toString(),fontFamily=SpaceMonoFont,fontSize=9.sp,color=if(filled)Color(0xFF0A0B0C).copy(alpha=.55f) else StakTextMuted)}
    }
}

@Composable private fun DolbyArcs(tint:Color){
    androidx.compose.foundation.Canvas(Modifier.width(10.dp).height(7.dp)){
        drawArc(tint,-90f,180f,true,androidx.compose.ui.geometry.Offset.Zero,androidx.compose.ui.geometry.Size(size.width*.46f,size.height))
        drawArc(tint,90f,180f,true,androidx.compose.ui.geometry.Offset(size.width*.54f,0f),androidx.compose.ui.geometry.Size(size.width*.46f,size.height))
    }
}

@Composable internal fun SourceFormatFilters(filters:SourceFilters,onChange:(SourceFilters)->Unit){
    FlowRow(Modifier.testTag("source-format-filters"),horizontalArrangement=Arrangement.spacedBy(7.dp),verticalArrangement=Arrangement.spacedBy(2.dp)){
        SourceChip("HDR",filters.hdr,{onChange(filters.copy(hdr=!filters.hdr))})
        SourceChip("ATMOS",filters.atmos,{onChange(filters.copy(atmos=!filters.atmos))})
        SourceChip("WEB-DL",filters.webdl,{onChange(filters.copy(webdl=!filters.webdl))})
        SourceChip("REMUX",filters.remux,{onChange(filters.copy(remux=!filters.remux))})
    }
}

@Composable private fun SourceCircle(icon:ImageVector,label:String,onClick:()->Unit,enabled:Boolean=true) {
    IconButton(onClick=onClick,enabled=enabled,modifier=Modifier.size(44.dp)) { Icon(icon,label,tint=if(enabled)StakText else StakTextMuted,modifier=Modifier.size(18.dp)) }
}

@Composable internal fun SourceChip(label:String,selected:Boolean,onClick:()->Unit,icon:ImageVector?=null,modifier:Modifier=Modifier,count:Int?=null) {
    val reduced=LocalReducedMotion.current
    val ink by androidx.compose.animation.animateColorAsState(if(selected)StakText else StakTextSoft,if(reduced)snap()else tween(160),label="source-filter-ink")
    val stroke by androidx.compose.animation.animateColorAsState(Color.White.copy(alpha=if(selected).75f else .23f),if(reduced)snap()else tween(160),label="source-filter-edge")
    Row(modifier.heightIn(min=44.dp).clip(RoundedCornerShape(9.dp))
        .background(Color.White.copy(alpha=if(selected).09f else .025f)).border(1.dp,stroke,RoundedCornerShape(9.dp))
        .semantics{this.selected=selected}.clickable(role=androidx.compose.ui.semantics.Role.Checkbox,onClick=onClick)
        .padding(horizontal=11.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
        Text(label,fontFamily=SpaceMonoFont,fontWeight=FontWeight.Bold,fontSize=11.sp,lineHeight=16.sp,color=ink)
        count?.let{Text(it.toString(),fontFamily=SpaceMonoFont,fontSize=10.sp,color=StakTextMuted)}
    }
}

/**
 * Release row in the spec-sheet language: the resolution stamp in the left rail,
 * then the name, a three-row spec grid and the cache state with the source and
 * the size. The Dolby marks sit inside the grid, so nothing is said twice.
 * Tapping the row opens the full name and the release details.
 */
@Composable internal fun SourceReleaseCard(source:SourceRelease,cached:Boolean,added:Boolean,adding:Boolean,onAdd:()->Unit,onFiles:()->Unit,canAdd:Boolean,suggested:Boolean,season:Int?,episodeCount:Int,onInspect:()->Unit) {
    var expanded by remember(source.sourceIdentity){mutableStateOf(false)}
    val pack=season!=null&&seasonPackMatches(source.name,season)
    val bytes=if(pack)source.torrentSizeBytes else source.sizeBytes
    val size=bytes?.let{"%.1f GB".format(java.util.Locale.US,it/1073741824.0)}
    val specs=remember(source.name,source.resolution,source.hdr,source.dolbyVision,source.atmos,source.remux,source.webdl){sourceSpecs(source)}
    val shape=RoundedCornerShape(15.dp)
    Column(
        Modifier.fillMaxWidth()
            .semantics{if(suggested)stateDescription="Recommended release"}
            .testTag("source-card")
    ){
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha=.10f)))
        Row(
            Modifier.fillMaxWidth().clickable{expanded=!expanded}.padding(11.dp),
            verticalAlignment=Alignment.Top,
            horizontalArrangement=Arrangement.spacedBy(10.dp)
        ){
            Box(Modifier.padding(top=1.dp)){ResolutionStamp(specs.resolutionLabel)}
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment=Alignment.Top){
                    Text(
                        source.name.replace('_',' '),
                        Modifier.weight(1f),
                        fontFamily=SpaceMonoFont,fontWeight=FontWeight.Medium,fontSize=11.sp,lineHeight=16.sp,
                        color=StakText,maxLines=if(expanded)8 else 3,overflow=TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(10.dp))
                    SourceAcquireButton(added,adding,canAdd,onAdd,onFiles)
                }
                SourceSpecGrid(specs)
                if(source.providers.size>=2)Row(Modifier.padding(top=6.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    Text("SOURCES",fontFamily=SpaceMonoFont,fontSize=9.sp,lineHeight=12.sp,color=StakTextFaint)
                    Text(
                        source.providers.filter{it.isNotBlank()}.sorted().joinToString(" · "){it.uppercase()},
                        fontFamily=SpaceMonoFont,fontSize=9.sp,lineHeight=12.sp,color=StakTextMuted,maxLines=1,overflow=TextOverflow.Ellipsis
                    )
                }
                Row(Modifier.padding(top=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    Box(Modifier.size(4.dp).clip(CircleShape).background(if(cached)Color(0xFF2ECC71) else StakTextFaint))
                    Text(
                        listOfNotNull(if(cached)"cached" else "unconfirmed",size,specs.source,if(pack)"S$season pack" else null,if(source.variants>1)"${source.variants} torrents" else null).joinToString(" · "),
                        fontFamily=SpaceMonoFont,fontSize=9.sp,lineHeight=12.sp,color=if(cached)StakTextMuted else StakTextFaint,maxLines=1,overflow=TextOverflow.Ellipsis
                    )
                }
            }
        }
        NothingExpand(expanded){Column(Modifier.padding(start=12.dp,end=12.dp,bottom=12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            listOfNotNull(source.indexer,if(pack)"Season $season pack" else null,episodeCount.takeIf{it>0}?.let{"$it episodes in season"}).takeIf{it.isNotEmpty()}?.let{Text(it.joinToString(" · "),fontFamily=SpaceMonoFont,fontSize=9.sp,lineHeight=13.sp,color=StakTextMuted)}
            StakButton("Release details",onInspect,compact=true)
        }}
    }
}

/** The resolution stamp in the left rail: filled, compact, nothing under it. */
@Composable private fun ResolutionStamp(label:String){
    Box(
        Modifier.width(44.dp).height(30.dp).clip(RoundedCornerShape(6.dp)).background(StakText),
        contentAlignment=Alignment.Center
    ){
        Text(label,fontFamily=SpaceMonoFont,fontWeight=FontWeight.Bold,fontSize=10.sp,letterSpacing=.2.sp,color=Color(0xFF0A0B0C),maxLines=1)
    }
}

/** Three fixed rows so every row in the list keeps the same height. */
@Composable private fun SourceSpecGrid(specs:SourceSpecs){
    Column(Modifier.padding(top=9.dp),verticalArrangement=Arrangement.spacedBy(2.dp)) {
        SourceSpecLine("RESOLUTION",listOfNotNull(specs.resolution,specs.codec).joinToString(" · "),false)
        SourceSpecLine("AUDIO",when{
            specs.atmos&&specs.audio!=null->"Atmos · ${specs.audio}"
            specs.atmos->"Atmos"
            else->specs.audio
        }?:"—",specs.atmos)
        SourceSpecLine("HDR",specs.hdr?:"—",specs.dolbyVision)
    }
}

@Composable private fun SourceSpecLine(label:String,value:String,dolby:Boolean){
    Row(verticalAlignment=Alignment.CenterVertically){
        Text(label,fontFamily=SpaceMonoFont,fontSize=8.5.sp,lineHeight=12.sp,letterSpacing=.6.sp,color=StakTextFaint,modifier=Modifier.width(66.dp),maxLines=1)
        if(dolby){DolbyArcs(StakTextSoft);Spacer(Modifier.width(4.dp))}
        Text(value,fontFamily=SpaceMonoFont,fontSize=10.sp,lineHeight=13.sp,color=StakTextSoft,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1f))
    }
}
