package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.togetherWith
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import app.stak.nativeapp.data.*
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import app.stak.nativeapp.data.Episode
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.net.text
import app.stak.nativeapp.data.rules.autoAddMode
import app.stak.nativeapp.data.rules.WatchRuleModel

@Composable internal fun DetailActionRow(identity:String,saved:Boolean,busy:Boolean,trailer:Boolean,onSources:()->Unit,onTrailer:()->Unit,onWatchlist:()->Unit){
    val fontScale=androidx.compose.ui.platform.LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth().testTag("detail-actions")){
        val stacked=maxWidth<280.dp||fontScale>=1.7f
        val trailerButton:@Composable (Modifier)->Unit={m->
            StakButton("Trailer",onTrailer,m.heightIn(min=48.dp).semantics{contentDescription="Trailer"},icon=Lucide.Play,enabled=trailer,compact=true)
        }
        val watchlistButton:@Composable (Modifier)->Unit={m->
            StakButton(if(saved)"Saved"else "Watchlist",onWatchlist,
                m.heightIn(min=48.dp).nothingSignal(saved).semantics{
                    contentDescription=if(saved)"Remove from watchlist"else "Add to watchlist"
                    stateDescription=if(saved)"Saved"else "Not saved"
                },icon=if(saved)Lucide.BookmarkFilled else Lucide.Bookmark,iconTint=if(saved)StakAccent else StakText,enabled=!busy,compact=true)
        }
        Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
            DetailSourcesAction(identity,onSources,Modifier.fillMaxWidth())
            if(stacked)Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
                trailerButton(Modifier.fillMaxWidth());watchlistButton(Modifier.fillMaxWidth())
            }else Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
                trailerButton(Modifier.weight(1f));watchlistButton(Modifier.weight(1f))
            }
        }
    }
}

@Composable internal fun DetailLibraryState(media:MediaItem,available:Boolean,connected:Boolean,watched:Boolean){
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
        Row(Modifier.fillMaxWidth().heightIn(min=44.dp),verticalAlignment=Alignment.CenterVertically){
            Box(Modifier.size(5.dp).background(if(available)StakTextSoft else StakTextFaint,RoundedCornerShape(5.dp)))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
                Text(if(available)"In your library"else if(connected)"Not in library"else "Jellyfin not connected",fontFamily=SpaceMonoFont,fontSize=12.sp,color=StakTextMuted)
                val quality=if(available&&media.isSeries)listOfNotNull(media.jellyfinVideoHeight?.let{if(it>=2160)"4K"else if(it>=1080)"1080p"else "${it}p"},media.jellyfinHdr?.takeIf{it.isNotBlank()}).joinToString(" · ")else ""
                if(quality.isNotBlank())Text(quality,fontFamily=SpaceMonoFont,fontSize=11.sp,color=StakTextSoft,maxLines=1,overflow=TextOverflow.Ellipsis)
            }
            if(available)JellyfinQualityButton(media,available=true)
        }
        if(!media.isSeries&&(watched||media.progress>0)){
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                Text(if(watched)"Watched" else if(media.durationMs>media.positionMs)"${((media.durationMs-media.positionMs+59999)/60000)} min left"else "In progress",fontFamily=SpaceMonoFont,fontSize=12.sp,color=StakTextSoft)
                Text("${if(watched)100 else (media.progress*100).toInt()}%",fontFamily=SpaceMonoFont,fontSize=11.sp,color=StakTextMuted)
            }
            StakProgress(if(watched)1f else media.progress,height=3)
        }
    }
}

