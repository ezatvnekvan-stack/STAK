package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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

/** Chrome occupies layout space, so no content or season control can sit underneath. */
@Composable internal fun DetailHeader(title:String,haze:HazeState,onBack:()->Unit){
    Column(Modifier.fillMaxWidth().hazeChild(haze,stakHazeStyle()).background(Color.Black.copy(alpha=.22f)).testTag("detail-header")){
        Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal=12.dp),verticalAlignment=Alignment.CenterVertically){
            StakIconButton(onBack){Icon(Icons.AutoMirrored.Filled.ArrowBack,"Back to browsing",tint=StakText,modifier=Modifier.size(20.dp))}
            Text(title,Modifier.weight(1f).padding(start=4.dp,end=16.dp),fontFamily=TextFont,fontWeight=FontWeight.SemiBold,fontSize=12.5.sp,color=StakText,maxLines=1,overflow=TextOverflow.Ellipsis)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha=.07f)))
    }
}
