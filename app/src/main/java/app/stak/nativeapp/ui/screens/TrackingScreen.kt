package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.stak.nativeapp.data.*
import app.stak.nativeapp.data.db.TrackingEntity
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import app.stak.nativeapp.data.Episode
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.net.text
import app.stak.nativeapp.data.tracking.automaticWatchingRows
import app.stak.nativeapp.data.tracking.dayEntries
import app.stak.nativeapp.data.tracking.entryDay
import app.stak.nativeapp.data.tracking.entryMinutes
import app.stak.nativeapp.data.tracking.filterJournal
import app.stak.nativeapp.data.tracking.historyDateLabel
import app.stak.nativeapp.data.tracking.historyDays
import app.stak.nativeapp.data.tracking.jellyfinScope
import app.stak.nativeapp.data.tracking.journalDay
import app.stak.nativeapp.data.tracking.JournalEntry
import app.stak.nativeapp.data.tracking.sameSeries
import app.stak.nativeapp.data.tracking.SeriesProgress
import app.stak.nativeapp.data.tracking.serverTrackingStates
import app.stak.nativeapp.data.tracking.serverViewingHistory
import app.stak.nativeapp.data.tracking.trackingEntity
import app.stak.nativeapp.data.tracking.seriesProgress

@Composable fun TrackingScreen(
    onOpenTitle:(MediaItem)->Unit,viewModel:TrackingViewModel,localEntries:List<TrackingEntity> = emptyList(),
    followed:List<MediaItem> = emptyList(),knownLibrary:List<MediaItem> = emptyList(),continueWatching:List<MediaItem> = emptyList(),onOpenAccount:()->Unit={},
    onSetWatched:(JournalEntry,LocalDate?,Boolean)->Unit={_,_,_->},calendarViewModel:CalendarViewModel=androidx.lifecycle.viewmodel.compose.viewModel(),
    onPlanToWatch:(MediaItem)->Unit={},syncNotice:String?=null,onRetrySync:()->Unit={}
){
    val remote by viewModel.remote.collectAsState();val personal by viewModel.personal.collectAsState();val plans by viewModel.plans.collectAsState();val prefs by viewModel.preferences.collectAsState()
    val account=if(NativeRuntime.settings.jellyfinConnected)jellyfinScope()else "local"
    var today by remember{mutableStateOf(LocalDate.now())};val owner=LocalLifecycleOwner.current
    DisposableEffect(owner){val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_RESUME)today=LocalDate.now()};owner.lifecycle.addObserver(observer);onDispose{owner.lifecycle.removeObserver(observer)}}
    LaunchedEffect(today){val now=ZonedDateTime.now();delay(Duration.between(now,now.toLocalDate().plusDays(1).atStartOfDay(now.zone)).toMillis().coerceAtLeast(1000));today=LocalDate.now()}
    LaunchedEffect(account){viewModel.refresh()}
    val libraryObservedAt=remember(knownLibrary){System.currentTimeMillis()}
    val resumeObservedAt=remember(continueWatching){System.currentTimeMillis()}
    val states=remember(remote,personal.remote,account,knownLibrary,continueWatching){serverTrackingStates(account,remote+personal.remote+serverTrackingStates(account,emptyList(),continueWatching,resumeObservedAt)+serverTrackingStates(account,emptyList(),knownLibrary,libraryObservedAt))}
    val entries=remember(personal.events,states,account){serverViewingHistory(account,personal.events,states)}
    val archive=remember(personal.events){personal.events.filter{!it.source.equals("Jellyfin",true)}.map{it.journal()}.sortedByDescending{it.watchedAt?:Long.MIN_VALUE}}
    LaunchedEffect(states,knownLibrary,continueWatching){viewModel.progressCandidates(emptyList(),states,knownLibrary+continueWatching)}
    val progress=remember(plans,states,today){plans.map{seriesProgress(it.copy(status="watching"),states,today)}}
    val watching=remember(progress,states,continueWatching){automaticWatchingRows(progress,states,continueWatching)}
    val trackedCalendar=remember(followed,watching){(followed+watching.map{it.media}).distinctBy{"${it.type}:${it.mediaKey}"}}

    val tab=when(prefs.view){"calendar"->"calendar";"history","stats"->"history";else->"overview"}
    fun selectTab(value:String){viewModel.preferences(prefs.copy(view=value))}

    // Shared month across all three tabs.
    var monthIso by rememberSaveable{mutableStateOf(YearMonth.now().toString())}
    val month=runCatching{YearMonth.parse(monthIso)}.getOrDefault(YearMonth.now())
    fun selectMonth(value:YearMonth){monthIso=value.toString()}
    var selectedDayIso by rememberSaveable{mutableStateOf<String?>(null)}
    val selectedDay=selectedDayIso?.let{r->runCatching{LocalDate.parse(r)}.getOrNull()}

    var earlier by rememberSaveable{mutableStateOf(false)}
    var info by remember{mutableStateOf(false)}
    var search by rememberSaveable{mutableStateOf(false)}
    var query by rememberSaveable{mutableStateOf("")}
    var type by rememberSaveable{mutableStateOf("all")}
    var details by remember{mutableStateOf<JournalEntry?>(null)}
    var title by remember{mutableStateOf<MediaItem?>(null)}
    var episodes by remember{mutableStateOf<MediaItem?>(null)}

    val overviewScroll=rememberLazyListState();val historyScroll=rememberLazyListState();val calendarScroll=rememberLazyListState()
    val scope=rememberCoroutineScope()
    val source=if(earlier)archive else entries
    val selected=remember(source,prefs,today,earlier){filterJournal(source,prefs.copy(period="all",type=if(prefs.type=="series")"episode"else prefs.type),today)}
    val historyMonths=remember(selected){selected.mapNotNull{entryDay(it)?.let{day->YearMonth.from(day)}}.distinct().sortedDescending()}
    val monthIndices=remember(selected,historyMonths,earlier){
        var index=2
        buildMap{
            historyMonths.forEach{ym->
                put(ym,index)
                val rows=selected.filter{entryDay(it)?.let{day->YearMonth.from(day)}==ym}
                val days=historyDays(rows)
                index+=1+days.size+days.sumOf{it.groups.size}
            }
        }
    }

    LazyColumn(
        state=when(tab){"history"->historyScroll;"calendar"->calendarScroll;else->overviewScroll},
        modifier=Modifier.fillMaxSize().semantics{contentDescription="Tracking content"},
        contentPadding=PaddingValues(16.dp,20.dp,16.dp,128.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp)
    ){
        item(key="header"){
            Column{
                Row(Modifier.fillMaxWidth().padding(bottom=12.dp),verticalAlignment=Alignment.CenterVertically){
                    StakPageHeader(when(tab){"history"->"History";"calendar"->"Calendar";else->"Tracking"},modifier=Modifier.weight(1f))
                    if(tab=="history"){
                        IconButton(onClick={search=!search;if(!search)query=""}){Icon(if(search)Lucide.X else Lucide.Search,if(search)"Close history search"else "Search history",tint=StakTextMuted,modifier=Modifier.size(20.dp))}
                    }
                    if(tab=="calendar"){
                        IconButton(onClick={calendarViewModel.refresh(trackedCalendar,YearMonth.from(runCatching{LocalDate.parse(prefs.date)}.getOrDefault(today)),prefs.weekStart,true)}){Icon(Lucide.Refresh,"Refresh release calendar",tint=StakText,modifier=Modifier.size(18.dp))}
                    }
                    IconButton(onClick={info=true}){Icon(Icons.Default.Info,"About tracking",tint=StakTextMuted,modifier=Modifier.size(19.dp))}
                }
                StakTabs(
                    listOf("overview" to "Overview","history" to "History","calendar" to "Calendar"),
                    tab,
                    { selectTab(it) }
                )
            }
        }
        when(tab){
            "overview"->item(key="overview"){
                TrackingOverview(
                    entries=entries,
                    today=today,
                    month=month,
                    onMonth={selectMonth(it)},
                    selectedDay=selectedDay,
                    onSelectDay={day->selectedDayIso=day?.toString()},
                    onOpenTitle=onOpenTitle,
                    onHistory={selectTab("history")},
                    onConnect=onOpenAccount,
                    hasJellyfin=account!="local"
                )
            }
            "calendar"->item(key="calendar"){ReleaseCalendar(trackedCalendar,prefs,{viewModel.preferences(it)},onOpenTitle,calendarViewModel)}
            else->{
                item(key="history-controls"){
                    Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                            Text("${selected.size} ${if(selected.size==1)"entry"else "entries"}",fontFamily=TextFont,fontSize=11.sp,color=StakTextMuted,modifier=Modifier.weight(1f))
                            if(archive.isNotEmpty()){
                                StakChip("Jellyfin",!earlier,{earlier=false})
                                Spacer(Modifier.width(6.dp))
                                StakChip("Earlier records",earlier,{earlier=true})
                            }
                        }
                        if(search)StakTextField(query,{query=it},"Search activity")
                        MediaTypeSelector(listOf("all" to "All","movie" to "Movies","episode" to "Episodes"),if(prefs.type=="series")"episode"else prefs.type,{viewModel.preferences(prefs.copy(type=it))})
                        if(historyMonths.isNotEmpty()){
                            val years=remember(historyMonths){historyMonths.map{it.year}.distinct().sortedDescending()}
                            if(years.size>1){
                                LazyRow(horizontalArrangement=Arrangement.spacedBy(14.dp),verticalAlignment=Alignment.CenterVertically){
                                    items(years,key={it}){year->
                                        val on=year==month.year
                                        Text(
                                            "$year",
                                            fontFamily=TextFont,fontSize=9.sp,letterSpacing=.8.sp,
                                            color=if(on)StakText else StakTextFaint,
                                            modifier=Modifier.clickable{
                                                historyMonths.firstOrNull{it.year==year}?.let{target->
                                                    selectMonth(target)
                                                    monthIndices[target]?.let{index->scope.launch{historyScroll.scrollToItem(index)}}
                                                }
                                            }.padding(vertical=4.dp)
                                        )
                                    }
                                }
                            }
                            LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically){
                                items(historyMonths,key={it.toString()}){ym->
                                    val on=ym==month
                                    Text(
                                        ym.format(DateTimeFormatter.ofPattern("MMM yy",Locale.ENGLISH)).uppercase(Locale.ENGLISH),
                                        fontFamily=TextFont,fontSize=9.sp,letterSpacing=.8.sp,
                                        color=if(on)StakText else StakTextFaint,
                                        modifier=Modifier
                                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(7.dp))
                                            .clickable{selectMonth(ym);monthIndices[ym]?.let{index->scope.launch{historyScroll.scrollToItem(index)}}}
                                            .padding(horizontal=8.dp,vertical=6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                if(selected.isEmpty())item{Text("No viewings in this selection.",fontFamily=TextFont,fontSize=11.5.sp,color=StakTextMuted)}
                historyMonths.forEach{ym->
                    val monthRows=selected.filter{entryDay(it)?.let{day->YearMonth.from(day)}==ym}
                    val monthLabel=run{
                        val mins=monthRows.sumOf{entryMinutes(it).first}
                        listOfNotNull(ym.format(DateTimeFormatter.ofPattern("MMMM yyyy",Locale.ENGLISH)).uppercase(Locale.ENGLISH),"${monthRows.size} ${if(monthRows.size==1)"entry"else "entries"}",formatMinutes(mins).takeIf{mins>0}).joinToString("  ·  ")
                    }
                    item(key="month:$ym"){Text(monthLabel,fontFamily=DisplayFont,fontWeight=FontWeight.Bold,fontSize=14.sp,letterSpacing=1.sp,color=StakText,modifier=Modifier.padding(top=16.dp))}
                    historyDays(monthRows).forEach{day->
                        val dayEntries=day.groups.flatMap{it.entries}
                        val dayMinutes=dayEntries.sumOf{entryMinutes(it).first}
                        val dayLabel=listOfNotNull(historyDateLabel(day.date,today),"${dayEntries.size} ${if(dayEntries.size==1)"entry"else "entries"}",formatMinutes(dayMinutes).takeIf{dayMinutes>0}).joinToString("  ·  ")
                        item(key="day:${day.date}"){Text(dayLabel,fontFamily=TextFont,fontSize=9.5.sp,letterSpacing=.6.sp,color=StakTextSoft,modifier=Modifier.padding(top=10.dp))}
                        items(day.groups,key={it.id}){group->HistoryCard(group,onOpenTitle,{details=it},stakItemMotion())}
                    }
                }
            }
        }
    }
    episodes?.let{media->progress.firstOrNull{sameSeries(it.plan.media,media)}?.let{p->ProgressEpisodesDialog(p,today,{episodes=null},{episodes=null;onOpenTitle(media)},{_,_->},{})}}
    title?.let{media->GlassAlertDialog({title=null},title={Text(media.name,fontFamily=TextFont)},text={Column{JellyfinQualityButton(media);StakButton("View title",{title=null;onOpenTitle(media)})}},confirmButton={StakButton("Close",{title=null})})}
    details?.let{entry->
        var confirmRemove by remember{mutableStateOf(false)}
        GlassAlertDialog({details=null},title={Text(entry.media.name,fontFamily=TextFont)},text={Column(verticalArrangement=Arrangement.spacedBy(10.dp)){Text("${entry.source} · ${historyDateLabel(journalDay(entry.watchedAt),today)}",fontFamily=TextFont,fontSize=10.5.sp,color=StakTextSoft);StakButton("View title",{details=null;onOpenTitle(entry.media)});StakButton("Remove from history",{confirmRemove=true},variant=StakButtonVariant.Destructive)}},confirmButton={StakButton("Close",{details=null})})
        if(confirmRemove)GlassAlertDialog({confirmRemove=false},title={Text("Remove from history",fontFamily=TextFont)},text={Text("Remove ${entry.media.name} from your history? Jellyfin stays unchanged.",fontFamily=TextFont,fontSize=11.sp,lineHeight=17.sp,color=StakTextSoft)},confirmButton={StakButton("Remove",{confirmRemove=false;details=null;viewModel.removeEntry(entry)},variant=StakButtonVariant.Destructive)})
    }
    if(info)GlassAlertDialog({info=false},title={Text("About tracking",fontFamily=DisplayFont)},text={Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
        TrackingNote("Jellyfin","Playback position and watched state come from your Jellyfin user. STAK never changes them. Refreshes and reconnection update the local view.")
        TrackingNote("History","Jellyfin may not provide every viewing or rewatch. Earlier manually recorded entries are preserved separately under Earlier records and do not affect current progress or statistics.")
        TrackingNote("Runtime","Estimated runtime sums known media lengths, not time spent watching. + means partial data; — means unavailable. Charts use dated entries in your device’s time zone.")
    }},confirmButton={StakButton("Got it",{info=false})})
}
