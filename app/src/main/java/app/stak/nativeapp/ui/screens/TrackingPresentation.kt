package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.*
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import app.stak.nativeapp.data.journalSeriesTitle
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.tracking.HistoryGroup
import app.stak.nativeapp.data.tracking.HistorySeason
import app.stak.nativeapp.data.tracking.JournalEntry
import app.stak.nativeapp.data.tracking.journalSeriesIdentity
import app.stak.nativeapp.data.net.number
@Composable internal fun TrackingNote(title:String,body:String){Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
    Text(title,fontFamily=TextFont,fontWeight=FontWeight.SemiBold,color=StakText)
    Text(body,fontFamily=TextFont,fontSize=11.5.sp,color=StakTextSoft)
}}

@Composable internal fun HistoryCard(group:HistoryGroup,onOpen:(MediaItem)->Unit,onEdit:(JournalEntry)->Unit,modifier:Modifier){
    var expanded by rememberSaveable(group.id){mutableStateOf(false)}
    val first=group.first
    Column(modifier.fillMaxWidth()){
        Row(Modifier.fillMaxWidth().clickable{if(group.groupedEpisodes)expanded=!expanded else onOpen(first.media)}.padding(vertical=10.dp),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically){
            LibraryArtwork(first.media.poster,first.media.name,Modifier.width(36.dp).height(54.dp))
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)){
                Text(first.media.name,fontFamily=TextFont,fontWeight=FontWeight.SemiBold,fontSize=13.5.sp,color=StakText,maxLines=2,overflow=TextOverflow.Ellipsis)
                Text(group.subtitle,fontFamily=TextFont,fontSize=11.sp,color=StakTextMuted)
            }
            if(group.groupedEpisodes)IconButton(onClick={expanded=!expanded}){
                Icon(if(expanded)Icons.Default.ExpandLess else Icons.Default.ExpandMore,if(expanded)"Collapse episodes of ${first.media.name}" else "Expand episodes of ${first.media.name}",tint=StakTextMuted)
            }else IconButton(onClick={onEdit(first)}){Icon(Icons.Default.Info,"Viewing details for ${first.media.name}",tint=StakTextMuted,modifier=Modifier.size(17.dp))}
        }
        NothingExpand(expanded){Column(Modifier.padding(start=48.dp)){
            TextButton(onClick={onOpen(journalSeriesTitle(first.media))}){Text("View title",fontFamily=TextFont,fontSize=11.sp,color=StakTextSoft)}
            group.seasons.forEach{season->HistorySeasonRow(first.media,season,onOpen,onEdit)}
        }}
        HorizontalDivider(color=Color(0x20FFFFFF))
    }
}
@Composable private fun HistorySeasonRow(media:MediaItem,season:HistorySeason,onOpen:(MediaItem)->Unit,onEdit:(JournalEntry)->Unit){
    var expanded by rememberSaveable(journalSeriesIdentity(media),season.number){mutableStateOf(false)}
    Column{
        Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clickable{expanded=!expanded}.semantics{contentDescription="${if(expanded)"Collapse"else "Expand"} season ${season.number} of ${media.name}"},verticalAlignment=Alignment.CenterVertically){
            Text("Season ${season.number}",fontFamily=TextFont,fontSize=11.5.sp,color=StakText,modifier=Modifier.weight(1f))
            Text("${season.entries.size}",fontFamily=TextFont,fontSize=11.sp,color=StakTextMuted)
            Icon(if(expanded)Icons.Default.ExpandLess else Icons.Default.ExpandMore,null,tint=StakTextMuted,modifier=Modifier.padding(horizontal=12.dp).size(18.dp))
        }
        NothingExpand(expanded){Column{season.entries.forEach{entry->
            Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clickable{onOpen(entry.media)}.padding(start=12.dp),verticalAlignment=Alignment.CenterVertically){
                Text("S${entry.media.season} E${entry.media.episode}",fontFamily=TextFont,fontSize=12.sp,color=StakTextSoft,modifier=Modifier.weight(1f))
                IconButton(onClick={onEdit(entry)}){Icon(Icons.Default.Info,"Viewing details for ${entry.media.name} S${entry.media.season} E${entry.media.episode}",tint=StakTextMuted,modifier=Modifier.size(16.dp))}
            }
        }}}
    }
}
