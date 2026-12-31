@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.animation.ExperimentalSharedTransitionApi::class)
package app.stak.nativeapp.ui.screens

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.catalog.DiscoveryOption
import app.stak.nativeapp.data.catalog.PublicTraktList
import app.stak.nativeapp.data.catalog.SelectedService
import app.stak.nativeapp.data.catalog.featuredServices
import app.stak.nativeapp.data.catalog.serviceChoices
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import coil.compose.AsyncImage

@Composable
internal fun DiscoverSectionTitle(title: String, onMore: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            title.uppercase(), fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold,
            fontSize = 13.sp, lineHeight = 19.sp, letterSpacing = .3.sp, color = StakText,
            modifier = Modifier.weight(1f),
        )
        if (onMore != null) StakIconButton(onMore) {
            Icon(Lucide.ChevronRight, "Browse $title", tint = StakTextMuted, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
internal fun DiscoverHome(
    explore: DiscoverExploreViewModel,
    deck: DiscoverDeck,
    lists: ListsState,
    previews: Map<Long, List<MediaItem>>,
    onOpenTitle: (MediaItem, String) -> Unit,
    onOpenService: (DiscoveryOption) -> Unit,
    onBrowse: () -> Unit,
    onCollections: () -> Unit,
    onList: (PublicTraktList) -> Unit,
    onSave: (PublicTraktList) -> Unit,
    previewList: suspend (PublicTraktList) -> Unit,
    onRetryDeck: () -> Unit,
    onRetryLists: () -> Unit,
    shared: SharedTransitionScope?,
    animated: AnimatedVisibilityScope?,
    watchIds: Set<String>,
) {
    val providers by explore.services.collectAsState()
    val loading by explore.servicesLoading.collectAsState()
    val error by explore.servicesError.collectAsState()
    val selected by explore.yourServices.collectAsState()
    val editing by explore.editingServices.collectAsState()
    val shelf by explore.newOnServices.collectAsState()
    val region by explore.region.collectAsState()
    val regions by explore.regions.collectAsState()
    var serviceSheet by remember { mutableStateOf<String?>(null) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = rememberLazyListState(),
            modifier = Modifier.fillMaxSize().testTag("discover-explore"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(26.dp),
        ) {
            item(key = "services") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                if (selected.isEmpty()) "STREAMING SERVICES" else "YOUR SERVICES",
                                fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp, lineHeight = 19.sp, letterSpacing = .3.sp, color = StakText,
                            )
                            if (selected.isEmpty()) Text(
                                "Tap a service to browse · + pins your services.",
                                fontFamily = TextFont, fontSize = 10.5.sp, color = StakTextMuted,
                            )
                        }
                        if (selected.isNotEmpty()) Text(
                            if (editing) "DONE" else "EDIT",
                            fontFamily = TextFont, fontSize = 9.sp, letterSpacing = .8.sp, color = StakTextMuted,
                            modifier = Modifier.heightIn(min = 40.dp)
                                .clickable(role = Role.Button) { explore.setEditingServices(!editing) }
                                .padding(horizontal = 6.dp, vertical = 12.dp),
                        )
                        Text(
                            "ALL ›",
                            fontFamily = TextFont, fontSize = 9.sp, letterSpacing = .8.sp, color = StakTextMuted,
                            modifier = Modifier.heightIn(min = 40.dp)
                                .clickable(role = Role.Button) { serviceSheet = "browse" }
                                .semantics { contentDescription = "All services" }
                                .padding(start = 6.dp, end = 2.dp, top = 12.dp, bottom = 12.dp),
                        )
                    }
                    if (loading && providers.isEmpty() && selected.isEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            repeat(4) { ShimmerBox(Modifier.width(84.dp).height(84.dp), 12) }
                        }
                    } else {
                        val tiles = if (selected.isNotEmpty()) {
                            selected.map { service ->
                                val logo = providers.firstOrNull { option ->
                                    service.providerIds.split('|').any { it == option.id }
                                }?.logo
                                Triple(service.providerIds, service.name, logo)
                            }
                        } else {
                            featuredServices(providers).take(8).map { Triple(it.id, it.name, it.logo) }
                        }
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth().testTag("your-services"),
                        ) {
                            items(tiles, key = { it.first }) { (ids, name, logo) ->
                                val pinned = selected.isNotEmpty()
                                ServiceLogoTile(
                                    name = name,
                                    logo = logo,
                                    editing = pinned && editing,
                                    onOpen = {
                                        if (!pinned || !editing) onOpenService(DiscoveryOption(ids, name, logo))
                                    },
                                    onRemove = { if (pinned) explore.removeService(ids) },
                                )
                            }
                            item(key = "add-service") { AddServiceTile { serviceSheet = "multi" } }
                        }
                    }
                    if (error != null && !loading && (providers.isEmpty() || selected.isNotEmpty())) {
                        InlineRetry("Streaming services could not be loaded.", "Retry services") { explore.refreshServices() }
                    }
                }
            }
            if (selected.isNotEmpty() && (shelf.loading || shelf.items.isNotEmpty() || shelf.error != null)) {
                item(key = "new-on-services") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        DiscoverSectionTitle("New on your services")
                        when {
                            shelf.items.isNotEmpty() -> LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(shelf.items, key = { "${it.type}:${it.mediaKey}" }) { media ->
                                    val key = "discover-new-${media.mediaKey}"
                                    StakPosterTile(
                                        poster = media.poster,
                                        title = media.name,
                                        meta = listOfNotNull(
                                            media.year?.takeIf { it.isNotBlank() },
                                            if (media.isSeries) "Series" else "Movie",
                                        ).joinToString(" · "),
                                        watched = media.mediaKey in watchIds,
                                        progress = 0f,
                                        onClick = { onOpenTitle(media, key) },
                                        artworkModifier = Modifier.stakSharedElement(shared, animated, key),
                                        modifier = stakItemMotion().width(116.dp),
                                    )
                                }
                            }
                            shelf.loading -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                repeat(3) { ShimmerBox(Modifier.weight(1f).aspectRatio(2f / 3f), corner = 3) }
                            }
                            else -> InlineRetry(shelf.error.orEmpty()) { explore.reloadNewOnServices() }
                        }
                    }
                }
            }
            item(key = "trending") {
                DiscoverRail(
                    "Trending now",
                    deck.shelves.firstOrNull { it.id == "trending" } ?: DiscoverShelf("trending"),
                    onOpenTitle, { onBrowse() }, onRetryDeck, shared, animated, watchIds,
                )
            }
            item(key = "hidden") {
                DiscoverRail(
                    "Worth discovering",
                    deck.shelves.firstOrNull { it.id == "hidden" } ?: DiscoverShelf("hidden"),
                    onOpenTitle, { onBrowse() }, onRetryDeck, shared, animated, watchIds,
                )
            }
            item(key = "collections") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    DiscoverSectionTitle("Browse collections", onMore = onCollections)
                    val available = lists.lists.take(4)
                    if (available.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(available, key = { it.id }) { list ->
                            LaunchedEffect(list.id) { previewList(list) }
                            Box(Modifier.width(264.dp)) {
                                PublicListCard(
                                    list, previews[list.id].orEmpty(),
                                    lists.saved.any { it.id == list.id },
                                    { onList(list) }, { onSave(list) },
                                )
                            }
                        }
                    } else if (lists.loading) {
                        ShimmerBox(Modifier.fillMaxWidth().height(160.dp), 12)
                    } else if (lists.error != null) {
                        InlineRetry(lists.error, onClick = onRetryLists)
                    }
                    StakButton("Browse all lists", onCollections, compact = true, variant = StakButtonVariant.Ghost, icon = Lucide.ChevronRight)
                }
            }
            item(key = "browse-all") {
                StakButton("Browse all titles", onBrowse, Modifier.fillMaxWidth(), icon = Lucide.ChevronRight)
            }
        }

        serviceSheet?.let { mode ->
            StreamingServicesSheet(
                providers = providers,
                mode = mode,
                selected = selected,
                loading = loading,
                error = error,
                region = regions.firstOrNull { it.id == region }?.name ?: region,
                onToggle = explore::toggleService,
                onOpen = onOpenService,
                onRetry = explore::refreshServices,
                onDismiss = { serviceSheet = null },
            )
        }
    }
}