@Composable internal fun DetailAutoAdd(rule:WatchRuleModel?,onOpen:()->Unit){
    val label=rule?.let{autoAddMode(it)}?:"Set up"
    Row(Modifier.fillMaxWidth().heightIn(min=52.dp).clip(RoundedCornerShape(12.dp)).clickable(role=Role.Button,onClick=onOpen)
        .semantics{contentDescription="Auto-add settings";stateDescription=label}.nothingSignal(label).padding(horizontal=4.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
        Icon(Lucide.Radio,null,tint=if(rule==null)StakTextMuted else StakAccent,modifier=Modifier.size(18.dp))
        Text("Auto-add",fontFamily=SpaceMonoFont,fontSize=14.sp,color=StakText,modifier=Modifier.weight(1f))
        Text(label,fontFamily=SpaceMonoFont,fontSize=11.sp,color=StakTextSoft,maxLines=1)
        Icon(Lucide.ChevronRight,null,tint=StakTextMuted,modifier=Modifier.size(16.dp))
    }
}

/**
 * The three primary actions as one floating glass bar over the bottom of the
 * artwork: find sources, trailer and watchlist.
 */
@Composable internal fun DetailGlassBar(
    trailer:Boolean,
    saved:Boolean,
    busy:Boolean,
    onSources:()->Unit,
    onTrailer:()->Unit,
    onWatchlist:()->Unit,
    modifier:Modifier=Modifier
){
    GlassBarSurface(modifier.fillMaxWidth()){
        GlassBarItem("FIND",Lucide.Plus,true,onSources,Modifier.weight(1f),StakAccent)
        GlassBarDivider()
        GlassBarItem("TRAILER",Lucide.Play,trailer,onTrailer,Modifier.weight(1f),StakAccent)
        GlassBarDivider()
        GlassBarItem(if(saved)"SAVED" else "WATCHLIST",if(saved)Lucide.BookmarkFilled else Lucide.Bookmark,!busy,onWatchlist,Modifier.weight(1f),StakAccent)
    }
}

@Composable private fun GlassBarItem(label:String,icon:ImageVector,enabled:Boolean,onClick:()->Unit,modifier:Modifier,iconTint:Color=StakText){
    Row(
        modifier.heightIn(min=40.dp)
            .clickable(enabled=enabled,role=Role.Button,onClick=onClick)
            .semantics{contentDescription=label.lowercase().replaceFirstChar{it.uppercase()}}
            .padding(horizontal=6.dp),
        verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.Center
    ){
        Icon(icon,null,tint=if(enabled)iconTint else StakTextFaint,modifier=Modifier.size(14.dp))
        Spacer(Modifier.width(6.dp))
        Text(label,fontFamily=SpaceMonoFont,fontSize=8.5.sp,letterSpacing=.8.sp,color=if(enabled)StakText else StakTextFaint)
    }
}

/** Library and Auto-add as one glass bar with two cells instead of pills. */
@Composable internal fun DetailStatusChips(
    libraryAvailable:Boolean,
    libraryConnected:Boolean,
    autoLabel:String?,
    onAuto:()->Unit,
    onLibrary:(()->Unit)?=null,
    modifier:Modifier=Modifier
){
    GlassBarSurface(modifier.fillMaxWidth()){
        StatusCell(
            text=when{
                libraryAvailable->"IN LIBRARY"
                libraryConnected->"NOT IN LIBRARY"
                else->"JELLYFIN NOT CONNECTED"
            },
            dot=if(libraryAvailable)Color(0xFF2ECC71) else StakTextFaint,
            onClick=onLibrary,
            modifier=Modifier.weight(1f)
        )
        GlassBarDivider()
        StatusCell(
            text="AUTO-ADD · ${(autoLabel ?: "Set up").uppercase()}",
            dot=when{
                autoLabel==null->StakTextFaint
                autoLabel=="Active"->StakText
                else->StakTextSoft
            },
            onClick=onAuto,
            modifier=Modifier.weight(1f)
        )
    }
}

@Composable private fun StatusCell(
    text:String,
    dot:Color,
    onClick:(()->Unit)?,
    modifier:Modifier
){
    val dotColor by androidx.compose.animation.animateColorAsState(dot,androidx.compose.animation.core.tween(200),label="chip-dot")
    Row(
        modifier.heightIn(min=40.dp)
            .then(if(onClick!=null)Modifier.clickable(role=Role.Button,onClick=onClick)else Modifier)
            .semantics{if(onClick!=null)contentDescription=text.lowercase()}
            .padding(horizontal=10.dp),
        verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.Center
    ){
        Box(Modifier.size(6.dp).clip(androidx.compose.foundation.shape.CircleShape).background(dotColor))
        Spacer(Modifier.width(7.dp))
        androidx.compose.animation.AnimatedContent(
            targetState=text,
            transitionSpec={
                androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(160)) togetherWith
                    androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120))
            },
            label="chip-text"
        ){value->
            Text(value,fontFamily=SpaceMonoFont,fontSize=8.5.sp,letterSpacing=.6.sp,color=StakText.copy(alpha=.9f),maxLines=1)
        }
        if(onClick!=null){
            Spacer(Modifier.width(4.dp))
            Icon(Lucide.ChevronRight,null,tint=StakTextMuted,modifier=Modifier.size(12.dp))
        }
    }
}

@Composable internal fun DetailSeasonSelector(
    seasons:List<Int>,
    selected:Int,
    episodes:List<Episode>,
    loading:Boolean,
    onSelect:(Int)->Unit
){
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(10.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Text("SEASONS",fontFamily=DotoFont,fontSize=17.sp,fontWeight=FontWeight.Bold,color=StakText)
            Spacer(Modifier.weight(1f))
            if(loading)Text("Loading…",fontFamily=SpaceMonoFont,fontSize=11.sp,color=StakTextMuted)
        }
        SegmentedBar(
            items=seasons,
            selected=selected,
            label={if(it==0)"SP" else "S$it"},
            onSelect=onSelect,
            accessibilityLabel={if(it==0)"Specials" else "Season $it"},
            testTagPrefix="season-chip"
        )
    }
}

