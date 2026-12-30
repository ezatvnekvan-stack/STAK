package app.stak.nativeapp.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.simkl.BackfillPlan
import app.stak.nativeapp.data.simkl.SimklPlan
import app.stak.nativeapp.data.simkl.SimklRepository
import app.stak.nativeapp.data.simkl.SimklRuntime
import app.stak.nativeapp.data.simkl.SimklState
import app.stak.nativeapp.ui.components.GlassAlertDialog
import app.stak.nativeapp.ui.components.StakButton
import app.stak.nativeapp.ui.components.StakPageHeader
import app.stak.nativeapp.ui.theme.DisplayFont
import app.stak.nativeapp.ui.theme.Lucide
import app.stak.nativeapp.ui.theme.StakSurface
import app.stak.nativeapp.ui.theme.StakText
import app.stak.nativeapp.ui.theme.StakTextMuted
import app.stak.nativeapp.ui.theme.StakTextSoft
import app.stak.nativeapp.ui.theme.TextFont
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@Composable
fun SimklSettingsSection(onBack: () -> Unit, onOpenLists: () -> Unit = {}) {
    val context = LocalContext.current
    val repository = remember { SimklRuntime.get(context) }
    val state by repository.state.collectAsState()
    val profile by repository.profile.collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var confirmDisconnect by remember { mutableStateOf(false) }
    var backfillPlan by remember { mutableStateOf<BackfillPlan?>(null) }
    var backfillResult by remember { mutableStateOf<String?>(null) }
    var previewBusy by remember { mutableStateOf(false) }
    var showUpgrade by remember { mutableStateOf(false) }
    val plan = profile?.plan ?: state.profile?.plan ?: SimklPlan.FREE

    fun openUrl(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Lucide.ChevronRight, "Back", tint = StakText, modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = 180f })
                }
                StakPageHeader("Simkl", modifier = Modifier.weight(1f))
                if (state.connected) {
                    IconButton(onClick = { repository.syncNow() }, enabled = !state.syncing) {
                        Icon(Lucide.Refresh, "Sync Simkl now", tint = StakTextMuted, modifier = Modifier.size(20.dp))
                    }
                }
            }
            Text(
                "Simkl keeps your watch history, watchlist, ratings and lists together across every connected Jellyfin server. The Jellyfin library and playback stay local.",
                fontFamily = TextFont, fontSize = 11.sp, lineHeight = 17.sp, color = StakTextMuted,
            )
        }

        state.syncError?.let { message ->
            item {
                Column(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    Text(message, fontFamily = TextFont, fontSize = 11.5.sp, lineHeight = 17.sp, color = StakTextSoft)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (state.pendingWrites > 0) StakButton("Retry pending", { repository.retryFailedWrites() }, compact = true)
                        StakButton("Sync now", { repository.syncNow() }, compact = true, enabled = state.connected && !state.syncing)
                        StakButton("Dismiss", { repository.clearMessage() }, compact = true, variant = app.stak.nativeapp.ui.components.StakButtonVariant.Ghost)
                    }
                }
            }
        }

        if (!state.configured) {
            item {
                Text("Simkl is not configured in this build. Add SIMKL_CLIENT_ID to local.properties or the environment and rebuild.", fontFamily = TextFont, fontSize = 11.5.sp, lineHeight = 18.sp, color = StakTextMuted)
            }
        } else if ((!state.connected || state.needsReauth) && state.connecting == null) {
            item {
                StakGroupHeader(if (state.needsReauth) "Reconnect" else "Connect")
                Text(
                    if (state.needsReauth) "Your Simkl sign-in expired or lost permission. Reconnect to resume syncing; cached history stays readable."
                    else "Sign in once on simkl.com. The app asks Simkl for a short code and never sees your password.",
                    fontFamily = TextFont, fontSize = 11.sp, lineHeight = 17.sp, color = StakTextMuted,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StakButton(if (state.needsReauth) "Reconnect Simkl" else "Connect Simkl", { repository.connect() }, compact = true)
                    if (state.needsReauth) StakButton("Disconnect", { confirmDisconnect = true }, compact = true, variant = app.stak.nativeapp.ui.components.StakButtonVariant.Ghost)
                }
            }
        }

        state.connecting?.let { connecting ->
            item {
                StakGroupHeader("Approve on Simkl")
                Text("Open the Simkl approval page or enter this code at simkl.com/pin:", fontFamily = TextFont, fontSize = 11.5.sp, lineHeight = 18.sp, color = StakTextMuted)
                Spacer(Modifier.height(8.dp))
                Text(connecting.code, fontFamily = DisplayFont, fontWeight = FontWeight.Black, fontSize = 30.sp, color = StakText)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StakButton("Open Simkl", { openUrl(connecting.completeUri) }, compact = true)
                    StakButton("Copy code", { clipboard.setText(AnnotatedString(connecting.code)) }, compact = true)
                    StakButton("Cancel", { repository.cancelConnect() }, compact = true, variant = app.stak.nativeapp.ui.components.StakButtonVariant.Ghost)
                }
                Spacer(Modifier.height(8.dp))
                Text("Waiting for approval… The code is valid for about 15 minutes.", fontFamily = TextFont, fontSize = 10.sp, color = StakTextMuted)
            }
        }

        if (state.connected && !state.needsReauth) {
            item {
                StakGroupHeader("Account")
                val name = profile?.name ?: state.profile?.name ?: "Simkl account"
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(name, fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = StakText)
                        Text(
                            "${planLabel(plan)} · ${state.profile?.timezone ?: profile?.timezone ?: "UTC"}",
                            fontFamily = TextFont, fontSize = 10.5.sp, color = StakTextMuted,
                        )
                        Text(syncLabel(state), fontFamily = TextFont, fontSize = 10.5.sp, color = StakTextMuted)
                        if (state.pendingWrites > 0) Text("${state.pendingWrites} pending change${if (state.pendingWrites == 1) "" else "s"}", fontFamily = TextFont, fontSize = 10.5.sp, color = StakTextSoft)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StakButton(if (state.syncing) "Syncing…" else "Sync now", { repository.syncNow() }, compact = true, enabled = !state.syncing)
                    if (state.pendingWrites > 0) StakButton("Retry pending", { repository.retryFailedWrites() }, compact = true)
                    StakButton("Disconnect", { confirmDisconnect = true }, compact = true, variant = app.stak.nativeapp.ui.components.StakButtonVariant.Destructive)
                }
            }

            item {
                StakGroupHeader("Tracking")
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Track rewatches", fontFamily = TextFont, fontSize = 12.5.sp, color = StakText)
                        Text(
                            if (plan.supportsRewatch) "Logs repeat viewings as separate sessions. Off unless you start a rewatch explicitly."
                            else "Rewatch tracking requires Simkl PRO or VIP.",
                            fontFamily = TextFont, fontSize = 10.5.sp, lineHeight = 15.sp, color = StakTextMuted,
                        )
                    }
                    Switch(
                        checked = state.rewatchEnabled && plan.supportsRewatch,
                        onCheckedChange = { enabled ->
                            if (enabled && !plan.supportsRewatch) showUpgrade = true else repository.setRewatchEnabled(enabled)
                        },
                    )
                }
            }

            item {
                StakGroupHeader("Import")
                Text(
                    "Recent Jellyfin plays are synced automatically, including plays made while the app was closed. Use this for the full older watch history: only titles Jellyfin marks as played and Simkl does not know yet are sent; existing Simkl dates are never overwritten.",
                    fontFamily = TextFont, fontSize = 11.sp, lineHeight = 17.sp, color = StakTextMuted,
                )
                Spacer(Modifier.height(8.dp))
                StakButton(if (previewBusy) "Reading Jellyfin history…" else "Import full Jellyfin history", {
                    if (!previewBusy) {
                        if (!app.stak.nativeapp.data.NativeRuntime.settings.jellyfinConnected) {
                            backfillResult = "Connect Jellyfin first to import its watch history."
                            return@StakButton
                        }
                        previewBusy = true
                        scope.launch {
                            try {
                                backfillPlan = repository.previewBackfill()
                            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                backfillResult = error.message ?: "Could not read the Jellyfin history."
                            } finally {
                                previewBusy = false
                            }
                        }
                    }
                }, compact = true, enabled = !previewBusy && !state.backfillBusy)
                state.backfillSummary?.let { summary ->
                    Spacer(Modifier.height(6.dp))
                    Text(summary, fontFamily = TextFont, fontSize = 10.5.sp, lineHeight = 16.sp, color = StakTextMuted)
                }
                backfillResult?.let { message ->
                    Spacer(Modifier.height(6.dp))
                    Text(message, fontFamily = TextFont, fontSize = 10.5.sp, lineHeight = 16.sp, color = StakTextMuted)
                }
            }

            item {
                StakGroupHeader("Lists")
                if (plan.supportsCustomLists) {
                    Text("Create and edit Simkl custom lists and favourites from the app.", fontFamily = TextFont, fontSize = 11.sp, color = StakTextMuted)
                    Spacer(Modifier.height(8.dp))
                    StakButton("Open Simkl lists", onOpenLists, compact = true)
                } else {
                    Text("Custom lists and favourites are a Simkl PRO/VIP feature.", fontFamily = TextFont, fontSize = 11.sp, lineHeight = 17.sp, color = StakTextMuted)
                    Spacer(Modifier.height(8.dp))
                    StakButton("See Simkl PRO/VIP", { showUpgrade = true }, compact = true)
                }
            }
        }
    }

    if (confirmDisconnect) {
        GlassAlertDialog(
            onDismissRequest = { confirmDisconnect = false },
            containerColor = StakSurface,
            title = { Text("Disconnect Simkl?") },
            text = {
                Text("The app forgets its Simkl sign-in and local Simkl cache. Your Simkl account keeps its history, lists and ratings. Pending changes not yet sent are lost. The app then falls back to its local watchlist and Jellyfin tracking until you reconnect.", fontFamily = TextFont, fontSize = 12.sp, lineHeight = 19.sp)
            },
            confirmButton = { StakButton("Disconnect", { confirmDisconnect = false; repository.disconnect() }, compact = true, variant = app.stak.nativeapp.ui.components.StakButtonVariant.Destructive) },
            dismissButton = { StakButton("Cancel", { confirmDisconnect = false }, compact = true) },
        )
    }

    if (showUpgrade) {
        GlassAlertDialog(
            onDismissRequest = { showUpgrade = false },
            containerColor = StakSurface,
            title = { Text("Simkl PRO or VIP") },
            text = { Text("Rewatch tracking, custom lists and favourites require Simkl PRO or VIP. All-time stats, watch history, ratings and the watchlist are free.", fontFamily = TextFont, fontSize = 12.sp, lineHeight = 19.sp) },
            confirmButton = { StakButton("Open simkl.com/vip", { showUpgrade = false; openUrl("https://simkl.com/vip/") }, compact = true) },
            dismissButton = { StakButton("Not now", { showUpgrade = false }, compact = true) },
        )
    }

    backfillPlan?.let { plan ->
        GlassAlertDialog(
            onDismissRequest = { if (!state.backfillBusy) backfillPlan = null },
            containerColor = StakSurface,
            title = { Text("Import Jellyfin history?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (plan.isEmpty) {
                        Text("Everything in Jellyfin is already tracked on Simkl. Nothing to import.", fontFamily = TextFont, fontSize = 12.sp, lineHeight = 19.sp)
                    } else {
                        Text("${plan.movies.size} movie${if (plan.movies.size == 1) "" else "s"} and ${plan.episodes.size} episode${if (plan.episodes.size == 1) "" else "s"} will be marked watched on Simkl with their Jellyfin dates.", fontFamily = TextFont, fontSize = 12.sp, lineHeight = 19.sp)
                        if (plan.skippedExistingMovies + plan.skippedExistingEpisodes > 0) Text("${plan.skippedExistingMovies + plan.skippedExistingEpisodes} already tracked titles will be left untouched.", fontFamily = TextFont, fontSize = 11.sp, lineHeight = 17.sp, color = StakTextMuted)
                        if (plan.unmatched.isNotEmpty()) Text("${plan.unmatched.size} series could not be matched to episodes and will be skipped.", fontFamily = TextFont, fontSize = 11.sp, lineHeight = 17.sp, color = StakTextMuted)
                        if (plan.localWatchlist.isNotEmpty()) Text("${plan.localWatchlist.size} local watchlist titles will be added to Plan to Watch.", fontFamily = TextFont, fontSize = 11.sp, lineHeight = 17.sp, color = StakTextMuted)
                        val sample = plan.movies.take(4).map { it.media.name } + plan.episodes.take(4).map { "${it.show.name} S${it.season}E${it.episode}" }
                        if (sample.isNotEmpty()) Text("Includes: " + sample.joinToString(", "), fontFamily = TextFont, fontSize = 10.5.sp, lineHeight = 16.sp, color = StakTextMuted)
                    }
                    if (state.backfillBusy) Text("Importing…", fontFamily = TextFont, fontSize = 11.sp, color = StakTextSoft)
                }
            },
            confirmButton = {
                if (!plan.isEmpty) StakButton(if (state.backfillBusy) "Importing…" else "Import", {
                    if (!state.backfillBusy) {
                        scope.launch {
                            try {
                                val outcome = repository.runBackfill(plan)
                                backfillResult = "Imported ${outcome.history.moviesAdded} movies and ${outcome.history.episodesAdded} episodes" +
                                    (outcome.history.notFound.size + outcome.watchlist.notFound.size).let { if (it > 0) "; $it could not be matched" else "" } +
                                    (outcome.history.error?.let { "; $it" } ?: "")
                                backfillPlan = null
                            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                backfillResult = error.message ?: "The import failed."
                                backfillPlan = null
                            }
                        }
                    }
                }, compact = true, enabled = !state.backfillBusy)
            },
            dismissButton = { StakButton(if (plan.isEmpty) "Close" else "Cancel", { backfillPlan = null }, compact = true, enabled = !state.backfillBusy) },
        )
    }
}

private fun planLabel(plan: SimklPlan): String = when (plan) {
    SimklPlan.FREE -> "Simkl Free"
    SimklPlan.PRO -> "Simkl PRO"
    SimklPlan.VIP -> "Simkl VIP"
}

private fun syncLabel(state: SimklState): String {
    if (state.syncing) return "Syncing with Simkl…"
    if (state.lastSyncedAt <= 0) return "Not synced yet"
    val formatted = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(state.lastSyncedAt))
    return "Last synced $formatted"
}
