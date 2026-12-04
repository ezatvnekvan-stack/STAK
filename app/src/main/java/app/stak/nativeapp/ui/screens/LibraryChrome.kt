@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import app.stak.nativeapp.data.net.text

enum class JellyfinSyncState { Idle, Syncing, Done, Failed }

@Composable internal fun LibraryHeader(
    actions: @Composable (() -> Unit) -> Unit,
    syncState: JellyfinSyncState = JellyfinSyncState.Idle,
    onSync: (() -> Unit)? = null,
    section: String = "jellyfin",
    onSection: (String) -> Unit = {},
    autoAddBadge: String? = null
) {
    var menu by remember { mutableStateOf(false) }
    StakPageHeader("Library", trailing = {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            LibrarySourcePill(section, onSection, autoAddBadge)
            if (onSync != null) JellyfinSyncButton(syncState, onSync)
            Box {
                StakIconButton({ menu = true }) { Icon(Icons.Default.MoreVert, "Library actions", tint = StakText, modifier = Modifier.size(21.dp)) }
                GlassDropdownMenu(menu, { menu = false }) {
                    actions { menu = false }
                }
            }
        }
    })
}

/**
 * The library's source switch lives in the header as a pill: one tap opens a menu whose rows are
 * full-height and labelled, so Jellyfin / TorBox / Auto-add stays comfortable to reach without a
 * second navigation bar under the title. The current source carries a check.
 */
@Composable
private fun LibrarySourcePill(section: String, onSection: (String) -> Unit, badge: String?) {
    var open by remember { mutableStateOf(false) }
    val sources = listOf(
        Triple("jellyfin", "Jellyfin", null),
        Triple("torbox", "TorBox", null),
        Triple("autoadd", "Auto-add", badge)
    )
    val label = sources.firstOrNull { it.first == section }?.second ?: "Jellyfin"
    Box {
        Row(
            Modifier.height(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, Color.White.copy(alpha = .16f), RoundedCornerShape(10.dp))
                .clickable(role = Role.Button) { open = true }
                .semantics {
                    contentDescription = "Library source"
                    stateDescription = label
                }
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                label.uppercase(), fontFamily = TextFont, fontSize = 9.sp,
                letterSpacing = .9.sp, color = StakText, maxLines = 1
            )
            Icon(Lucide.ChevronDown, null, tint = StakTextMuted, modifier = Modifier.size(13.dp))
        }
        GlassDropdownMenu(open, { open = false }) {
            sources.forEach { (key, name, count) ->
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(name, Modifier.weight(1f), fontFamily = TextFont, fontSize = 12.sp, color = StakText)
                            if (!count.isNullOrBlank()) Text(
                                count, fontFamily = TextFont, fontSize = 10.sp, color = StakAccentInk
                            )
                            if (key == section) {
                                Spacer(Modifier.width(8.dp))
                                Icon(Lucide.Check, null, tint = StakText, modifier = Modifier.size(14.dp))
                            }
                        }
                    },
                    onClick = {
                        open = false
                        if (key != section) onSection(key)
                    }
                )
            }
        }
    }
}

/**
 * The Jellyfin mark from the poster badges with a sync badge: one tap queues a Torvia
 * sync, waits for it, then asks Jellyfin to scan so new downloads show up immediately.
 */
@Composable
private fun JellyfinSyncButton(state:JellyfinSyncState,onSync:()->Unit){
    val reduced=LocalReducedMotion.current
    val spin=androidx.compose.animation.core.rememberInfiniteTransition(label="jellyfin-sync")
    val angle by spin.animateFloat(0f,360f,androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(StakMotion.Ambient,easing=androidx.compose.animation.core.LinearEasing),androidx.compose.animation.core.RepeatMode.Restart),label="jellyfin-sync-angle")
    StakIconButton({if(state!=JellyfinSyncState.Syncing)onSync()},Modifier.graphicsLayer{alpha=if(state==JellyfinSyncState.Syncing).55f else 1f}){
        Box(Modifier.size(22.dp),contentAlignment=Alignment.Center){
            JellyfinLogo(Modifier.size(19.dp),if(state==JellyfinSyncState.Failed)StakAccent else StakText,
                if(state==JellyfinSyncState.Syncing)"Syncing Jellyfin library" else "Sync Jellyfin library")
            Box(Modifier.align(Alignment.BottomEnd).size(12.dp).clip(androidx.compose.foundation.shape.CircleShape).background(StakBackground),contentAlignment=Alignment.Center){
                when(state){
                    JellyfinSyncState.Syncing->Icon(Lucide.Refresh,null,tint=StakAccent,modifier=Modifier.size(8.dp).graphicsLayer{rotationZ=if(reduced)0f else angle})
                    JellyfinSyncState.Done->Icon(Lucide.Check,null,tint=StakSuccess,modifier=Modifier.size(9.dp))
                    JellyfinSyncState.Failed->Icon(Lucide.X,null,tint=StakAccent,modifier=Modifier.size(8.dp))
                    JellyfinSyncState.Idle->Icon(Lucide.Refresh,null,tint=StakTextMuted,modifier=Modifier.size(8.dp))
                }
            }
        }
    }
}