/**
 * Watched block above the synopsis: a small segmented ring (the Nothing way of
 * showing a fraction), the count inline and the rating-grid trigger on the right.
 */
@Composable internal fun DetailWatchedBlock(watched:Int,total:Int,gridOpen:Boolean,onToggleGrid:()->Unit){
    val fraction=if(total>0)(watched.toFloat()/total).coerceIn(0f,1f) else 0f
    Row(Modifier.fillMaxWidth().heightIn(min=32.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
        SegmentedRing(fraction)
        Text("$watched / $total",fontFamily=SpaceMonoFont,fontWeight=FontWeight.Bold,fontSize=13.sp,color=if(watched>0)StakAccentInk else StakText)
        Text("watched",fontFamily=SpaceMonoFont,fontSize=10.sp,color=StakTextMuted)
        Spacer(Modifier.weight(1f))
        Column(
            Modifier.clip(RoundedCornerShape(7.dp)).clickable(role=Role.Button,onClick=onToggleGrid)
                .semantics{contentDescription=if(gridOpen)"Hide episode rating grid" else "Show episode rating grid"}
                .testTag("episode-rating-grid-toggle")
                .padding(horizontal=6.dp,vertical=2.dp),
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(1.dp)
        ){
            GridMarkIcon(18.dp,StakText,StakAccent)
            Icon(Lucide.ChevronDown,null,tint=StakTextFaint,modifier=Modifier.size(8.dp).graphicsLayer{rotationZ=if(gridOpen)180f else 0f})
        }
    }
}

/** Movie version of the same row: the ring is the playback progress. */
@Composable internal fun DetailMovieProgressBlock(progress:Float,watched:Boolean,minutesLeft:Int?){
    if(!watched&&progress<=0f)return
    val fraction=if(watched)1f else progress.coerceIn(0f,1f)
    Row(Modifier.fillMaxWidth().heightIn(min=32.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
        SegmentedRing(fraction,complete=watched)
        if(watched){
            Text("Watched",fontFamily=SpaceMonoFont,fontWeight=FontWeight.Bold,fontSize=13.sp,color=StakText)
        }else{
            Text(if(minutesLeft!=null)"$minutesLeft min left" else "In progress",fontFamily=SpaceMonoFont,fontWeight=FontWeight.Bold,fontSize=13.sp,color=StakText)
            Text("· ${(progress*100).toInt()}%",fontFamily=SpaceMonoFont,fontSize=10.sp,color=StakTextMuted)
        }
    }
}

/** A 24 dp ring made of 24 dashes; the consumed part takes the accent. */
@Composable private fun SegmentedRing(fraction:Float,complete:Boolean=false,size:Dp=24.dp){
    StakRing(fraction = fraction, size = size, complete = complete)
}

/** Pure grid mark: a hairline table with one filled cell (accent by default). */
@Composable private fun GridMarkIcon(size:Dp=18.dp,tint:Color=StakText,cell:Color=StakAccent){
    androidx.compose.foundation.Canvas(Modifier.size(size)){
        val s=this.size.minDimension
        val stroke=(s*.065f).coerceAtLeast(1f)
        val inset=stroke/2f
        drawRoundRect(color=tint,topLeft=androidx.compose.ui.geometry.Offset(inset,inset),
            size=androidx.compose.ui.geometry.Size(s-stroke,s-stroke),
            cornerRadius=androidx.compose.ui.geometry.CornerRadius(s*.1f),
            style=androidx.compose.ui.graphics.drawscope.Stroke(stroke))
        val third=s/3f
        drawLine(tint,androidx.compose.ui.geometry.Offset(third,inset),androidx.compose.ui.geometry.Offset(third,s-inset),strokeWidth=stroke*.8f)
        drawLine(tint,androidx.compose.ui.geometry.Offset(third*2,inset),androidx.compose.ui.geometry.Offset(third*2,s-inset),strokeWidth=stroke*.8f)
        drawLine(tint,androidx.compose.ui.geometry.Offset(inset,third),androidx.compose.ui.geometry.Offset(s-inset,third),strokeWidth=stroke*.8f)
        drawLine(tint,androidx.compose.ui.geometry.Offset(inset,third*2),androidx.compose.ui.geometry.Offset(s-inset,third*2),strokeWidth=stroke*.8f)
        val pad=stroke*1.4f
        drawRect(cell,topLeft=androidx.compose.ui.geometry.Offset(third+pad,third+pad),size=androidx.compose.ui.geometry.Size(third-pad*2,third-pad*2))
    }
}

/**
 * A segmented, scrollable season bar with a sliding selection pill. Every
 * season is one tap away and the active one stays centred when it changes.
 */
@Composable private fun SeasonSegments(seasons:List<Int>,selected:Int,onSelect:(Int)->Unit){
    if(seasons.isEmpty())return
    val reduced=LocalReducedMotion.current
    val density=androidx.compose.ui.platform.LocalDensity.current
    val scroll=rememberScrollState()
    val cell=54.dp
    val divider=1.dp
    val pitch=cell+divider
    val height=40.dp
    val inset=3.dp
    val index=seasons.indexOf(selected).coerceAtLeast(0)
    val offset by androidx.compose.animation.core.animateDpAsState(
        targetValue=pitch*index,
        animationSpec=if(reduced)androidx.compose.animation.core.snap() else androidx.compose.animation.core.tween(220),
        label="season-pill"
    )
    BoxWithConstraints(Modifier.fillMaxWidth()){
        val viewport=maxWidth
        LaunchedEffect(index,seasons.size,viewport){
            val targetPx=with(density){((pitch)*index-(viewport-cell)/2).roundToPx()}
            runCatching{scroll.animateScrollTo(targetPx.coerceIn(0,scroll.maxValue))}
        }
        GlassBarSurface(Modifier.widthIn(max=viewport)){
            Box(Modifier.horizontalScroll(scroll)){
                Box(Modifier.width(pitch*seasons.size-divider).height(height)){
                    Box(
                        Modifier.align(Alignment.BottomStart)
                            .offset(x=offset)
                            .width(cell).height(2.dp)
                            .background(StakText)
                    )
                    Row(Modifier.height(height),verticalAlignment=Alignment.CenterVertically){
                        seasons.forEachIndexed{position,season->
                            if(position>0)GlassBarDivider()
                            val active=season==selected
                            val ink by androidx.compose.animation.animateColorAsState(
                                targetValue=if(active)StakText else StakTextMuted,
                                animationSpec=if(reduced)androidx.compose.animation.core.snap() else androidx.compose.animation.core.tween(160),
                                label="season-ink"
                            )
                            Box(
                                Modifier.width(cell).height(height)
                                    .clickable(role=Role.Button){onSelect(season)}
                                    .semantics{
                                        contentDescription=if(season==0)"Specials" else "Season $season"
                                        this.selected=active
                                    }
                                    .testTag("season-chip-$season"),
                                contentAlignment=Alignment.Center
                            ){
                                Text(
                                    if(season==0)"SP" else "S$season",
                                    fontFamily=SpaceMonoFont,
                                    fontWeight=if(active)FontWeight.Bold else FontWeight.Normal,
                                    fontSize=11.sp,
                                    color=ink
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable internal fun DetailEpisodeRow(episode:Episode,next:Boolean=false,onOpen:()->Unit){
    val resume=episode.progress>0&&!episode.watched
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if(resume||next)StakText.copy(alpha=.04f)else Color.Transparent)
        .clickable(role=Role.Button,onClick=onOpen).testTag("detail-episode-${episode.season}-${episode.episode}").padding(vertical=10.dp,horizontal=2.dp),
        horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically){
        Box(Modifier.width(104.dp).height(64.dp).clip(RoundedCornerShape(9.dp))){
            StakArtwork(episode.image,null,Modifier.fillMaxSize())
            if(resume)StakProgress(episode.progress,Modifier.align(Alignment.BottomCenter),height=3)
        }
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
            Text("E${episode.episode.toString().padStart(2,'0')}${if(resume)" · IN PROGRESS"else if(next)" · NEXT UP"else ""}",fontFamily=SpaceMonoFont,fontSize=10.sp,color=if(resume||next)StakAccentInk else StakTextMuted)
            Text(episode.name,fontFamily=SpaceMonoFont,fontWeight=FontWeight.SemiBold,fontSize=14.sp,lineHeight=19.sp,color=StakText,maxLines=2,overflow=TextOverflow.Ellipsis)
            Text(listOfNotNull(episode.runtime,episode.released?.take(10)?.let{raw->runCatching{LocalDate.parse(raw).format(DateTimeFormatter.ofPattern("MMM d, yyyy",Locale.ENGLISH))}.getOrDefault(raw)}).joinToString(" · "),fontFamily=SpaceMonoFont,fontSize=11.sp,color=StakTextMuted,maxLines=1,overflow=TextOverflow.Ellipsis)
        }
        if(episode.watched)Icon(Lucide.Check,"Watched on Jellyfin",tint=StakTextSoft,modifier=Modifier.size(17.dp))
        else Icon(Lucide.ChevronRight,"Episode details",tint=StakTextFaint,modifier=Modifier.size(16.dp))
    }
    HorizontalDivider(color=StakBorderSoft.copy(alpha=.4f))
}
