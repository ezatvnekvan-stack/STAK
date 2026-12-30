package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.testTag
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import dev.chrisbanes.haze.*

/** Compact scrolling header: back, a small poster thumbnail and the title/year keep context. */
@Composable internal fun DetailHeader(title:String,haze:HazeState,onBack:()->Unit,poster:String?=null,year:String?=null){
    Column(Modifier.fillMaxWidth().hazeChild(haze,stakHazeStyle()).background(Color.Black.copy(alpha=.22f)).testTag("detail-header")){
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal=12.dp),verticalAlignment=Alignment.CenterVertically){
            StakIconButton(onBack){Icon(Icons.AutoMirrored.Filled.ArrowBack,"Back to browsing",tint=StakText,modifier=Modifier.size(20.dp))}
            if(!poster.isNullOrBlank()){
                Box(Modifier.padding(start=4.dp).size(width=26.dp,height=38.dp).clip(RoundedCornerShape(2.dp)).background(StakSurface)){
                    TintedStakArtwork(poster,title,Modifier.fillMaxSize())
                }
            }
            Column(Modifier.weight(1f).padding(start=if(poster.isNullOrBlank())4.dp else 10.dp,end=16.dp)) {
                Text(title,fontFamily=TextFont,fontWeight=FontWeight.SemiBold,fontSize=12.5.sp,color=StakText,maxLines=1,overflow=TextOverflow.Ellipsis)
                if(!year.isNullOrBlank()) Text(year,fontFamily=TextFont,fontSize=9.sp,letterSpacing=.6.sp,color=StakTextMuted,maxLines=1)
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha=.07f)))
    }
}