@Composable internal fun LibraryChoice(label:String,connected:Boolean,onClick:()->Unit,modifier:Modifier=Modifier){
    val shape=RoundedCornerShape(11.dp)
    Row(modifier.heightIn(min=44.dp).clip(shape).background(Color.White.copy(alpha=.025f)).border(1.dp,Color.White.copy(alpha=.3f),shape).clickable(onClick=onClick).semantics{contentDescription="Choose library";stateDescription=if(connected)"Connected"else "Not connected";role=Role.Button}.padding(horizontal=12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
        Box(Modifier.size(5.dp).background(if(connected)Color(0xff10b981)else StakTextMuted,RoundedCornerShape(5.dp)))
        Text(label,Modifier.weight(1f),fontFamily=TextFont,fontSize=11.sp,color=StakText,maxLines=1,overflow=TextOverflow.Ellipsis)
        Icon(Lucide.ChevronDown,null,tint=StakTextMuted,modifier=Modifier.size(15.dp))
    }
}

internal val librarySortOptions=listOf("newest" to "Recently added","name" to "Title A–Z","name_desc" to "Title Z–A","year" to "Release year")
internal val libraryTypeOptions=listOf("all" to "All","movie" to "Movies","series" to "Series")

@Composable internal fun LibrarySortChoice(sort:String,onSelect:(String)->Unit,modifier:Modifier=Modifier){
    var open by remember{mutableStateOf(false)}
    val label=librarySortOptions.firstOrNull{it.first==sort}?.second?:"Title A–Z"
    Box(modifier){
        Row(Modifier.fillMaxWidth().heightIn(min=44.dp).clip(RoundedCornerShape(11.dp))
            .border(1.dp,Color.White.copy(alpha=.30f),RoundedCornerShape(11.dp))
            .clickable{open=true}.semantics{contentDescription="Sort library";stateDescription=label;role=Role.Button}
            .padding(horizontal=12.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Sort by: $label",Modifier.weight(1f),fontFamily=TextFont,fontSize=11.sp,lineHeight=17.sp,color=StakText,maxLines=2,overflow=TextOverflow.Ellipsis)
            Icon(Lucide.ChevronDown,null,tint=StakTextMuted,modifier=Modifier.size(15.dp))
        }
        GlassDropdownMenu(open,{open=false}){librarySortOptions.forEach{(key,text)->DropdownMenuItem(text={Text(text)},onClick={open=false;onSelect(key)})}}
    }
}

/** Existing loaders remain authoritative; dragging never requests a server scan. */
@Composable internal fun LibraryRefresh(refreshing:Boolean,onRefresh:()->Unit,enabled:Boolean=true,content:@Composable BoxScope.()->Unit){
    val state=rememberPullToRefreshState()
    PullToRefreshBox(isRefreshing=refreshing,onRefresh={if(enabled)onRefresh()},state=state,modifier=Modifier.fillMaxSize(),indicator={
        if(enabled&&(refreshing||state.distanceFraction>0f))Column(Modifier.align(Alignment.TopCenter).padding(top=8.dp).width(110.dp).clip(RoundedCornerShape(10.dp)).background(StakSurface).border(1.dp,Color.White.copy(alpha=.18f),RoundedCornerShape(10.dp)).padding(10.dp).testTag("library-refresh-indicator"),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Text(if(refreshing)"REFRESHING"else "PULL TO REFRESH",fontFamily=TextFont,fontSize=11.sp,color=StakText)
            if(refreshing)StakLoadingProgress()else StakProgress(state.distanceFraction.coerceIn(0f,1f),height=2)
        }
    },content=content)
}
