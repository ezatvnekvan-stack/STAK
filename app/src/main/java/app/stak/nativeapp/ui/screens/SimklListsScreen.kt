package app.stak.nativeapp.ui.screens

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.simkl.SimklListSummary
import app.stak.nativeapp.data.simkl.SimklListItem
import app.stak.nativeapp.data.simkl.SimklPlan
import app.stak.nativeapp.data.simkl.SimklRepository
import app.stak.nativeapp.ui.components.GlassAlertDialog
import app.stak.nativeapp.ui.components.StakButton
import app.stak.nativeapp.ui.components.StakButtonVariant
import app.stak.nativeapp.ui.components.StakPageHeader
import app.stak.nativeapp.ui.components.StakTextField
import app.stak.nativeapp.ui.theme.DisplayFont
import app.stak.nativeapp.ui.theme.Lucide
import app.stak.nativeapp.ui.theme.StakSurface
import app.stak.nativeapp.ui.theme.StakText
import app.stak.nativeapp.ui.theme.StakTextMuted
import app.stak.nativeapp.ui.theme.TextFont
import kotlinx.coroutines.launch

@Composable
fun SimklListsScreen(repository: SimklRepository, onBack: () -> Unit, onOpenTitle: (MediaItem) -> Unit) {
    val state by repository.state.collectAsState()
    val lists by repository.lists.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val plan = state.profile?.plan ?: SimklPlan.FREE
    var selected by remember { mutableStateOf<SimklListSummary?>(null) }
    var listItems by remember { mutableStateOf<List<SimklListItem>>(emptyList()) }
    var itemsLoading by remember { mutableStateOf(false) }
    var createOpen by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newType by remember { mutableStateOf("movies") }
    var newPrivacy by remember { mutableStateOf("public") }
    var confirmDelete by remember { mutableStateOf<SimklListSummary?>(null) }
    var removeTarget by remember { mutableStateOf<SimklListItem?>(null) }

    LaunchedEffect(state.connected, plan) {
        if (state.connected && plan.supportsCustomLists) repository.refreshLists()
    }
    LaunchedEffect(selected?.listId) {
        val list = selected ?: return@LaunchedEffect
        itemsLoading = true
        try {
            repository.loadListItems(list.listId)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
        } finally {
            itemsLoading = false
        }
    }
    LaunchedEffect(selected?.listId) {
        val list = selected ?: return@LaunchedEffect
        repository.listItems(list.listId).collect { listItems = it }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 120.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { if (selected != null) selected = null else onBack() }) {
                    Icon(Lucide.ChevronRight, "Back", tint = StakText, modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = 180f })
                }
                StakPageHeader(selected?.name ?: "Simkl lists", modifier = Modifier.weight(1f))
                if (selected == null && state.connected && plan.supportsCustomLists) {
                    IconButton(onClick = { repository.refreshLists() }) {
                        Icon(Lucide.Refresh, "Refresh lists", tint = StakTextMuted, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
        if (!state.connected) {
            item { StakState("Connect Simkl first", "Custom lists are stored in your Simkl account. Connect it in Settings → Simkl.", "Open Simkl settings", { onBack() }) }
        } else if (!plan.supportsCustomLists) {
            item { StakState("Simkl PRO or VIP required", "Creating and editing custom lists and favourites is a Simkl PRO/VIP feature. Your watchlist and history still work on the free plan.") }
        } else if (selected == null) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    StakButton("New list", { createOpen = true; newName = "" }, compact = true)
                    Text("${lists.size} list${if (lists.size == 1) "" else "s"}", fontFamily = TextFont, fontSize = 10.5.sp, color = StakTextMuted)
                }
            }
            if (lists.isEmpty()) {
                item { StakState("No custom lists yet", "Create a list on Simkl or here, then add titles from any Details page.") }
            }
            items(lists.size, key = { "list-${lists[it].listId}" }) { index ->
                val list = lists[index]
                StakRow(
                    poster = null,
                    title = list.name,
                    meta = listOfNotNull(
                        mediaTypeLabel(list.mediaType),
                        "${list.itemCount} item${if (list.itemCount == 1) "" else "s"}",
                        list.privacy,
                    ),
                    onClick = { selected = list; listItems = emptyList() },
                    onLongClick = { confirmDelete = list },
                )
            }
            item { Text("Long-press a list to delete it. Open a list and long-press a title to remove it.", fontFamily = TextFont, fontSize = 10.sp, color = StakTextMuted) }
        } else {
            val list = selected!!
            item {
                Text(
                    listOfNotNull(mediaTypeLabel(list.mediaType), "${list.itemCount} item${if (list.itemCount == 1) "" else "s"}", list.privacy).joinToString(" · "),
                    fontFamily = TextFont, fontSize = 10.5.sp, color = StakTextMuted,
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StakButton("Delete list", { confirmDelete = list }, compact = true, variant = StakButtonVariant.Destructive)
                }
                if (itemsLoading) Text("Loading list…", fontFamily = TextFont, fontSize = 10.5.sp, color = StakTextMuted)
            }
            if (!itemsLoading && listItems.isEmpty()) {
                item { StakState("Empty list", "Add titles from a Details page with the Add to list action.") }
            }
            items(listItems.size, key = { "item-${listItems[it].listId}-${listItems[it].simklId}" }) { index ->
                val entry = listItems[index]
                val media = MediaItem(
                    id = "simkl:${entry.simklId}",
                    type = if (entry.mediaType == "tv" || entry.mediaType == "anime") "series" else "movie",
                    name = entry.title,
                    year = entry.year?.toString(),
                    poster = entry.posterUrl,
                    background = entry.posterUrl,
                )
                StakRow(
                    poster = entry.posterUrl,
                    title = entry.title,
                    meta = listOfNotNull(entry.year?.toString()),
                    onClick = { onOpenTitle(media) },
                    onLongClick = { removeTarget = entry },
                )
            }
        }
    }

    if (createOpen) {
        GlassAlertDialog(
            onDismissRequest = { createOpen = false }, containerColor = StakSurface,
            title = { Text("New Simkl list") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    StakTextField(newName.take(80), { newName = it.take(80) }, "List name", height = 44)
                    Text("Media type (fixed once created)", fontFamily = TextFont, fontSize = 10.5.sp, color = StakTextMuted)
                    StakSegments(listOf("movies" to "MOVIES", "tv" to "TV", "anime" to "ANIME"), newType, { newType = it }, Modifier.fillMaxWidth())
                    Text("Privacy", fontFamily = TextFont, fontSize = 10.5.sp, color = StakTextMuted)
                    StakSegments(listOf("public" to "PUBLIC", "unlisted" to "UNLISTED", "private" to "PRIVATE"), newPrivacy, { newPrivacy = it }, Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                StakButton("Create", {
                    val name = newName.trim()
                    if (name.isNotEmpty()) {
                        createOpen = false
                        scope.launch { repository.createList(name, newType, newPrivacy) }
                    }
                }, compact = true, enabled = newName.isNotBlank())
            },
            dismissButton = { StakButton("Cancel", { createOpen = false }, compact = true) },
        )
    }
    confirmDelete?.let { list ->
        GlassAlertDialog(
            onDismissRequest = { confirmDelete = null }, containerColor = StakSurface,
            title = { Text("Delete list?") },
            text = { Text("${list.name} and its ${list.itemCount} item${if (list.itemCount == 1) "" else "s"} will be removed from Simkl. Watch history is not affected.", fontFamily = TextFont, fontSize = 12.sp, lineHeight = 19.sp) },
            confirmButton = {
                StakButton("Delete list", {
                    confirmDelete = null
                    if (selected?.listId == list.listId) selected = null
                    scope.launch { repository.deleteList(list.listId) }
                }, compact = true, variant = StakButtonVariant.Destructive)
            },
            dismissButton = { StakButton("Cancel", { confirmDelete = null }, compact = true) },
        )
    }
    removeTarget?.let { entry ->
        GlassAlertDialog(
            onDismissRequest = { removeTarget = null }, containerColor = StakSurface,
            title = { Text("Remove from list?") },
            text = { Text("${entry.title} is removed from ${selected?.name.orEmpty()}. It stays in your Simkl library.", fontFamily = TextFont, fontSize = 12.sp, lineHeight = 19.sp) },
            confirmButton = {
                StakButton("Remove", {
                    val list = selected
                    removeTarget = null
                    if (list != null) scope.launch { repository.removeFromList(list.listId, entry.simklId, list.mediaType ?: entry.mediaType) }
                }, compact = true, variant = StakButtonVariant.Destructive)
            },
            dismissButton = { StakButton("Cancel", { removeTarget = null }, compact = true) },
        )
    }
}

private fun mediaTypeLabel(type: String?): String? = when (type) {
    "movies" -> "Movies"
    "tv" -> "TV"
    "anime" -> "Anime"
    else -> type
}