@Composable
private fun ServiceLogoTile(
    name: String,
    logo: String?,
    editing: Boolean,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
) {
    val press = rememberPressMotion()
    val shape = RoundedCornerShape(12.dp)
    Box(Modifier.width(84.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(1f).clip(shape).background(StakSurface2)
                    .border(1.dp, StakBorderSoft, shape)
                    .then(if (editing) Modifier else Modifier.pressMotion(press))
                    .clickable(
                        interactionSource = press.source,
                        indication = LocalIndication.current,
                        role = Role.Button,
                        onClick = onOpen,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (!logo.isNullOrBlank()) {
                    AsyncImage(logo, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Text(
                        name.trim().take(2).uppercase(),
                        fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold,
                        fontSize = 22.sp, color = StakTextSoft, maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                name, fontFamily = TextFont, fontSize = 9.5.sp, color = StakText,
                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
            )
        }
        if (editing) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(4.dp).size(24.dp).clip(CircleShape).background(StakSurface)
                    .clickable(role = Role.Button, onClick = onRemove)
                    .semantics { contentDescription = "Remove $name" },
                contentAlignment = Alignment.Center,
            ) { Text("×", fontFamily = TextFont, fontSize = 13.sp, color = StakAccent) }
        }
    }
}

@Composable
private fun AddServiceTile(onClick: () -> Unit) {
    val press = rememberPressMotion()
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier.width(84.dp).aspectRatio(1f).clip(shape)
            .border(1.dp, StakBorderSoft, shape)
            .pressMotion(press)
            .clickable(
                interactionSource = press.source,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("+", fontFamily = TextFont, fontSize = 22.sp, lineHeight = 24.sp, color = StakTextSoft)
        Spacer(Modifier.height(2.dp))
        Text("ADD", fontFamily = TextFont, fontSize = 8.5.sp, letterSpacing = .8.sp, color = StakTextMuted)
    }
}

@Composable
private fun DiscoverRail(
    title: String,
    shelf: DiscoverShelf,
    onOpen: (MediaItem, String) -> Unit,
    onMore: () -> Unit,
    onRetry: () -> Unit,
    shared: SharedTransitionScope?,
    animated: AnimatedVisibilityScope?,
    watchIds: Set<String>,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DiscoverSectionTitle(title, onMore = onMore)
        if (shelf.items.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(shelf.items, key = { "${it.type}:${it.mediaKey}" }) { media ->
                val key = "discover-${shelf.id}-${media.mediaKey}"
                StakPosterTile(
                    poster = media.poster,
                    title = media.name,
                    meta = listOfNotNull(media.year, if (media.isSeries) "Series" else "Movie").joinToString(" · "),
                    watched = media.mediaKey in watchIds,
                    progress = 0f,
                    onClick = { onOpen(media, key) },
                    artworkModifier = Modifier.stakSharedElement(shared, animated, key),
                    modifier = stakItemMotion().width(116.dp),
                )
            }
        } else if (shelf.loading) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(3) { ShimmerBox(Modifier.weight(1f).aspectRatio(2f / 3f), corner = 3) }
            }
        }
        if (shelf.error != null) InlineRetry(shelf.error, onClick = onRetry)
        else if (!shelf.loading && shelf.items.isEmpty()) {
            Text("No titles available in this selection.", fontFamily = TextFont, fontSize = 11.5.sp, color = StakTextMuted)
        }
    }
}

