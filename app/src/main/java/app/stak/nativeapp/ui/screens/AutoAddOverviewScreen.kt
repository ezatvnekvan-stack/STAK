@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.stak.nativeapp.data.*
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import app.stak.nativeapp.data.Episode
import app.stak.nativeapp.data.followingSummary
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.net.text
import app.stak.nativeapp.data.rules.autoAddMode
import app.stak.nativeapp.data.rules.ServerEvent
import app.stak.nativeapp.data.rules.WatchEpisode
import app.stak.nativeapp.data.rules.watchEpisodeReason
import app.stak.nativeapp.data.rules.watchEventLabel
import app.stak.nativeapp.data.rules.watchNeedsAttention
import app.stak.nativeapp.data.rules.watchQuality
import app.stak.nativeapp.data.rules.watchRelative
import app.stak.nativeapp.data.rules.watchRuleError
import app.stak.nativeapp.data.rules.WatchRuleModel
import app.stak.nativeapp.data.rules.WatchRules
import app.stak.nativeapp.data.rules.WatchRuleStatus
import app.stak.nativeapp.data.rules.watchStatusLabel

@Composable fun AutoAddOverviewScreen(onLibrary:()->Unit,onTorBox:()->Unit,onSettings:()->Unit,
                                      onOpenTitle:(MediaItem)->Unit={},refreshEnabled:Boolean=true,
                                      knownSeries:List<MediaItem> = emptyList()) {
    val revision by WatchRules.revision.collectAsState()
    val rows by WatchRules.episodeRows.collectAsState()
    val issue by WatchRules.issue.collectAsState()
    val busy by WatchRules.refreshing.collectAsState()
    val doc=remember(revision){WatchRules.store.read()}
    val statuses=doc.statuses.associateBy{it.ruleId}
    val displayRules=remember(doc.rules,knownSeries){doc.rules.map{rule->
        val known=knownSeries.firstOrNull{it.isSeries&&(
            rule.seriesImdb!=null&&it.imdbId==rule.seriesImdb||
            rule.seriesJellyfin!=null&&(it.jellyfinSeriesId==rule.seriesJellyfin||it.jellyfinId==rule.seriesJellyfin))}
        rule.copy(poster=rule.poster?:known?.poster)
    }}
    val paired=doc.connection.enabled&&doc.connection.url.isNotBlank()&&doc.connection.token.isNotBlank()
    val scope=rememberCoroutineScope()
    val owner=LocalLifecycleOwner.current
    var query by rememberSaveable{mutableStateOf("")}
    var selected by rememberSaveable{mutableStateOf<String?>(null)}
    var editing by remember{mutableStateOf<WatchRuleModel?>(null)}
    var now by remember{mutableLongStateOf(System.currentTimeMillis())}
    var events by remember{mutableStateOf<List<ServerEvent>>(emptyList())}
    var busyAll by remember{mutableStateOf(false)}
    LaunchedEffect(owner,paired,refreshEnabled){
        if(paired&&refreshEnabled)owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED){
            while(true){
                WatchRules.refresh();events=WatchRules.events(20);now=System.currentTimeMillis()
                try{
                    WatchRules.streamEvents(30){event->
                        if(events.none{it.kind==event.kind&&it.at==event.at})events=(listOf(event)+events).take(20)
                    }
                }catch(c:kotlinx.coroutines.CancellationException){throw c}
                catch(_:Exception){kotlinx.coroutines.delay(15000)}
            }
        }
    }
    val shown=displayRules.filter{it.seriesName.contains(query,true)}
        .sortedWith(compareByDescending<WatchRuleModel>{watchNeedsAttention(it,statuses[it.ruleId])}.thenBy{it.seriesName.lowercase()})
    val attention=shown.filter{watchNeedsAttention(it,statuses[it.ruleId])}
    val waiting=shown.filter{rule->rule !in attention&&statuses[rule.ruleId]?.statuses?.any{(key,value)->value>0&&key in setOf("waiting_torbox_cache","waiting_release_match")}==true}
    val paused=shown.filter{rule->rule !in attention&&rule !in waiting&&rule.paused}
    val active=shown.filter{rule->rule !in attention&&rule !in waiting&&rule !in paused}
    val groups=listOf(
        AutoAddGroup("Needs attention",attention),
        AutoAddGroup("Waiting for a cached release",waiting),
        AutoAddGroup("Active",active),
        AutoAddGroup("Paused",paused)
    ).filter{it.rules.isNotEmpty()}
    LibraryRefresh(busy,{scope.launch{WatchRules.refresh()}},paired){
        LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp,22.dp,16.dp,120.dp),verticalArrangement=Arrangement.spacedBy(0.dp)){
            item(key="header"){
                Column(Modifier.nothingReveal("autoadd-header")){
                    LibraryTopBar(
                        "autoadd",
                        { when (it) { "jellyfin" -> onLibrary(); "torbox" -> onTorBox() } },
                        autoAddBadge = attention.size.takeIf { it > 0 }?.toString()
                    ) { close ->
                        DropdownMenuItem(text={Text("STAK Server settings")},onClick={close();onSettings()})
                    }
                    val movies=doc.rules.count{it.kind=="movie"}
                    StakCountLine(
                        "${doc.rules.size} followed" + (if (movies > 0) " · $movies ${if (movies == 1) "movie" else "movies"}" else ""),
                        if (attention.isEmpty()) "Up to date" else "${attention.size} need attention",
                        if (attention.isEmpty()) StakTextFaint else StakAccent
                    )
                    if(doc.rules.isNotEmpty()){
                        Spacer(Modifier.height(8.dp))
                        GlassBarSurface(Modifier.fillMaxWidth()){
                            StakActionCell("Pause all",!busyAll&&doc.rules.any{!it.paused},Modifier.weight(1f)){
                                scope.launch{busyAll=true;try{WatchRules.setAllPaused(true)}finally{busyAll=false}}
                            }
                            GlassBarDivider()
                            StakActionCell("Resume all",!busyAll&&doc.rules.any{it.paused},Modifier.weight(1f)){
                                scope.launch{busyAll=true;try{WatchRules.setAllPaused(false)}finally{busyAll=false}}
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    if(!paired){
                        AutoAddMessage("Connect your watcher","Pair once to manage automatic cached-only additions.","Set up",onSettings)
                    }else if(issue!=null){
                        AutoAddMessage("STAK Server could not update","Showing the last known state. Your server may still be running.","Connection settings",onSettings)
                    }
                    Spacer(Modifier.height(14.dp))
                    StakToolRow(
                        query=query,onQuery={query=it},placeholder="Search followed titles",
                        trailingLabel="SETTINGS",trailingIcon=Lucide.Settings,onTrailing=onSettings
                    )
                    Spacer(Modifier.height(14.dp))
                }
            }
            if(shown.isEmpty())item(key="empty"){
                Column(Modifier.nothingReveal("autoadd-empty")){
                    if(doc.rules.isEmpty())
                        StakState("Your titles, automatically","Open a series or movie and choose Auto-add. You decide the quality; only cached releases can be added.")
                    else
                        StakState("Nothing here","No titles match this search.")
                }
            }
            groups.forEach{group->
                item(key="group-${group.label}"){ StakGroupHeader(group.label, group.rules.size, accent = group.label == "Needs attention" || group.label.startsWith("Waiting")) }
                items(group.rules,key={it.ruleId}){rule->
                    AutoAddSeriesRow(rule,statuses[rule.ruleId],rows[rule.ruleId].orEmpty(),now,{selected=rule.ruleId})
                }
            }
            if(paired&&events.isNotEmpty()){
                item(key="activity-header"){
                    Column(Modifier.padding(bottom=4.dp)){
                        StakGroupHeader("Activity")
                        Text("Latest events reported by the server.",fontFamily=SpaceMonoFont,fontSize=10.5.sp,color=StakTextMuted,modifier=Modifier.padding(bottom=4.dp))
                    }
                }
                items(events.take(8)){event->
                    Row(Modifier.fillMaxWidth().padding(vertical=6.dp),verticalAlignment=Alignment.Top,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){
                            Text(watchEventLabel(event.kind),fontFamily=SpaceMonoFont,fontSize=11.5.sp,color=StakText)
                            event.episode?.takeIf{it.isNotBlank()}?.let{Text(it,fontFamily=SpaceMonoFont,fontSize=9.sp,color=StakTextMuted)}
                        }
                        Text(watchRelative(event.at,now),fontFamily=SpaceMonoFont,fontSize=9.sp,color=StakTextMuted)
                    }
                    HorizontalDivider(color=Color.White.copy(alpha=.07f))
                }
            }
        }
    }
    val current=displayRules.firstOrNull{it.ruleId==selected}
    if(current!=null&&editing==null)AutoAddDetails(current,statuses[current.ruleId],rows[current.ruleId].orEmpty(),issue,now,
        onDismiss={selected=null},onEdit={editing=current},onOpenTitle={onOpenTitle(ruleMedia(current))})
    editing?.let{rule->AutoAddSheet(ruleMedia(rule),rule.watchedSeasons.ifEmpty{listOf(1)},onDismiss={editing=null},onOpenSettings={editing=null;selected=null;onSettings()})}
}

