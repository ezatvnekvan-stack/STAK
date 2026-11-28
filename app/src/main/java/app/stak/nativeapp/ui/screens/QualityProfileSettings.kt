package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.*
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import app.stak.nativeapp.data.net.text
import app.stak.nativeapp.data.settings.QualityChoice
import app.stak.nativeapp.data.settings.QualityProfileDocument
import app.stak.nativeapp.data.settings.QualityProfiles
import app.stak.nativeapp.data.settings.summary

/**
 * Settings → Quality profiles. The profiles own the Auto-add quality contract;
 * a follow copies the chosen profile into its rule, so editing or deleting a
 * profile here never changes a title that already follows it.
 */
@Composable fun QualityProfileSettings(onBack:()->Unit) {
    var document by remember{mutableStateOf(QualityProfiles.document())}
    var editing by remember{mutableStateOf<ProfileEdit?>(null)}
    var deleting by remember{mutableStateOf<String?>(null)}
    var message by remember{mutableStateOf<String?>(null)}

    fun persist(next:QualityProfileDocument){
        document=next
        QualityProfiles.saveDocument(next)
    }

    fun duplicate(name:String){
        val choice=document.resolve(name) ?: return
        val copy=document.copyNameOf(name)
        val next=document.withSaved(copy,choice)
        if(next==document)return
        persist(next)
        editing=ProfileEdit(copy,copy,choice)
        message="\"$copy\" created. Rename it or save it as is."
    }

    editing?.let{target->
        ProfileEditorScreen(
            target=target,document=document,
            onBack={editing=null},
            onSave={name,choice->
                var next=document
                if(target.original!=null&&target.original!=name)next=next.renamed(target.original,name)
                next=next.withSaved(name,choice)
                persist(next)
                editing=null
                message="Profile \"$name\" saved. Titles that already follow keep their own settings."
            }
        )
        return
    }

    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp,12.dp,16.dp,120.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                IconButton(onClick=onBack){Icon(Lucide.ChevronRight,"Back",tint=StakText,modifier=Modifier.size(20.dp).graphicsLayer{rotationZ=180f})}
                StakPageHeader("Quality profiles",modifier=Modifier.weight(1f))
            }
            Text("Auto-add starts from one of these profiles. A follow copies the profile into its own rule, so editing or deleting a profile never changes a title that already follows it.",
                fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=18.sp,color=StakTextMuted)
            Text("New movies start from: ${document.defaultMovie} · New series start from: ${document.defaultSeries}",
                fontFamily=SpaceMonoFont,fontSize=10.sp,lineHeight=15.sp,color=StakTextSoft,modifier=Modifier.padding(top=6.dp))
        }

        item {
            ProfileSectionLabel("Your profiles")
            val saved=document.saved()
            if(saved.isEmpty()){
                Text("No saved profiles yet. Create one below — it starts from the current defaults.",
                    fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=18.sp,color=StakTextMuted)
            }
            saved.forEach { profile ->
                ProfileCard(
                    name=profile.name,
                    subtitle="",
                    choice=profile.choice,
                    preset=false,
                    movieDefault=document.isDefault(profile.name,"movie"),
                    seriesDefault=document.isDefault(profile.name,"series"),
                    onMovieDefault={persist(document.withDefault(profile.name,"movie"));message="New movies start from ${profile.name}."},
                    onSeriesDefault={persist(document.withDefault(profile.name,"series"));message="New series start from ${profile.name}."},
                    onEdit={editing=ProfileEdit(profile.name,profile.name,profile.choice)},
                    onDuplicate={duplicate(profile.name)},
                    onDelete={deleting=profile.name}
                )
            }
            StakButton("New profile",{editing=ProfileEdit(null,"",document.choiceFor("movie"))},compact=true,icon=Lucide.Sparkles)
        }

        item {
            message?.let{Text(it,fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=17.sp,color=StakTextMuted)}
            Text("Profiles are stored on this device only; they are included in the encrypted local backup.",
                fontFamily=SpaceMonoFont,fontSize=9.sp,lineHeight=14.sp,color=StakTextMuted)
        }
    }

    deleting?.let{name->
        GlassAlertDialog(
            onDismissRequest={deleting=null},
            title={Text("Delete profile?")},
            text={Text("\"$name\" is removed from this list. Titles that already follow it keep their settings, because each follow stores its own copy.",
                fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=18.sp,color=StakTextMuted)},
            confirmButton={StakButton("Delete",{
                persist(document.deleted(name));deleting=null;message="\"$name\" deleted."
            },variant=StakButtonVariant.Destructive)},
            dismissButton={StakButton("Keep",{deleting=null},variant=StakButtonVariant.Ghost)}
        )
    }
}

