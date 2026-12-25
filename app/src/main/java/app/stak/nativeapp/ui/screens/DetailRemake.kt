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
import androidx.compose.ui.unit.*
import app.stak.nativeapp.data.*
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import app.stak.nativeapp.data.net.text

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
        Text(label,fontFamily=TextFont,fontSize=8.5.sp,letterSpacing=.8.sp,color=if(enabled)StakText else StakTextFaint)
    }
}

/** Library and Auto-add as one compact content-width bar, left aligned on the page. */
@Composable internal fun DetailStatusChips(
    libraryAvailable:Boolean,
    libraryConnected:Boolean,
    autoLabel:String?,
    onAuto:()->Unit,
    onLibrary:(()->Unit)?=null,
    modifier:Modifier=Modifier
){
    val libraryState=jellyfinLibraryState(libraryAvailable,libraryConnected)
    Row(modifier.height(40.dp).glassSurface(GlassBarShape),verticalAlignment=Alignment.CenterVertically){
        LibraryStatusCell(libraryState,onLibrary)
        GlassBarDivider()
        AutoAddCell(autoLabel,onAuto)
    }
}

/**
 * Icon-only library state: the Jellyfin mark plus one restrained indicator -
 * a small solid green dot when present, a hollow ring when absent, and a faded
 * ring (with the settings chevron) when Jellyfin is not connected.
 */
@Composable private fun LibraryStatusCell(state:JellyfinLibraryState,onClick:(()->Unit)?){
    val ink=when(state){
        JellyfinLibraryState.InLibrary->StakTextSoft
        JellyfinLibraryState.NotInLibrary->StakTextMuted
        JellyfinLibraryState.Disconnected->StakTextFaint
    }
    val ring=androidx.compose.foundation.shape.CircleShape
    Row(
        Modifier.height(40.dp)
            .then(if(onClick!=null)Modifier.clickable(role=Role.Button,onClick=onClick)else Modifier)
            .semantics(mergeDescendants=true){contentDescription=jellyfinLibraryDescription(state)}
            .testTag("detail-library-status")
            .padding(horizontal=11.dp),
        verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(6.dp)
    ){
        JellyfinLogo(Modifier.size(15.dp),ink,description=null)
        Box(
            Modifier.size(5.dp).clip(ring).then(
                when(state){
                    JellyfinLibraryState.InLibrary->Modifier.background(StakSuccess)
                    JellyfinLibraryState.NotInLibrary->Modifier.border(1.dp,StakTextMuted.copy(alpha=.7f),ring)
                    JellyfinLibraryState.Disconnected->Modifier.border(1.dp,StakTextFaint.copy(alpha=.75f),ring)
                }
            )
        )
        if(onClick!=null)Icon(Lucide.ChevronRight,null,tint=StakTextMuted,modifier=Modifier.size(12.dp))
    }
}

@Composable private fun AutoAddCell(label:String?,onClick:()->Unit){
    val text="AUTO-ADD · ${(label ?: "Set up").uppercase()}"
    val dot=when{
        label==null->StakTextFaint
        label=="Active"->StakText
        else->StakTextSoft
    }
    val dotColor by androidx.compose.animation.animateColorAsState(dot,androidx.compose.animation.core.tween(StakMotion.Standard),label="chip-dot")
    Row(
        Modifier.height(40.dp)
            .clickable(role=Role.Button,onClick=onClick)
            .semantics{contentDescription=text.lowercase()}
            .padding(horizontal=11.dp),
        verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(6.dp)
    ){
        Box(Modifier.size(5.dp).clip(androidx.compose.foundation.shape.CircleShape).background(dotColor))
        androidx.compose.animation.AnimatedContent(
            targetState=text,
            transitionSpec={
                androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(StakMotion.Standard)) togetherWith
                    androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(StakMotion.Quick))
            },
            label="chip-text"
        ){value->
            Text(value,fontFamily=TextFont,fontSize=8.5.sp,letterSpacing=.6.sp,color=StakText.copy(alpha=.9f),maxLines=1)
        }
        Icon(Lucide.ChevronRight,null,tint=StakTextMuted,modifier=Modifier.size(12.dp))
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
        Text("$watched / $total",fontFamily=TextFont,fontWeight=FontWeight.Bold,fontSize=13.sp,color=if(watched>0)StakAccentInk else StakText)
        Text("watched",fontFamily=TextFont,fontSize=10.sp,color=StakTextMuted)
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
            Text("Watched",fontFamily=TextFont,fontWeight=FontWeight.Bold,fontSize=13.sp,color=StakText)
        }else{
            Text(if(minutesLeft!=null)"$minutesLeft min left" else "In progress",fontFamily=TextFont,fontWeight=FontWeight.Bold,fontSize=13.sp,color=StakText)
            Text("· ${(progress*100).toInt()}%",fontFamily=TextFont,fontSize=10.sp,color=StakTextMuted)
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
