package app.stak.nativeapp.ui.screens
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.*
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import kotlinx.coroutines.launch
import app.stak.nativeapp.data.library.LibraryApprovals
import app.stak.nativeapp.data.library.ServerSelfTest
import app.stak.nativeapp.data.library.syncMessage
import app.stak.nativeapp.data.net.text
import app.stak.nativeapp.data.rules.serverEndpointInput
import app.stak.nativeapp.data.rules.WatcherConnection
import app.stak.nativeapp.data.rules.WatcherFailure
import app.stak.nativeapp.data.rules.watchRelative
import app.stak.nativeapp.data.rules.watchRuleError
import app.stak.nativeapp.data.rules.WatchRules
import app.stak.nativeapp.data.settings.summary
import app.stak.nativeapp.data.library.TorviaLibrary

/**
 * One STAK Server connection for everything the server does: series Auto-add and the
 * library organizer. The library endpoint and token are derived from this single pairing,
 * so there is no second place to configure and no half-connected state.
 */
@Composable fun TrackingSettings(onBack:()->Unit,onOpenOverview:()->Unit={}) {
    val revision by WatchRules.revision.collectAsState()
    val issue by WatchRules.issue.collectAsState()
    val scope=rememberCoroutineScope()
    val connection=remember(revision){WatchRules.store.read().connection}
    val paired=remember(revision){connection.enabled&&connection.url.isNotBlank()&&connection.token.isNotBlank()}
    val rules=remember(revision){WatchRules.store.read().rules}
    val statuses=remember(revision){WatchRules.store.read().statuses.associateBy{it.ruleId}}

    var url by remember{mutableStateOf(connection.url)}
    var token by remember{mutableStateOf("")}
    var code by remember{mutableStateOf("")}
    var editingPairing by remember(revision){mutableStateOf(!paired)}
    var pairBusy by remember{mutableStateOf(false)}
    var pairMessage by remember{mutableStateOf<String?>(null)}
    var summary by remember{mutableStateOf<WatchRules.ServerSummary?>(null)}
    var summaryBusy by remember{mutableStateOf(false)}
    var selfTest by remember{mutableStateOf<ServerSelfTest?>(null)}
    var torviaStatus by remember{mutableStateOf<app.stak.nativeapp.data.library.TorviaLibrary.Status?>(null)}
    var syncBusy by remember{mutableStateOf(false)}
    var syncMessage by remember{mutableStateOf<String?>(null)}
    var confirmDisconnect by remember{mutableStateOf(false)}

    suspend fun loadSummary(){
        if(!paired)return
        summaryBusy=true
        try{summary=WatchRules.summary()}catch(c:kotlinx.coroutines.CancellationException){throw c}catch(_:Exception){summary=null}finally{summaryBusy=false}
    }
    LaunchedEffect(paired){loadSummary()}
    LaunchedEffect(paired){if(paired)torviaStatus=app.stak.nativeapp.data.library.TorviaLibrary.status()}

    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp,12.dp,16.dp,120.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                IconButton(onClick=onBack){Icon(Lucide.ChevronRight,"Back",tint=StakText,modifier=Modifier.size(20.dp).graphicsLayer{rotationZ=180f})}
                StakPageHeader("STAK Server",modifier=Modifier.weight(1f))
                IconButton(onClick={scope.launch{summaryBusy=true;try{WatchRules.refresh()}catch(_:Exception){};summaryBusy=false;loadSummary()}},enabled=!summaryBusy&&paired){
                    Icon(Lucide.Refresh,"Refresh server status",tint=StakTextMuted,modifier=Modifier.size(20.dp))
                }
            }
            Text("One optional server for Auto-add and library organization. Both use this connection.",fontFamily=SpaceMonoFont,fontSize=11.sp,color=StakTextMuted)
        }

        // --- one connection -------------------------------------------------
        item {
            AutoSectionLabel(if(paired&&!editingPairing)"Connection" else "Connect STAK Server")
            if(paired&&!editingPairing) {
                ServerStatusCard(
                    url=connection.url,summary=summary,busy=summaryBusy,
                    onRefresh={scope.launch{loadSummary()}},
                    onSelfTest={scope.launch{summaryBusy=true
                        try{LibraryApprovals.selftest()?.let{selfTest=it}?:run{pairMessage="Connect the STAK Server first so library checks can run."}}
                        finally{summaryBusy=false}}},
                    onCheckNow={scope.launch{
                        summaryBusy=true;pairMessage=null
                        try{WatchRules.reconcileNow();pairMessage="Server check requested.";WatchRules.refresh();loadSummary()}
                        catch(c:kotlinx.coroutines.CancellationException){throw c}
                        catch(error:Exception){pairMessage=watchRuleError(error)}
                        finally{summaryBusy=false}
                    }}
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    StakButton("Change connection",{editingPairing=true;pairMessage=null;url=connection.url;token=""},compact=true)
                    StakButton("Disconnect",{confirmDisconnect=true},compact=true,variant=StakButtonVariant.Ghost)
                }
            } else {
                Text(if(paired)"Enter the new address and token. Saving re-pairs Auto-add and library organization together."
                    else "Run STAK Server on your Linux host, then paste its address and access token. Only cached releases are added automatically.",
                    fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=17.sp,color=StakTextMuted)
                Spacer(Modifier.height(6.dp))
                StakTextField(url,{url=it},"192.168.0.5 or http://192.168.0.5:8055",height=44)
                StakTextField(token,{token=it},"STAK_WATCHER_TOKEN",secret=true,keyboardType=androidx.compose.ui.text.input.KeyboardType.Password,height=44)
                Text("Find the token in the server's .env: docker compose exec stak-server printenv STAK_WATCHER_TOKEN",fontFamily=SpaceMonoFont,fontSize=9.sp,lineHeight=13.sp,color=StakTextMuted)
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.padding(top=6.dp)){
                    StakTextField(code,{code=it},"Or pairing code · ABCD-1234",height=44,modifier=Modifier.weight(1f))
                    StakButton(if(pairBusy)"Pairing…" else "Pair",{
                        scope.launch {
                            pairBusy=true;pairMessage=null
                            try{
                                WatchRules.pairWithCode(url,code)
                                val unified=LibraryApprovals.pairUnifiedWatcher(WatchRules.document().connection)
                                pairMessage=if(unified)"Paired by code · Auto-add and library organization connected." else "Paired by code · Auto-add connected."
                                code="";token="";editingPairing=false
                                loadSummary()
                            }
                            catch(c:kotlinx.coroutines.CancellationException){throw c}
                            catch(error:Exception){pairMessage=watchRuleError(error)}
                            finally{pairBusy=false}
                        }
                    },compact=true,enabled=!pairBusy&&code.isNotBlank()&&url.isNotBlank(),modifier=Modifier.testTag("server-pair"))
                }
                Text("Generate a code on the server: docker compose exec stak-server python -m server.admin pair",fontFamily=SpaceMonoFont,fontSize=9.sp,lineHeight=13.sp,color=StakTextMuted)
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.padding(top=6.dp)) {
                    StakButton(if(pairBusy)"Connecting…" else "Connect",{
                        scope.launch {
                            pairBusy=true;pairMessage=null
                            try {
                                val endpoint=serverEndpointInput(url)
                                if(endpoint.isBlank())throw WatcherFailure("Enter the STAK Server address.")
                                val probe=WatchRules.probe(WatcherConnection(endpoint,token))
                                WatchRules.saveConnection(endpoint,token)
                                val unified=LibraryApprovals.pairUnifiedWatcher(WatchRules.document().connection)
                                pairMessage=if(unified)"$probe · Auto-add and library organization connected." else "$probe · Auto-add connected. This server build does not report unified library support."
                                url=endpoint;token="";editingPairing=false
                                loadSummary()
                            }
                            catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                            catch (error: Exception) { pairMessage=watchRuleError(error) }
                            finally{pairBusy=false}
                        }
                    },enabled=!pairBusy,compact=true,modifier=Modifier.testTag("server-connect"))
                    if(paired)StakButton("Keep current",{editingPairing=false;url=connection.url;token="";pairMessage=null},
                        compact=true,variant=StakButtonVariant.Ghost)
                }
            }
            pairMessage?.let{Text(it,fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=16.sp,color=StakTextMuted,modifier=Modifier.padding(top=6.dp))}
            issue?.let{Text(it,fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=17.sp,color=Color(0xFFFFB86B),modifier=Modifier.padding(top=6.dp))}
        }

        // --- Jellyfin library (Torvia) -------------------------------------
        item {
            Text("Jellyfin library",fontFamily=SpaceMonoFont,fontSize=12.5.sp,color=StakText)
            val torvia=torviaStatus
            Text(
                when {
                    !paired -> "Connect the STAK Server first; the library sync uses the same Jellyfin server."
                    torvia!=null -> "Torvia ${torvia.version} is active. New downloads are tagged (${torvia.movieTag} / ${torvia.tvTag}) and synced into the STAK libraries automatically."
                    else -> "The Torvia plugin was not found on Jellyfin. Install it in Jellyfin → Plugins, then reload this page."
                },
                fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=18.sp,color=StakTextMuted
            )
            if(paired)Row(horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically){
                StakButton(if(syncBusy)"Syncing…"else "Sync Jellyfin library",{if(!syncBusy){syncBusy=true;scope.launch{try{val ok=app.stak.nativeapp.data.library.TorviaLibrary.sync();syncMessage=if(ok)"Sync started." else "Jellyfin refused the sync. Sign in as an administrator."}finally{syncBusy=false}}}},compact=true,enabled=!syncBusy)
                syncMessage?.let{Text(it,fontFamily=SpaceMonoFont,fontSize=10.5.sp,lineHeight=16.sp,color=StakTextMuted)}
            }
        }

        item {
            Column(verticalArrangement=Arrangement.spacedBy(10.dp)){
                AutoSectionLabel("Your series")
                Text(if(rules.isEmpty())"No followed series yet. Open a series and choose Auto-add."
                    else "${rules.size} followed series · ${statuses.size} with server status",
                    fontFamily=SpaceMonoFont,fontSize=11.5.sp,lineHeight=20.sp,color=StakTextMuted)
                StakButton("Open Auto-add",onOpenOverview,compact=true,icon=Lucide.Radio)
                Text("Quality profiles",fontFamily=SpaceMonoFont,fontSize=12.5.sp,color=StakText)
                Text("Profiles are managed in Settings → Quality profiles. New follows start from the default profile; existing rules keep their own settings.",fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=18.sp,color=StakTextMuted)
            }
        }
    }
    selfTest?.let{result->ServerSelfTestDialog(result){selfTest=null}}
    if(confirmDisconnect)GlassAlertDialog(
        onDismissRequest={confirmDisconnect=false},
        title={Text("Disconnect STAK Server?")},
        text={Text("Auto-add and library organization stop using this server. Rules, approvals and TorBox content are kept and can be reconnected later.")},
        confirmButton={StakButton("Disconnect",{confirmDisconnect=false;LibraryApprovals.disconnect();pairMessage=null;summary=null;url="";token="";editingPairing=true},variant=StakButtonVariant.Destructive)},
        dismissButton={StakButton("Cancel",{confirmDisconnect=false},variant=StakButtonVariant.Ghost)}
    )
}

