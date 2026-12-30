package app.stak.nativeapp.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import app.stak.nativeapp.ui.theme.*
import app.stak.nativeapp.data.net.text
@Composable fun StakButton(label:String,onClick:()->Unit,modifier:Modifier=Modifier,variant:StakButtonVariant=StakButtonVariant.Outlined,icon:androidx.compose.ui.graphics.vector.ImageVector?=null,enabled:Boolean=true,compact:Boolean=false,iconTint:Color?=null){
    val press=rememberPressMotion(enabled)
    val view=LocalView.current
    val bg=if(variant==StakButtonVariant.Primary)Color(0xF0101114) else Color.Transparent
    val pressed by press.source.collectIsPressedAsState()
    val strokeTarget=when(variant){StakButtonVariant.Primary->StakAccent.copy(alpha=.85f);StakButtonVariant.Ghost->Color.Transparent;StakButtonVariant.Destructive->StakAccent.copy(alpha=.85f);else->Color.White.copy(alpha=.40f)}
    val stroke by animateColorAsState(if(pressed&&enabled&&variant!=StakButtonVariant.Ghost) Color.White.copy(alpha=.9f) else strokeTarget,if(LocalReducedMotion.current)snap() else tween(StakMotion.Quick),label="button-edge")
    val fg=when(variant){StakButtonVariant.Primary->Color.White;StakButtonVariant.Destructive->StakAccentInk;else->StakText}
    val glyphInk by animateColorAsState(iconTint?:fg,if(LocalReducedMotion.current)snap()else tween(StakMotion.Quick),label="button-glyph")
    Row(modifier.pressMotion(press).alpha(if(enabled)1f else .4f).heightIn(min=44.dp).clip(RoundedCornerShape(12.dp)).background(bg).border(1.dp,stroke.copy(alpha=if(variant==StakButtonVariant.Ghost)0f else stroke.alpha),RoundedCornerShape(12.dp)).clickable(interactionSource=press.source,indication=LocalIndication.current,enabled=enabled,onClick={view.stakHaptic(if(variant==StakButtonVariant.Primary||variant==StakButtonVariant.Destructive)Haptic.Confirm else Haptic.Tap);onClick()}).padding(horizontal=if(compact)14.dp else 18.dp,vertical=8.dp),horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically){
        icon?.let{Icon(it,null,tint=glyphInk,modifier=Modifier.size(16.dp));Spacer(Modifier.width(7.dp))}
        Text(label.uppercase(),fontFamily=TextFont,fontWeight=FontWeight.SemiBold,fontSize=10.5.sp,letterSpacing=.3.sp,lineHeight=16.sp,color=fg,maxLines=1)
    }
}
@Composable fun StakIconButton(onClick:()->Unit,modifier:Modifier=Modifier,content:@Composable BoxScope.()->Unit){
    val press=rememberPressMotion()
    val view=LocalView.current
    Box(modifier.pressMotion(press).size(44.dp).clip(RoundedCornerShape(9.dp)).clickable(interactionSource=press.source,indication=LocalIndication.current,onClick={view.stakHaptic(Haptic.Tap);onClick()}),contentAlignment=Alignment.Center,content=content)
}
@Composable fun StakChip(label:String,selected:Boolean,onClick:()->Unit,modifier:Modifier=Modifier,leading:(@Composable ()->Unit)?=null){
    val press=rememberPressMotion()
    val view=LocalView.current
    val stroke by animateColorAsState(if(selected)StakAccent.copy(alpha=.75f) else Color.White.copy(alpha=.18f),if(LocalReducedMotion.current)snap() else tween(StakMotion.Quick),label="chip")
    Box(modifier.heightIn(min=44.dp).pressMotion(press).clip(RoundedCornerShape(10.dp)).selectable(selected=selected,role=Role.RadioButton,interactionSource=press.source,indication=LocalIndication.current,onClick={view.stakHaptic(Haptic.Toggle);onClick()}),contentAlignment=Alignment.Center){
        Row(Modifier.clip(RoundedCornerShape(7.dp)).border(1.dp,stroke,RoundedCornerShape(7.dp)).padding(horizontal=10.dp,vertical=5.dp),verticalAlignment=Alignment.CenterVertically){leading?.let{it();Spacer(Modifier.width(6.dp))};Text(label.uppercase(),fontFamily=TextFont,fontWeight=FontWeight.Normal,fontSize=9.5.sp,letterSpacing=.6.sp,color=if(selected)StakAccentInk else StakTextMuted,maxLines=1)}
    }
}
@Composable fun StakPageHeader(title:String,subtitle:String?=null,modifier:Modifier=Modifier,trailing:(@Composable ()->Unit)?=null,subtitleMono:Boolean=false,drawDivider:Boolean=true){
    Row(modifier.fillMaxWidth().heightIn(min=44.dp),verticalAlignment=Alignment.CenterVertically){Text(title,Modifier.weight(1f),fontFamily=DisplayFont,fontWeight=FontWeight.Black,fontSize=24.sp,lineHeight=29.sp,letterSpacing=0.sp,color=StakText);trailing?.invoke()}
}
/** Outline filters: 32dp visual selection with at least 44dp touch targets. */
@Composable fun StakSegmented(options:List<Pair<String,String>>,selected:String,onSelect:(String)->Unit,modifier:Modifier=Modifier,fillWidth:Boolean=false,fontSize:Int=12,innerHeight:Int=48,chipRadius:Int=12,gap:Int=4,pad:Int=4,chipPaddingHorizontal:Int=16,chipPaddingVertical:Int=9){
    Row(modifier.fillMaxWidth().glassSurface(),verticalAlignment=Alignment.CenterVertically){
        options.forEachIndexed{index,pair->
            val (id,label)=pair
            if(index>0)GlassBarDivider()
            val active=selected==id
            Box(Modifier.weight(1f).height(38.dp).selectable(selected=active,role=Role.RadioButton){onSelect(id)},contentAlignment=Alignment.Center){
                Text(label.uppercase(),fontFamily=TextFont,fontWeight=FontWeight.Normal,fontSize=8.5.sp,letterSpacing=.8.sp,color=if(active)StakText else StakTextMuted,maxLines=1)
                Box(Modifier.align(Alignment.BottomCenter).width(22.dp).height(2.dp).background(if(active)StakText else Color.Transparent))
            }
        }
    }
}
/** Page navigation is text with an animated underline, not another filter tray. */
@Composable fun StakTabs(options:List<Pair<String,String>>,selected:String,onSelect:(String)->Unit,modifier:Modifier=Modifier){
    Row(modifier.fillMaxWidth().glassSurface(),verticalAlignment=Alignment.CenterVertically){
        options.forEachIndexed{index,pair->
            val (id,label)=pair
            if(index>0)GlassBarDivider()
            val active=id==selected
            Box(Modifier.weight(1f).height(40.dp).selectable(selected=active,role=Role.Tab,onClick={onSelect(id)}),contentAlignment=Alignment.Center){
                Text(label.uppercase(),fontFamily=TextFont,fontWeight=FontWeight.Normal,fontSize=8.5.sp,letterSpacing=.9.sp,color=if(active)StakText else StakTextMuted,maxLines=1)
                Box(Modifier.align(Alignment.BottomCenter).width(26.dp).height(2.dp).background(if(active)StakText else Color.Transparent))
            }
        }
    }
}