@Composable
private fun StreamingServicesSheet(
    providers: List<DiscoveryOption>,
    mode: String,
    selected: List<SelectedService>,
    loading: Boolean,
    error: String?,
    region: String,
    onToggle: (DiscoveryOption) -> Unit,
    onOpen: (DiscoveryOption) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val multi = mode == "multi"
    val choices = remember(providers) { serviceChoices(providers) }
    val matches = choices.filter { it.name.contains(query.trim(), true) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = StakSurface2, contentColor = StakText, dragHandle = null,
    ) {
        SmoothDialogWindow()
        Column(Modifier.fillMaxWidth().fillMaxHeight(.9f)) {
            Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 12.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (multi) "Your services" else "Streaming services", fontFamily = DisplayFont, fontWeight = FontWeight.Black, fontSize = 22.sp, lineHeight = 26.sp, color = StakText)
                    Text("Series and movies · $region", fontFamily = TextFont, fontSize = 9.sp, letterSpacing = .6.sp, color = StakTextMuted)
                }
                StakIconButton(onDismiss) { Icon(Lucide.X, "Close", tint = StakTextMuted, modifier = Modifier.size(18.dp)) }
            }
            StakHairline()
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 20.dp)) {
                StakTextField(query, { query = it }, "Find a service")
                Spacer(Modifier.height(12.dp))
                when {
                    error != null && providers.isEmpty() -> InlineRetry(error, "Retry services", onRetry)
                    loading && providers.isEmpty() -> repeat(4) {
                        ShimmerBox(Modifier.fillMaxWidth().height(48.dp), 10)
                        Spacer(Modifier.height(8.dp))
                    }
                    matches.isEmpty() -> Text(
                        if (providers.isEmpty()) "No services available for this region." else "No matching services. Try another name.",
                        fontFamily = TextFont, fontSize = 11.sp, lineHeight = 18.sp, color = StakTextMuted,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                    else -> matches.forEach { option ->
                        val ids = option.id.split('|').filter { it.matches(Regex("\\d+")) }.toSet()
                        val isSelected = multi && selected.any { s -> s.providerIds.split('|').any { it in ids } }
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) StakSurface else StakSurface2)
                                .clickable(role = Role.Button) {
                                    if (multi) onToggle(option) else { onOpen(option); onDismiss() }
                                }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            StreamingBadge(option.logo, option.name, 34)
                            Text(option.name, fontFamily = TextFont, fontSize = 13.sp, color = StakText, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            if (multi) {
                                if (isSelected) Icon(Lucide.Check, "Selected", tint = StakAccent, modifier = Modifier.size(16.dp))
                            } else {
                                Icon(Lucide.ChevronRight, null, tint = StakTextMuted, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }
            if (multi) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp)) {
                    StakButton("Done", onDismiss, Modifier.fillMaxWidth(), variant = StakButtonVariant.Primary)
                }
            }
        }
    }
}