private data class ProfileEdit(val original:String?,val name:String,val choice:QualityChoice)

@Composable private fun ProfileEditorScreen(
    target:ProfileEdit,
    document:QualityProfileDocument,
    onBack:()->Unit,
    onSave:(String,QualityChoice)->Unit
){
    var name by remember(target){mutableStateOf(target.name)}
    var choice by remember(target){mutableStateOf(target.choice)}
    val problem=remember(name,document){document.checkName(name,target.original)}
    androidx.activity.compose.BackHandler{onBack()}
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp,12.dp,16.dp,120.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
        item {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                IconButton(onClick=onBack){Icon(Lucide.ChevronRight,"Back",tint=StakText,modifier=Modifier.size(20.dp).graphicsLayer{rotationZ=180f})}
                StakPageHeader(if(target.original==null)"New profile" else "Edit profile",modifier=Modifier.weight(1f))
            }
            Text("A profile is the quality contract for Auto-add: resolution, HDR/DV, release types, size, audio and how often the server checks. Seasons and specials stay with the title, not the profile.",
                fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=17.sp,color=StakTextMuted)
        }
        item {
            QLabel("Profile name")
            StakTextField(name,{name=it},"Profile name",height=44)
            problem?.takeIf{name.isNotBlank()}?.let{
                Text(it,fontFamily=SpaceMonoFont,fontSize=10.5.sp,lineHeight=16.sp,color=StakAccent,modifier=Modifier.padding(top=4.dp))
            }
        }
        item {
            QualitySettingsUi(choice,{choice=it},"profile",showPresets=false,showScope=false)
        }
        item {
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                StakButton("Save profile",{if(problem==null)onSave(name.trim(),choice)},compact=true,enabled=problem==null)
                StakButton("Cancel",onBack,compact=true,variant=StakButtonVariant.Ghost)
            }
        }
    }
}

@Composable private fun ProfileCard(
    name:String,
    subtitle:String,
    choice:QualityChoice,
    preset:Boolean,
    movieDefault:Boolean,
    seriesDefault:Boolean,
    onMovieDefault:()->Unit,
    onSeriesDefault:()->Unit,
    onEdit:(()->Unit)?,
    onDuplicate:()->Unit,
    onDelete:(()->Unit)?
){
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).border(1.dp,Color.White.copy(alpha=.08f),RoundedCornerShape(12.dp))
        .background(Color.White.copy(alpha=.025f)).padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Text(name,fontFamily=SpaceMonoFont,fontWeight=FontWeight.SemiBold,fontSize=12.5.sp,color=StakText,modifier=Modifier.weight(1f))
            Text(
                when{
                    movieDefault&&seriesDefault->"DEFAULT"
                    movieDefault->"MOVIE DEFAULT"
                    seriesDefault->"SERIES DEFAULT"
                    preset->"BUILT-IN"
                    else->""
                },
                fontFamily=SpaceMonoFont,fontSize=9.sp,lineHeight=13.sp,color=StakTextMuted
            )
        }
        if(subtitle.isNotBlank())Text(subtitle,fontFamily=SpaceMonoFont,fontSize=10.5.sp,lineHeight=16.sp,color=StakTextMuted)
        Text(choice.summary("profile"),fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=18.sp,color=StakText)
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
            Text("Use for new:",fontFamily=SpaceMonoFont,fontSize=10.5.sp,color=StakTextMuted)
            StakChip("Movies",movieDefault,onMovieDefault)
            StakChip("Series",seriesDefault,onSeriesDefault)
        }
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            if(onEdit!=null)StakButton("Edit",onEdit,compact=true)
            StakButton("Duplicate",onDuplicate,compact=true,variant=StakButtonVariant.Ghost)
            if(onDelete!=null)StakButton("Delete",onDelete,compact=true,variant=StakButtonVariant.Destructive)
        }
    }
}

@Composable private fun ProfileSectionLabel(text:String)=Text(
    text.uppercase(),fontFamily=SpaceMonoFont,fontSize=10.sp,letterSpacing=1.2.sp,color=StakTextMuted,
    modifier=Modifier.padding(top=6.dp,bottom=6.dp)
)
