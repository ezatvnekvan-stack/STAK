@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import app.stak.nativeapp.data.*
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlin.math.roundToInt
import app.stak.nativeapp.data.catalog.CinematicArtwork
import app.stak.nativeapp.data.catalog.ContinueArtwork
import app.stak.nativeapp.data.Episode
import app.stak.nativeapp.data.library.jellyfinMediaItem
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.net.DirectCatalog
import app.stak.nativeapp.data.net.DirectJellyfin
import app.stak.nativeapp.data.net.text
import app.stak.nativeapp.data.tracking.credentialScope
import app.stak.nativeapp.data.tracking.jellyfinScope
import app.stak.nativeapp.data.catalog.continueBackground
import app.stak.nativeapp.data.catalog.continueImageFallback

@Composable internal fun ContinueRail(items:List<MediaItem>,
    artworkLoader:suspend(MediaItem)->ContinueArtwork={DirectCatalog().continueArtwork(it,::continueSeriesMetadata)},onOpenTitle:(MediaItem)->Unit){
    val scope=credentialScope(NativeRuntime.settings.tmdbKey.orEmpty())+jellyfinScope()
    val permits=remember{Semaphore(3)}
    BoxWithConstraints(Modifier.fillMaxWidth().testTag("continue-rail")){
        val width=(maxWidth*.74f).coerceIn(minOf(220.dp,maxWidth*.84f),276.dp)
        val height=(148f+(androidx.compose.ui.platform.LocalDensity.current.fontScale-1f).coerceIn(0f,1f)*36f).dp
        LazyRow(horizontalArrangement=Arrangement.spacedBy(12.dp)){
            items(items,key={it.jellyfinId?:it.mediaKey}){item->
                val fallback=ContinueArtwork(item.continueBackground,item.logo)
                val art by produceState(fallback,item.type,item.mediaKey,scope,item.background,item.logo,item.imdbId,item.jellyfinSeriesId,item.jellyfinProviderKeys){
                    value=try{permits.withPermit{artworkLoader(item)}}catch(c:CancellationException){throw c}catch(_:Exception){fallback}
                }
                ContinueCard(item,art,width,height){onOpenTitle(item)}
            }
        }
    }
}

/** Resolve only the explicit parent, using the same credential scope as the episode. */
private suspend fun continueSeriesMetadata(id:String):MediaItem? {
    val settings=NativeRuntime.settings
    if(!settings.jellyfinConnected)return null
    val scope=jellyfinScope(settings)
    val user=settings.jellyfinUserId.orEmpty()
    val server=DirectJellyfin.normalizeServer(settings.jellyfinUrl.orEmpty())
    val data=DirectJellyfin.sessionRequest("/Users/$user/Items/$id",expectedScope=scope)
    if(data.text("Id")!=id||data.text("Type")!="Series")return null
    return jellyfinMediaItem(data,server)
}

@Composable private fun ContinueCard(item:MediaItem,art:ContinueArtwork,width:androidx.compose.ui.unit.Dp,height:androidx.compose.ui.unit.Dp,onOpen:()->Unit){
    var menu by remember(item.mediaKey){mutableStateOf(false)}
    var logoFailed by remember(art.logo){mutableStateOf(false)}
    val press=rememberPressMotion()
    val status=continueStatus(item)
    val percent=(item.progress.coerceIn(0f,1f)*100).roundToInt()
    Box(Modifier.width(width).height(height).testTag("continue-card")
        .semantics{contentDescription="${item.name}, $status, ${continueInformation(item)}"}
        .pressMotion(press).clip(RoundedCornerShape(12.dp)).background(StakSurface)
        .border(1.dp,Color.White.copy(alpha=.10f),RoundedCornerShape(12.dp))
        .combinedClickable(interactionSource=press.source,indication=LocalIndication.current,onClick=onOpen,onLongClick={menu=true})){
        StakArtwork(art.image,null,Modifier.fillMaxSize().testTag("continue-image"),fallbackModel=item.continueImageFallback)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Transparent,.34f to Color.Black.copy(alpha=.04f),.66f to Color.Black.copy(alpha=.46f),1f to Color.Black.copy(alpha=.92f))))
        Box(Modifier.align(Alignment.TopStart).padding(10.dp).clip(RoundedCornerShape(2.dp))
            .background(Color.Black.copy(alpha=.55f)).border(1.dp,Color.White.copy(alpha=.16f),RoundedCornerShape(2.dp))
            .padding(horizontal=6.dp,vertical=3.dp)){
            Text(status,fontFamily=SpaceMonoFont,fontSize=7.5.sp,letterSpacing=.9.sp,color=StakText,maxLines=1)
        }
        Row(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.Bottom,horizontalArrangement=Arrangement.spacedBy(10.dp)){
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                if(!art.logo.isNullOrBlank()&&!logoFailed)AsyncImage(CinematicArtwork.original(art.logo),null,
                    Modifier.width((width*.58f).coerceAtMost(150.dp)).height(22.dp).testTag("continue-logo"),
                    contentScale=ContentScale.Fit,alignment=Alignment.CenterStart,onError={logoFailed=true})
                else Text(item.name.uppercase(),Modifier.fillMaxWidth(.9f).testTag("continue-wordmark"),
                    fontFamily=DotoFont,fontWeight=FontWeight.ExtraBold,fontSize=14.sp,lineHeight=18.sp,
                    letterSpacing=.4.sp,color=StakText,maxLines=2,overflow=TextOverflow.Ellipsis)
                Text(continueInformation(item),Modifier.testTag("continue-info"),fontFamily=SpaceMonoFont,fontSize=9.5.sp,lineHeight=13.sp,color=StakTextSoft,maxLines=2,overflow=TextOverflow.Ellipsis)
            }
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                StakRing(
                    fraction=if(item.nextUp)0f else item.progress,
                    size=if(item.nextUp)24.dp else 30.dp,
                    modifier=Modifier.testTag("continue-ring")
                )
                if(!item.nextUp&&item.progress>0f)Text("$percent%",fontFamily=SpaceMonoFont,fontSize=9.sp,letterSpacing=.4.sp,color=StakText,maxLines=1)
            }
        }
        PosterContextMenu(item,menu,{menu=false},onOpen)
    }
}

internal fun continueStatus(item:MediaItem):String = if(item.nextUp)"NEXT UP" else "IN PROGRESS"

internal fun continueInformation(item:MediaItem):String {
    val episode=if(item.isSeries)listOfNotNull(item.season?.let{"S${it.toString().padStart(2,'0')}"},item.episode?.let{"E${it.toString().padStart(2,'0')}"}).joinToString(" ")else ""
    val left=if(!item.nextUp&&item.durationMs>0)"${((item.durationMs-item.positionMs).coerceAtLeast(0)+59999)/60000} min left"else ""
    return listOf(episode,left).filter{it.isNotBlank()}.joinToString(" · ")
}