@Composable
internal fun RegionSheet(
    region: String,
    regions: List<DiscoveryOption>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val list = remember(regions, region, query) {
        (regions + DiscoveryOption(region, region)).distinctBy { it.id }
            .filter { it.name.contains(query.trim(), true) || it.id.contains(query.trim(), true) }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = StakSurface2, contentColor = StakText, dragHandle = null,
    ) {
        SmoothDialogWindow()
        Column(Modifier.fillMaxWidth().fillMaxHeight(.9f)) {
            Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 12.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Region", fontFamily = DisplayFont, fontWeight = FontWeight.Black, fontSize = 22.sp, lineHeight = 26.sp, color = StakText)
                    Text("Streaming availability follows the region", fontFamily = TextFont, fontSize = 9.sp, letterSpacing = .6.sp, color = StakTextMuted)
                }
                StakIconButton(onDismiss) { Icon(Lucide.X, "Close", tint = StakTextMuted, modifier = Modifier.size(18.dp)) }
            }
            StakHairline()
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 20.dp)) {
                StakTextField(query, { query = it }, "Find a region")
                Spacer(Modifier.height(12.dp))
                list.forEach { option ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Button) { onSelect(option.id) }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(option.name, fontFamily = TextFont, fontSize = 13.sp, color = StakText, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(option.id, fontFamily = TextFont, fontSize = 10.sp, letterSpacing = .6.sp, color = StakTextMuted)
                        if (option.id == region) {
                            Spacer(Modifier.width(8.dp))
                            Icon(Lucide.Check, "Selected", tint = StakAccent, modifier = Modifier.size(16.dp))
                        }
                    }
                    StakHairline()
                }
                if (list.isEmpty()) Text(
                    "No matching regions. Try another name or code.",
                    fontFamily = TextFont, fontSize = 11.sp, color = StakTextMuted,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        }
    }
}
