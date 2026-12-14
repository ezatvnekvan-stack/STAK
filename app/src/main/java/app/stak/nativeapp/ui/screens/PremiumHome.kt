@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class,androidx.compose.animation.ExperimentalSharedTransitionApi::class,androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package app.stak.nativeapp.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.*
import app.stak.nativeapp.data.*
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import app.stak.nativeapp.data.catalog.HomeSection
import app.stak.nativeapp.data.MediaItem

@Composable internal fun HomeSpotlight(item:MediaItem,onOpen:()->Unit,sharedScope:SharedTransitionScope?,animatedScope:AnimatedVisibilityScope?,elementKey:String){
    val press=rememberPressMotion()
    var menu by remember(item.mediaKey){mutableStateOf(false)}
    Box(Modifier.fillMaxWidth().height(206.dp).pressMotion(press).clip(RoundedCornerShape(20.dp))
        .border(1.dp,Color.White.copy(alpha=.12f),RoundedCornerShape(20.dp))
        .combinedClickable(interactionSource=press.source,indication=androidx.compose.foundation.LocalIndication.current,onClick=onOpen,onLongClick={menu=true}).testTag("home-spotlight")){
        StakArtwork(item.background?:item.poster,null,Modifier.fillMaxSize().stakSharedElement(sharedScope,animatedScope,elementKey))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent,Color(0xF008090A)))))
        Row(Modifier.align(Alignment.BottomStart).padding(18.dp),verticalAlignment=Alignment.Bottom){
            Column(Modifier.weight(1f)){
                TitleBrand(item,Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp));Text((listOfNotNull(item.year)+item.genres.take(2)).joinToString(" · "),fontFamily=TextFont,fontSize=10.sp,color=StakTextMuted,maxLines=1)
            }
            PosterRank(1)
        }
    }
    PosterContextMenu(item,menu,{menu=false},onOpen)
}

/** Only adjacent enabled sections are paired; custom order/visibility survives. */
internal fun anticipatedPairStart(sections:List<HomeSection>):String? = sections.filter{it.enabled}.zipWithNext().firstOrNull{(a,b)->
    setOf(a.id,b.id)==setOf("anticipated_movie","anticipated_series")
}?.first?.id