private fun ruleMedia(rule:WatchRuleModel)=MediaItem(id=rule.seriesImdb?:rule.seriesTmdb?.let{"tmdb:$it"}?:rule.seriesJellyfin.orEmpty(),
    imdbId=rule.seriesImdb,type=if(rule.kind=="movie")"movie" else "series",name=rule.seriesName,poster=rule.poster,jellyfinSeriesId=rule.seriesJellyfin)

internal data class AutoAddGroup(val label:String,val rules:List<WatchRuleModel>)

@Composable private fun AutoAddMessage(title:String,body:String,action:String,onClick:()->Unit){
    Column(Modifier.fillMaxWidth().padding(vertical=6.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        StakHairline()
        Text(title,fontFamily=SpaceMonoFont,fontWeight=FontWeight.SemiBold,fontSize=11.5.sp,color=StakText)
        Text(body,fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=18.sp,color=StakTextMuted)
        StakButton(action,onClick,compact=true,variant=StakButtonVariant.Ghost)
        StakHairline()
    }
}

@Composable internal fun AutoAddBadge(label:String,attention:Boolean=false){
    Row(Modifier.clip(RoundedCornerShape(8.dp)).border(1.dp,if(attention)StakAccent.copy(alpha=.6f) else Color.White.copy(alpha=.22f),RoundedCornerShape(8.dp))
        .nothingSignal(label).padding(horizontal=8.dp,vertical=5.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
        Box(Modifier.size(4.dp).background(if(attention)StakAccent else StakText,RoundedCornerShape(2.dp)))
        Text(label,fontFamily=SpaceMonoFont,fontSize=11.sp,color=StakText)
    }
}

@Composable private fun AutoAddSeriesRow(rule:WatchRuleModel,status:WatchRuleStatus?,episodes:List<WatchEpisode>,now:Long,onClick:()->Unit){
    val attention=watchNeedsAttention(rule,status)
    val next=status?.nextCheck?:0L
    val added=status?.lastAdded?:0L
    Column(Modifier.fillMaxWidth().nothingReveal("autoadd:${rule.ruleId}")){
        StakRow(
            poster=rule.poster,
            title=rule.seriesName,
            meta=listOf(
                "Auto-add · ${autoAddMode(rule)}",
                followingSummary(rule,status,episodes),
                buildList{
                    if(next>0)add("Next check ${watchRelative(next,now)}")
                    if(added>0)add("Added ${watchRelative(added,now)}")
                }.joinToString(" · ")
            ),
            onClick=onClick,
            artworkWidth=48,
            artworkHeight=72
        ){
            if(attention)Box(Modifier.size(5.dp).background(StakAccent,androidx.compose.foundation.shape.CircleShape))
            Spacer(Modifier.width(8.dp))
            Icon(Lucide.ChevronRight,null,tint=StakTextMuted,modifier=Modifier.size(16.dp))
        }
    }
}

@Composable internal fun AutoAddDetails(rule:WatchRuleModel,status:WatchRuleStatus?,rows:List<WatchEpisode>,issue:String?,now:Long,
                                     onDismiss:()->Unit,onEdit:()->Unit,onOpenTitle:()->Unit){
    val scope=rememberCoroutineScope()
    var busy by remember{mutableStateOf(false)}
    var stop by remember{mutableStateOf(false)}
    var notice by remember{mutableStateOf<String?>(null)}
    var selectedEpisode by rememberSaveable(rule.ruleId){mutableStateOf<String?>(null)}
    LaunchedEffect(rule.ruleId){WatchRules.loadEpisodes(rule.ruleId)}
    GlassDialog(onDismiss=onDismiss){
        Column(Modifier.fillMaxWidth().heightIn(max=androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp*.78f).verticalScroll(rememberScrollState()).padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            Text(rule.seriesName,fontFamily=DotoFont,fontSize=22.sp,color=StakText)
            AutoAddBadge(autoAddMode(rule),watchNeedsAttention(rule,status))
            Text(watchQuality(rule),fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=18.sp,color=StakTextMuted)
            Text("Updated: ${watchRelative(status?.fetchedAt?:0,now)}",fontFamily=SpaceMonoFont,fontSize=11.sp,color=StakTextMuted)
            status?.let{value->
                if(value.nextCheck>0)Text("Next check: ${watchRelative(value.nextCheck,now)}",fontFamily=SpaceMonoFont,fontSize=11.sp,color=StakTextMuted)
                if(value.lastAdded>0)Text("Last added: ${watchRelative(value.lastAdded,now)}",fontFamily=SpaceMonoFont,fontSize=11.sp,color=StakTextMuted)
            }
            if(issue!=null)Text("Connection unavailable. These are the last known episode states.",fontFamily=SpaceMonoFont,fontSize=11.sp,color=StakTextMuted)
            FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                StakButton("Settings",onEdit,compact=true,enabled=!busy)
                StakButton(if(rule.paused)"Resume" else "Pause",{scope.launch{busy=true;try{WatchRules.setPaused(rule.ruleId,!rule.paused);notice=WatchRules.issue.value?:"Change confirmed by watcher."}finally{busy=false}}},compact=true,enabled=!busy&&rule.pendingAction!="off")
                StakButton("Refresh status",{scope.launch{busy=true;try{WatchRules.refresh();WatchRules.loadEpisodes(rule.ruleId)}finally{busy=false}}},compact=true,enabled=!busy)
                StakButton("Check now",{scope.launch{busy=true;notice=null
                    try{WatchRules.checkNow(rule.ruleId);kotlinx.coroutines.delay(2500);WatchRules.refresh();WatchRules.loadEpisodes(rule.ruleId);notice="Check requested. Episodes update on the next refresh."}
                    catch(c:kotlinx.coroutines.CancellationException){throw c}
                    catch(error:Exception){notice=watchRuleError(error)}
                    finally{busy=false}}},compact=true,enabled=!busy&&!rule.paused&&rule.pendingAction!="off")
                StakButton("View title",onOpenTitle,compact=true,variant=StakButtonVariant.Ghost)
            }
            notice?.let{Text(it,fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=18.sp,color=StakTextMuted)}
            if(busy)StakLoadingProgress()
            if(rule.kind=="movie"){
                Text("MOVIE",fontFamily=SpaceMonoFont,fontSize=11.sp,color=StakTextMuted)
                Text(followingSummary(rule,status,emptyList()),fontFamily=SpaceMonoFont,fontSize=11.5.sp,lineHeight=20.sp,color=StakTextMuted)
                Text("A movie rule looks for one release. Only cached releases are added; nothing is deleted.",fontFamily=SpaceMonoFont,fontSize=10.5.sp,lineHeight=16.sp,color=StakTextMuted)
            }else{
            Text("EPISODES",fontFamily=SpaceMonoFont,fontSize=11.sp,color=StakTextMuted)
            if(rows.isEmpty())Text("Episode details appear after a successful status update.",fontFamily=SpaceMonoFont,fontSize=11.5.sp,color=StakTextMuted)
            rows.forEach{episode->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable{selectedEpisode=if(selectedEpisode==episode.label)null else episode.label}.padding(vertical=10.dp)){
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                        Text(episode.label,fontFamily=SpaceMonoFont,fontSize=11.sp,color=StakText)
                        Text(watchStatusLabel(episode.status),Modifier.weight(1f),fontFamily=SpaceMonoFont,fontSize=11.sp,color=StakText)
                        Icon(Lucide.ChevronDown,"Episode details",tint=StakTextMuted,modifier=Modifier.size(14.dp))
                    }
                    NothingExpand(selectedEpisode==episode.label){Column(Modifier.padding(top=10.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                        Text(watchEpisodeReason(episode),fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=18.sp,color=StakTextMuted)
                        AutoAddStages(episode.status)
                        Text("Last check: ${watchRelative(episode.lastCheck,now)}",fontFamily=SpaceMonoFont,fontSize=11.sp,color=StakTextMuted)
                        if(episode.nextCheck>0)Text("Next check: ${watchRelative(episode.nextCheck,now)}",fontFamily=SpaceMonoFont,fontSize=11.sp,color=StakTextMuted)
                    }}
                }
                HorizontalDivider(color=Color.White.copy(alpha=.08f))
            }
            }
            StakButton(if(rule.pendingAction=="off")"Retry stop request" else if(rule.kind=="movie")"Stop following movie" else "Turn off Auto-add",{stop=true},compact=true,enabled=!busy,variant=StakButtonVariant.Destructive)
            Text("Turning off keeps existing TorBox items and watcher history.",fontFamily=SpaceMonoFont,fontSize=10.5.sp,lineHeight=16.sp,color=StakTextMuted)
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End){StakButton("Close",onDismiss,compact=true,variant=StakButtonVariant.Ghost)}
    }
    if(stop)GlassAlertDialog(onDismissRequest={if(!busy)stop=false},title={Text("Turn off Auto-add?")},
        text={Text("Stop automatic additions for “${rule.seriesName}”? Existing media and history will remain.")},
        confirmButton={StakButton(if(busy)"Stopping…" else "Turn off",{scope.launch{busy=true;try{WatchRules.turnOff(rule.ruleId);notice=WatchRules.issue.value?:"Auto-add stopped.";stop=false}finally{busy=false}}},enabled=!busy)},
        dismissButton={StakButton("Keep enabled",{stop=false},enabled=!busy)})
}

@Composable private fun AutoAddStages(status:String){
    val stage=when(status){"available_jellyfin"->3;"waiting_library"->1;"added_torbox"->1;"waiting_torbox_cache"->0;else->-1}
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
        listOf("Release","TorBox","Filter","Jellyfin").forEachIndexed{i,label->
            Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(6.dp)){
                Box(Modifier.size(6.dp).nothingSignal(stage).background(if(i<=stage&&status!="connection_unavailable")StakText else Color.White.copy(alpha=.16f),RoundedCornerShape(2.dp)))
                Text(label,fontFamily=SpaceMonoFont,fontSize=11.sp,color=StakTextMuted)
            }
        }
    }
}
