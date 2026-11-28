package app.stak.nativeapp.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.*
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import kotlinx.coroutines.*

@Composable fun SourcesSettings(onBack:()->Unit,sources:SourceSettings=StoredSourceSettings()){
    var torrentio by remember(sources){mutableStateOf(runCatching{sources.torrentio()}.getOrNull())}
    var saving by remember{mutableStateOf(false)}
    var saveFailed by remember{mutableStateOf(false)}
    val scope=rememberCoroutineScope()
    fun setTorrentioEnabled(enabled:Boolean){
        if(saving)return
        saving=true
        scope.launch{
            try{
                withContext(Dispatchers.IO){sources.setTorrentioEnabled(enabled)}
                torrentio=runCatching{sources.torrentio()}.getOrNull();saveFailed=false
            }catch(cancelled:CancellationException){throw cancelled}catch(_:Exception){
                saveFailed=true
            }finally{saving=false}
        }
    }
    BackHandler(onBack=onBack)
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(start=16.dp,end=16.dp,top=18.dp,bottom=120.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){
            StakIconButton(onBack){Icon(Icons.AutoMirrored.Filled.ArrowBack,"Back",tint=StakText,modifier=Modifier.size(20.dp))}
            StakPageHeader("Search sources")
        }
        Text("Torrentio is built in and can be switched off. Add Torznab indexers to search private trackers or extra sources.",fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=18.sp,color=StakTextMuted)
        Row(Modifier.fillMaxWidth().background(Color(0x600A0C10),RoundedCornerShape(16.dp)).border(1.dp,Color(0x24FFFFFF),RoundedCornerShape(16.dp)).padding(16.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                Text("Torrentio",fontFamily=SpaceMonoFont,fontWeight=FontWeight.Bold,fontSize=15.sp,color=StakText)
                Text(if(torrentio?.enabled==false)"Built-in public source · off" else "Built-in public source · on",fontFamily=SpaceMonoFont,fontSize=11.sp,color=StakTextMuted)
                Text(torrentio?.manifestUrl ?: DEFAULT_TORRENTIO_MANIFEST,fontFamily=SpaceMonoFont,fontSize=9.5.sp,lineHeight=14.sp,color=StakTextMuted,maxLines=2)
            }
            Switch(torrentio?.enabled!=false,{setTorrentioEnabled(it)},enabled=!saving&&torrentio!=null)
        }
        if(saveFailed)Text("Could not save the source state. Please try again.",fontFamily=SpaceMonoFont,fontSize=10.5.sp,lineHeight=17.sp,color=StakTextMuted)
        if(torrentio?.enabled==false)Text("Only the enabled Torznab indexers are searched. Turn Torrentio back on at any time.",fontFamily=SpaceMonoFont,fontSize=10.5.sp,lineHeight=17.sp,color=StakTextMuted)
        Text("Other Stremio addons and the legacy native tracker connections were removed. Only Torrentio and the Torznab indexers below are searched.",fontFamily=SpaceMonoFont,fontSize=10.5.sp,lineHeight=17.sp,color=StakTextMuted)
        TorznabSourcesSettings(sources)
    }
}
