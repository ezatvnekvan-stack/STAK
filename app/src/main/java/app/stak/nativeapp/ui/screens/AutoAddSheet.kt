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

/**
 * Auto-add as a decision, not a form: a status row (state + the next action),
 * one quality-profile row and one primary button. The poster ties it to the
 * Find sources sheet; the server warning only appears when it is missing.
 */
@Composable fun AutoAddSheet(media:MediaItem,seasons:List<Int>,onDismiss:()->Unit,onOpenSettings:()->Unit={}) {
    val key=WatchRules.seriesKeyOf(media)
    val revision by WatchRules.revision.collectAsState()
    val issue by WatchRules.issue.collectAsState()
    val scope=rememberCoroutineScope()
    val existing=remember(revision,key){key?.let{WatchRules.ruleFor(it)}}
    val status=remember(revision,key){key?.let{WatchRules.statusFor(it)}}
    val connection=remember(revision,key){WatchRules.store.read().connection}
    val paired=remember(revision,key){connection.enabled&&connection.url.isNotBlank()&&connection.token.isNotBlank()}

    var choice by remember(key){mutableStateOf(existing?.let{QualityChoice.fromRule(it)}?:QualityProfiles.choiceFor("series"))}
    var startSeason by remember(key,existing){mutableStateOf(autoAddStartSeason(existing?.watchedSeasons))}
    var busy by remember{mutableStateOf(false)}
    var notice by remember{mutableStateOf<String?>(null)}
    var choosing by remember{mutableStateOf(false)}
    var choosingSeason by remember{mutableStateOf(false)}
    var profileRevision by remember{mutableStateOf(0)}

    LaunchedEffect(media.mediaKey,paired){if(paired)WatchRules.refresh()}

    fun saveRule(paused:Boolean){
        if(key==null)return
        scope.launch{
            busy=true;notice=null
            try{
                val rule=choice.toRule(media,"series",existing)?:throw WatcherFailure("This series cannot be followed automatically.")
                val skipped=autoAddSkippedSeasons(startSeason)
                val saved=WatchRules.saveRule(rule.copy(paused=paused,watchedSeasons=skipped),consent=true)
                notice=if(saved.confirmed)"Saved. The server is watching this series." else WatchRules.issue.value?:"Saved locally; the server has not confirmed it yet."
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
                    Text("Series · cached releases only",fontFamily=SpaceMonoFont,fontSize=10.5.sp,color=StakTextMuted)
                }
            }
            if(!paired){
                Text("Connect STAK Server in Settings to enable Auto-add.",fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=17.sp,color=Color(0xFFFFB86B))
                StakButton("Open settings",onOpenSettings,compact=true)
            }
            issue?.let{Text(it,fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=17.sp,color=Color(0xFFFFB86B))}

            if(key==null){
                Text("This series has no provider identity yet, so it cannot be followed automatically.",fontFamily=SpaceMonoFont,fontSize=11.sp,color=StakTextMuted)
                return@Column
            }

            // State + the next action, instead of three chips to read.
            val paused=existing?.paused==true
            val decision=autoAddStatus(existing!=null,paused,status?.episodes)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(11.dp)).border(1.dp,Color.White.copy(alpha=.13f),RoundedCornerShape(11.dp)).padding(horizontal=13.dp,vertical=12.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)
            ){
                Box(Modifier.size(6.dp).clip(RoundedCornerShape(3.dp)).background(if(autoAddIndicatorLit(decision))Color(0xFF2ECC71) else StakTextFaint))
                Text(decision.label,fontFamily=SpaceMonoFont,fontWeight=FontWeight.Bold,fontSize=9.5.sp,letterSpacing=.9.sp,color=StakText)
                Text("· ${decision.detail}",fontFamily=SpaceMonoFont,fontSize=10.sp,color=StakTextMuted,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1f))
                if(existing!=null){
                    Text(
                        if(paused)"RESUME" else "PAUSE",
                        fontFamily=SpaceMonoFont,fontSize=9.5.sp,letterSpacing=.9.sp,color=StakTextSoft,
                        modifier=Modifier.clickable(enabled=!busy){saveRule(!paused)}
                    )
                }
            }

            Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("START FROM",fontFamily=SpaceMonoFont,fontSize=9.5.sp,letterSpacing=1.sp,color=StakTextMuted)
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(11.dp)).border(1.dp,Color.White.copy(alpha=.13f),RoundedCornerShape(11.dp))
                        .clickable{choosingSeason=true}.padding(horizontal=13.dp,vertical=13.dp),
                    verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)
                ){
                    Text("S$startSeason",fontFamily=SpaceMonoFont,fontWeight=FontWeight.Bold,fontSize=12.sp,color=StakText)
                    Text(autoAddStartSeasonNote(startSeason),fontFamily=SpaceMonoFont,fontSize=9.5.sp,color=StakTextMuted,modifier=Modifier.weight(1f))
                    Icon(Lucide.ChevronRight,null,tint=StakTextMuted,modifier=Modifier.size(15.dp))
                }
            }

            Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("QUALITY PROFILE",fontFamily=SpaceMonoFont,fontSize=9.5.sp,letterSpacing=1.sp,color=StakTextMuted)
                val currentRaw=QualityProfiles.nameFor(choice)
                val current=autoAddProfileLabel(currentRaw,QualityPresets.all.map{it.name}.toSet())
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(11.dp)).border(1.dp,Color.White.copy(alpha=.13f),RoundedCornerShape(11.dp))
                        .clickable{choosing=true}.padding(horizontal=13.dp,vertical=13.dp),
                    verticalAlignment=Alignment.CenterVertically
                ){
                    Text(current,fontFamily=SpaceMonoFont,fontWeight=FontWeight.Bold,fontSize=12.sp,color=StakText,modifier=Modifier.weight(1f))
                    Icon(Lucide.ChevronRight,null,tint=StakTextMuted,modifier=Modifier.size(15.dp))
                }
                Text(choice.summary("series"),fontFamily=SpaceMonoFont,fontSize=10.sp,lineHeight=16.sp,color=StakTextMuted)
                choice.warnings().forEach{warning->Text("· $warning",fontFamily=SpaceMonoFont,fontSize=10.sp,lineHeight=15.sp,color=StakAccent)}
            }

            notice?.let{Text(it,fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=17.sp,color=StakTextMuted)}

            StakButton(
                if(busy)"Saving…" else autoAddActionLabel(existing!=null),
                { saveRule(existing?.paused==true) },
                modifier=Modifier.fillMaxWidth(),enabled=!busy
            )
            if(existing!=null){
                Text("Turn off Auto-add",fontFamily=SpaceMonoFont,fontSize=10.sp,letterSpacing=.6.sp,color=StakTextMuted,
                    modifier=Modifier.fillMaxWidth().clickable(enabled=!busy){
                        scope.launch{
                            busy=true;notice=null
                            try{WatchRules.turnOff(existing.ruleId);notice=WatchRules.issue.value?:"Auto-add stopped."}
                            catch(c:kotlinx.coroutines.CancellationException){throw c}
                            catch(error:Exception){notice=watchRuleError(error)}
                            finally{busy=false}
                        }
                    }.padding(vertical=6.dp))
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
    if(choosingSeason){
        PopupCard(onDismiss={choosingSeason=false}){
            Column(Modifier.fillMaxWidth().padding(start=16.dp,end=16.dp,top=10.dp,bottom=12.dp),verticalArrangement=Arrangement.spacedBy(2.dp)){
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Text("START FROM",fontFamily=SpaceMonoFont,fontSize=9.sp,letterSpacing=1.2.sp,color=StakTextMuted)
                    Spacer(Modifier.weight(1f))
                    StakIconButton({choosingSeason=false}){Icon(Lucide.X,"Close season chooser",tint=Color.White,modifier=Modifier.size(17.dp))}
                }
                Text("Earlier seasons are skipped, so an existing season is never searched again.",fontFamily=SpaceMonoFont,fontSize=10.5.sp,lineHeight=16.sp,color=StakTextMuted,modifier=Modifier.padding(vertical=8.dp))
                seasons.filter{it>0}.forEach{season->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).clickable{startSeason=season;choosingSeason=false}
                            .padding(horizontal=8.dp,vertical=12.dp),
                        verticalAlignment=Alignment.CenterVertically
                    ){
                        Text("S$season",fontFamily=SpaceMonoFont,fontSize=12.sp,color=if(season==startSeason)StakText else StakTextSoft,modifier=Modifier.weight(1f))
                        if(season==startSeason)Text("SELECTED",fontFamily=SpaceMonoFont,fontSize=8.5.sp,letterSpacing=.9.sp,color=StakAccent)
                    }
                }
            }
        }
    }
}

