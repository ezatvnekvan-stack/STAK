package app.stak.nativeapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.ui.theme.*
import app.stak.nativeapp.data.net.text

/**
 * One shared hierarchy for setup, connections and settings. Details language:
 * no filled card, just a hairline row with a small icon, a 12.5 sp title and a
 * 10.5 sp meta line.
 */
@Composable fun ServiceRow(title:String,detail:String,icon:ImageVector,status:String?=null,onClick:()->Unit){
    val press=rememberPressMotion()
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth()
                .pressMotion(press)
                .clickable(interactionSource=press.source,indication=androidx.compose.foundation.LocalIndication.current,role=Role.Button,onClick=onClick)
                .padding(horizontal=2.dp,vertical=14.dp),
            verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(12.dp)
        ){
            Icon(icon,null,tint=StakTextMuted,modifier=Modifier.size(18.dp))
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
                Text(title,fontFamily=SpaceMonoFont,fontWeight=FontWeight.SemiBold,fontSize=12.5.sp,lineHeight=18.sp,color=StakText,maxLines=1)
                Text(detail,fontFamily=SpaceMonoFont,fontSize=10.5.sp,lineHeight=15.sp,color=StakTextMuted,maxLines=2)
            }
            status?.let{
                val attention=Regex("(?i)no key|not configured|no indexers|missing|error").containsMatchIn(it)
                Text(it,fontFamily=SpaceMonoFont,fontSize=9.5.sp,letterSpacing=.4.sp,color=if(attention)StakAccentInk else if(it=="Ready"||it=="Saved")StakTextSoft else StakTextMuted,maxLines=1)
            }
            Icon(Lucide.ChevronRight,null,tint=StakTextFaint,modifier=Modifier.size(14.dp))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha=.08f)))
    }
}
