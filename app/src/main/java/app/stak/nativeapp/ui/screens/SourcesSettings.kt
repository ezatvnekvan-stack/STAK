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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.*
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import kotlinx.coroutines.*
import app.stak.nativeapp.data.acquisition.SourceSettings
import app.stak.nativeapp.data.acquisition.StoredSourceSettings
import app.stak.nativeapp.data.acquisition.ZileanSource
import app.stak.nativeapp.data.net.DEFAULT_TORRENTIO_MANIFEST
import app.stak.nativeapp.data.net.text

@Composable fun SourcesSettings(onBack:()->Unit,sources:SourceSettings=StoredSourceSettings()){
    val presenter=remember(sources){SourcesPresenter(sources)}
    var state by remember(sources){mutableStateOf(presenter.current())}
    val scope=rememberCoroutineScope()
    fun setTorrentioEnabled(enabled:Boolean){
        if(!state.switchEnabled)return
        state=state.copy(saving=true,saveFailed=false)
        scope.launch{
            state=withContext(Dispatchers.IO){presenter.applyTorrentio(enabled)}
        }
    }
    BackHandler(onBack=onBack)
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(start=16.dp,end=16.dp,top=18.dp,bottom=120.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){
            StakIconButton(onBack){Icon(Icons.AutoMirrored.Filled.ArrowBack,"Back",tint=StakText,modifier=Modifier.size(20.dp))}
            StakPageHeader("Search sources")
        }
        Text("Torrentio is built in and can be switched off. Add Torznab indexers to search private trackers or extra sources.",fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=18.sp,color=StakTextMuted)
        Row(Modifier.fillMaxWidth().background(StakCardTint,RoundedCornerShape(16.dp)).border(1.dp,StakHairline,RoundedCornerShape(16.dp)).padding(16.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                Text("Torrentio",fontFamily=SpaceMonoFont,fontWeight=FontWeight.Bold,fontSize=15.sp,color=StakText)
                Text(state.torrentioStatus,fontFamily=SpaceMonoFont,fontSize=11.sp,color=StakTextMuted)
                Text(state.manifestUrl ?: DEFAULT_TORRENTIO_MANIFEST,fontFamily=SpaceMonoFont,fontSize=9.5.sp,lineHeight=14.sp,color=StakTextMuted,maxLines=2)
            }
            Switch(state.torrentioEnabled,{setTorrentioEnabled(it)},enabled=state.switchEnabled)
        }
        ZileanSourceCard(sources)
        if(state.saveFailed)Text("Could not save the source state. Please try again.",fontFamily=SpaceMonoFont,fontSize=10.5.sp,lineHeight=17.sp,color=StakTextMuted)
        if(!state.torrentioEnabled)Text("Only the enabled Torznab indexers are searched. Turn Torrentio back on at any time.",fontFamily=SpaceMonoFont,fontSize=10.5.sp,lineHeight=17.sp,color=StakTextMuted)
        Text("Other Stremio addons and the legacy native tracker connections were removed. Only Torrentio and the Torznab indexers below are searched.",fontFamily=SpaceMonoFont,fontSize=10.5.sp,lineHeight=17.sp,color=StakTextMuted)
        TorznabSourcesSettings(sources)
    }
}

/**
 * The built-in Zilean entry: a self-hosted DMM indexer. Off by default; the address is editable so
 * the same APK works when the instance moves to another host.
 */
@Composable private fun ZileanSourceCard(sources:SourceSettings){
    val scope=rememberCoroutineScope()
    var saved by remember(sources){mutableStateOf(sources.zilean()?:ZileanSource())}
    var enabled by remember(sources){mutableStateOf(saved.enabled)}
    var url by remember(sources){mutableStateOf(saved.url)}
    var busy by remember{mutableStateOf(false)}
    var notice by remember{mutableStateOf<String?>(null)}
    fun persist(nextEnabled:Boolean,nextUrl:String){
        if(busy)return
        val value=ZileanSource(nextEnabled,nextUrl.trim())
        if(!value.url.startsWith("http://")&&!value.url.startsWith("https://")){notice="Use a full address, e.g. http://192.168.0.5:8181";return}
        busy=true;notice=null
        scope.launch{
            val result=withContext(Dispatchers.IO){runCatching{sources.saveZilean(value)}}
            busy=false
            if(result.isSuccess){saved=value;enabled=value.enabled;url=value.url;notice=if(value.enabled)"Enabled" else "Saved, switched off"}
            else notice="Could not save the Zilean address."
        }
    }
    Row(Modifier.fillMaxWidth().background(StakCardTint,RoundedCornerShape(16.dp)).border(1.dp,StakHairline,RoundedCornerShape(16.dp)).padding(16.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
            Text("Zilean",fontFamily=SpaceMonoFont,fontWeight=FontWeight.Bold,fontSize=15.sp,color=StakText)
            Text(if(saved.enabled)"Self-hosted indexer" else "Off",fontFamily=SpaceMonoFont,fontSize=11.sp,color=StakTextMuted)
            Text(saved.url,fontFamily=SpaceMonoFont,fontSize=9.5.sp,lineHeight=14.sp,color=StakTextMuted,maxLines=2)
        }
        Switch(enabled,{enabled=it;persist(it,url)},enabled=!busy)
    }
    StakTextField(url,{url=it;notice=null},"Server address (http://host:8181)")
    StakButton(if(busy)"Saving." else "Save Zilean",{persist(enabled,url)},Modifier.fillMaxWidth(),enabled=!busy)
    Text("DMM hashlist indexer: the best source for remux season packs. Point it at your own instance (default http://192.168.0.5:8181).",fontFamily=SpaceMonoFont,fontSize=10.5.sp,lineHeight=17.sp,color=StakTextMuted)
    notice?.let{Text(it,fontFamily=SpaceMonoFont,fontSize=10.5.sp,lineHeight=17.sp,color=StakTextMuted)}
}
