package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.*
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.net.text
import app.stak.nativeapp.data.rules.WatcherFailure
import app.stak.nativeapp.data.rules.watchRuleError
import app.stak.nativeapp.data.rules.WatchRules
import app.stak.nativeapp.data.settings.QualityChoice
import app.stak.nativeapp.data.settings.QualityPresets
import app.stak.nativeapp.data.settings.QualityProfiles
import app.stak.nativeapp.data.settings.summary
import app.stak.nativeapp.data.settings.toRule
import app.stak.nativeapp.data.settings.warnings

/** Movie Auto-add, same shape as the series sheet: one status, one profile, one action. */
@Composable fun AutoAddMovieSheet(media:MediaItem,onDismiss:()->Unit,onOpenSettings:()->Unit={}){
    val imdb=media.imdbId?.takeIf{it.matches(Regex("tt\\d{3,12}"))}
    val key=imdb?.let{"imdb:$it"}
    val revision by WatchRules.revision.collectAsState()
    val issue by WatchRules.issue.collectAsState()
    val scope=rememberCoroutineScope()
    val existing=remember(revision,key){key?.let{WatchRules.ruleFor(it)}}
    val status=remember(revision,key){key?.let{WatchRules.statusFor(it)}}
    val connection=remember(revision,key){WatchRules.store.read().connection}
    val paired=remember(revision,key){connection.enabled&&connection.url.isNotBlank()&&connection.token.isNotBlank()}
    var choice by remember(key){mutableStateOf(existing?.let{QualityChoice.fromRule(it)}?:QualityProfiles.choiceFor("movie"))}
    var busy by remember{mutableStateOf(false)}
    var notice by remember{mutableStateOf<String?>(null)}
    var choosing by remember{mutableStateOf(false)}
    var profileRevision by remember{mutableStateOf(0)}
    var confirmStop by remember{mutableStateOf(false)}

    fun saveRule(paused:Boolean){
        if(key==null)return
        scope.launch{
            busy=true;notice=null
            try{
                val rule=choice.toRule(media,"movie",existing)?:throw WatcherFailure("This movie cannot be followed automatically.")
                val saved=WatchRules.saveRule(rule.copy(paused=paused),consent=true)
                notice=if(saved.confirmed)"Saved. The server is watching this movie." else WatchRules.issue.value?:"Saved locally; the server has not confirmed it yet."
            }catch(c:kotlinx.coroutines.CancellationException){throw c}
            catch(error:Exception){notice=watchRuleError(error)}
            finally{busy=false}
        }
    }

    PopupCard(onDismiss=onDismiss){
        Column(
            Modifier.fillMaxWidth().heightIn(max=androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp*.9f)
                .verticalScroll(rememberScrollState()).padding(start=16.dp,end=16.dp,top=10.dp,bottom=16.dp),
            verticalArrangement=Arrangement.spacedBy(12.dp)
        ){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Text("AUTO-ADD",fontFamily=SpaceMonoFont,fontSize=9.sp,letterSpacing=1.2.sp,color=StakTextMuted)
                Spacer(Modifier.weight(1f))
                StakIconButton(onDismiss){Icon(Lucide.X,"Close auto-add",tint=Color.White,modifier=Modifier.size(18.dp))}
            }
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(11.dp)){
                AsyncImage(media.poster,null,contentScale=ContentScale.Crop,modifier=Modifier.width(42.dp).height(56.dp).clip(RoundedCornerShape(7.dp)).background(StakSurface))
                Column(verticalArrangement=Arrangement.spacedBy(3.dp)){
                    Text(media.name,fontFamily=DotoFont,fontWeight=FontWeight.Black,fontSize=19.sp,lineHeight=24.sp,color=StakText,maxLines=2,overflow=TextOverflow.Ellipsis)
                    Text("Movie · cached releases only",fontFamily=SpaceMonoFont,fontSize=10.5.sp,color=StakTextMuted)
                }
            }
            if(!paired){
                Text("Connect STAK Server in Settings to enable Auto-add.",fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=17.sp,color=Color(0xFFFFB86B))
                StakButton("Open settings",onOpenSettings,compact=true)
            }
            issue?.let{Text(it,fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=17.sp,color=Color(0xFFFFB86B))}

            if(key==null){
                Text("This movie has no IMDb id, so it cannot be followed automatically.",fontFamily=SpaceMonoFont,fontSize=11.sp,color=StakTextMuted)
                return@Column
            }

            val paused=existing?.paused==true
            val stateLabel=when{
                existing==null->"NOT FOLLOWING"
                paused->"PAUSED"
                else->"ACTIVE"
            }
            val stateDetail=when{
                existing==null->"cached releases only"
                paused->"automatic additions paused"
                else->"waiting for the next check"
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(11.dp)).border(1.dp,Color.White.copy(alpha=.13f),RoundedCornerShape(11.dp)).padding(horizontal=13.dp,vertical=12.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)
            ){
                Box(Modifier.size(6.dp).clip(RoundedCornerShape(3.dp)).background(if(existing!=null)Color(0xFF2ECC71) else StakTextFaint))
                Text(stateLabel,fontFamily=SpaceMonoFont,fontWeight=FontWeight.Bold,fontSize=9.5.sp,letterSpacing=.9.sp,color=StakText)
                Text("· $stateDetail",fontFamily=SpaceMonoFont,fontSize=10.sp,color=StakTextMuted,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1f))
                if(existing!=null){
                    Text(
                        if(paused)"RESUME" else "PAUSE",
                        fontFamily=SpaceMonoFont,fontSize=9.5.sp,letterSpacing=.9.sp,color=StakTextSoft,
                        modifier=Modifier.clickable(enabled=!busy){saveRule(!paused)}
                    )
                }
            }

            Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("QUALITY PROFILE",fontFamily=SpaceMonoFont,fontSize=9.5.sp,letterSpacing=1.sp,color=StakTextMuted)
                val currentRaw=QualityProfiles.nameFor(choice)
                val current=if(QualityPresets.all.any{it.name==currentRaw})"Default" else currentRaw
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(11.dp)).border(1.dp,Color.White.copy(alpha=.13f),RoundedCornerShape(11.dp))
                        .clickable{choosing=true}.padding(horizontal=13.dp,vertical=13.dp),
                    verticalAlignment=Alignment.CenterVertically
                ){
                    Text(current,fontFamily=SpaceMonoFont,fontWeight=FontWeight.Bold,fontSize=12.sp,color=StakText,modifier=Modifier.weight(1f))
                    Icon(Lucide.ChevronRight,null,tint=StakTextMuted,modifier=Modifier.size(15.dp))
                }
                Text(choice.summary("movie"),fontFamily=SpaceMonoFont,fontSize=10.sp,lineHeight=16.sp,color=StakTextMuted)
                choice.warnings().forEach{warning->Text("· $warning",fontFamily=SpaceMonoFont,fontSize=10.sp,lineHeight=15.sp,color=StakAccent)}
            }

            notice?.let{Text(it,fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=17.sp,color=StakTextMuted)}

            StakButton(
                if(busy)"Saving…" else if(existing==null)"Follow movie" else "Save changes",
                { saveRule(existing?.paused==true) },
                modifier=Modifier.fillMaxWidth(),enabled=!busy
            )
            if(existing!=null){
                Text("Stop following",fontFamily=SpaceMonoFont,fontSize=10.sp,letterSpacing=.6.sp,color=StakTextMuted,
                    modifier=Modifier.fillMaxWidth().clickable(enabled=!busy){confirmStop=true}.padding(vertical=6.dp))
            }
            Text("Manage profiles ›",fontFamily=SpaceMonoFont,fontSize=10.sp,letterSpacing=.6.sp,color=StakTextMuted,
                modifier=Modifier.fillMaxWidth().clickable{onOpenSettings()}.padding(bottom=2.dp))
        }
    }

    if(choosing){
        ProfileChooserPopup(
            selected=QualityProfiles.nameFor(choice),
            onDismiss={choosing=false},
            onPick={name->choice=QualityProfiles.applyProfile(name,choice);choosing=false},
            onManage={choosing=false;onOpenSettings()}
        )
    }
    if(confirmStop&&existing!=null)GlassAlertDialog(
        onDismissRequest={confirmStop=false},
        title={Text("Stop following?")},
        text={Text("${media.name} will no longer be added automatically. Releases already in TorBox and their library entries are kept.",fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=18.sp,color=StakTextMuted)},
        confirmButton={StakButton("Stop following",{
            scope.launch{
                busy=true
                try{WatchRules.turnOff(existing.ruleId);notice=WatchRules.issue.value?:"Auto-add stopped for this movie.";confirmStop=false}
                catch(c:kotlinx.coroutines.CancellationException){throw c}
                catch(error:Exception){notice=watchRuleError(error)}
                finally{busy=false}
            }
        },variant=StakButtonVariant.Destructive,enabled=!busy)},
        dismissButton={StakButton("Keep following",{confirmStop=false},variant=StakButtonVariant.Ghost,enabled=!busy)}
    )
}