@Composable private fun ServerStatusCard(url:String,summary:WatchRules.ServerSummary?,busy:Boolean,onRefresh:()->Unit,onSelfTest:()->Unit,onCheckNow:()->Unit){
    val connected=summary!=null&&summary.healthy
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).border(1.dp,Color.White.copy(alpha=.08f),RoundedCornerShape(12.dp)).background(Color.White.copy(alpha=.025f)).padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Box(Modifier.size(6.dp).background(if(connected)StakSuccess else if(summary==null)StakTextMuted else StakAccent,RoundedCornerShape(3.dp)))
            Text(if(busy)"Checking server…" else if(summary==null)"Not checked yet" else if(summary.healthy)"Connected" else "Server refused the check",
                fontFamily=SpaceMonoFont,fontWeight=FontWeight.SemiBold,fontSize=11.5.sp,color=StakText)
            Spacer(Modifier.weight(1f))
            summary?.let{Text("v${it.version}",fontFamily=SpaceMonoFont,fontSize=10.sp,color=StakTextMuted)}
        }
        Text(url,fontFamily=SpaceMonoFont,fontSize=10.sp,lineHeight=14.sp,color=StakTextMuted)
        summary?.let{value->
            Text("${value.rules} rules · ${value.episodes} tracked · worker ${value.worker.ifBlank{"unknown"}}${if(value.layout.isBlank())"" else " · ${value.layout}"}",
                fontFamily=SpaceMonoFont,fontSize=11.sp,lineHeight=17.sp,color=StakTextSoft)
            val used=value.storageUsed;val limit=value.storageLimit
            if(used!=null&&limit!=null&&limit>0){
                val percent=(used*100/limit).coerceIn(0,100)
                Text("TorBox storage ${libraryBytes(used)} / ${libraryBytes(limit)} · $percent%",fontFamily=SpaceMonoFont,fontSize=9.sp,color=if(percent>=90)StakAccent else StakTextMuted)
            }else if(value.quotaUnavailable)Text("TorBox storage quota unavailable",fontFamily=SpaceMonoFont,fontSize=9.sp,color=StakTextMuted)
            Text("Checked ${watchRelative(value.checkedAt,System.currentTimeMillis())}",fontFamily=SpaceMonoFont,fontSize=9.sp,color=StakTextMuted)
        }
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.padding(top=4.dp)){
            StakButton("Refresh",onRefresh,compact=true,enabled=!busy)
            StakButton("Self-test",onSelfTest,compact=true,variant=StakButtonVariant.Ghost,enabled=!busy)
            StakButton("Check now",onCheckNow,compact=true,variant=StakButtonVariant.Ghost,enabled=!busy)
        }
    }
}

@Composable private fun AutoSectionLabel(label:String)=Text(label,fontFamily=SpaceMonoFont,fontSize=10.sp,lineHeight=14.sp,color=StakTextMuted)