/** A short popup with the user's profiles only. */
@Composable internal fun ProfileChooserPopup(selected:String,onDismiss:()->Unit,onPick:(String)->Unit,onManage:()->Unit){
    val names=remember{QualityProfiles.saved().map{it.name}}
    PopupCard(onDismiss=onDismiss){
        Column(Modifier.fillMaxWidth().padding(start=16.dp,end=16.dp,top=10.dp,bottom=12.dp),verticalArrangement=Arrangement.spacedBy(2.dp)){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Text("QUALITY PROFILE",fontFamily=SpaceMonoFont,fontSize=9.sp,letterSpacing=1.2.sp,color=StakTextMuted)
                Spacer(Modifier.weight(1f))
                StakIconButton(onDismiss){Icon(Lucide.X,"Close profile chooser",tint=Color.White,modifier=Modifier.size(17.dp))}
            }
            if(names.isEmpty()){
                Text("No saved profiles yet. Create one in Settings → Quality profiles.",fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=17.sp,color=StakTextMuted,modifier=Modifier.padding(vertical=12.dp))
            }else{
                names.forEach{name->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).clickable{onPick(name)}
                            .padding(horizontal=8.dp,vertical=12.dp),
                        verticalAlignment=Alignment.CenterVertically
                    ){
                        Text(name,fontFamily=SpaceMonoFont,fontSize=12.sp,color=if(name==selected)StakText else StakTextSoft,modifier=Modifier.weight(1f))
                        if(name==selected)Text("SELECTED",fontFamily=SpaceMonoFont,fontSize=8.5.sp,letterSpacing=.9.sp,color=StakAccent)
                    }
                }
            }
            Text("Manage profiles ›",fontFamily=SpaceMonoFont,fontSize=10.sp,letterSpacing=.6.sp,color=StakTextMuted,
                modifier=Modifier.fillMaxWidth().clickable{onManage()}.padding(vertical=10.dp))
        }
    }
}

@Composable internal fun ProfileNameDialog(onDismiss:()->Unit,onSave:(String)->Unit){
    var name by remember{mutableStateOf("")}
    val profiles=remember{QualityProfiles.document()}
    val problem=remember(name,profiles){profiles.checkName(name)}
    GlassAlertDialog(
        onDismissRequest=onDismiss,
        title={Text("Save quality profile")},
        text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("The current quality settings become a named profile you can reuse on any series or movie. Manage profiles in Settings → Quality profiles.",
                fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=17.sp,color=StakTextMuted)
            StakTextField(name,{name=it},"Profile name",height=44)
            problem?.takeIf{name.isNotBlank()}?.let{
                Text(it,fontFamily=SpaceMonoFont,fontSize=10.5.sp,lineHeight=16.sp,color=StakAccent)
            }
        }},
        confirmButton={StakButton("Save",{if(problem==null)onSave(name)},enabled=problem==null)},
        dismissButton={StakButton("Cancel",onDismiss,variant=StakButtonVariant.Ghost)}
    )
}
