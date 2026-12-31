@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
package app.stak.nativeapp.ui.screens

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import coil.compose.AsyncImage

@Composable
fun StreamingServiceScreen(
    name: String,
    providerIds: String,
    logo: String?,
    region: String,
    onBack: () -> Unit,
    onOpenTitle: (MediaItem, String) -> Unit,
    watchIds: Set<String>,
    viewModel: StreamingServiceViewModel,
    sharedScope: SharedTransitionScope? = null,
    animatedScope: AnimatedVisibilityScope? = null,
) {
    val state by viewModel.state.collectAsState()
    val options by viewModel.options.collectAsState()
    var filterOpen by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().testTag("streaming-service")) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StakIconButton(onBack) {
                    Icon(
                        Lucide.ChevronRight, "Back",
                        modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = 180f },
                        tint = StakText,
                    )
                }
                StreamingBadge(logo, name, 28)
                Spacer(Modifier.width(8.dp))
                Text(
                    name, fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 19.sp,
                    color = StakText, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                Text(region, fontFamily = TextFont, fontSize = 9.5.sp, letterSpacing = .8.sp, color = StakTextMuted)
            }
            DiscoverGrid(
                state = state,
                watchIds = watchIds,
                onOpen = onOpenTitle,
                onRetry = viewModel::retry,
                onLoadMore = viewModel::loadMore,
                onReset = viewModel::resetFilters,
                emptyTitle = "No matches on $name",
                emptyBody = "Try other filters or another sort order.",
                shared = sharedScope,
                animated = animatedScope,
                header = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ServiceHeroCard(logo = logo, name = name)
                        StakSegments(
                            listOf("series" to "Series", "movie" to "Movies"),
                            state.filters.type,
                            { viewModel.applyFilters(state.filters.copy(type = it)) },
                        )
                        DiscoverControlsRow(
                            filters = state.filters,
                            providers = emptyList(),
                            countText = "${state.items.size} TITLES",
                            onOpenFilters = { filterOpen = true },
                            onSort = { viewModel.applyFilters(state.filters.copy(sort = it)) },
                            onClearFilter = viewModel::clearFilter,
                            hideServices = true,
                        )
                    }
                },
            )
        }
        if (filterOpen) {
            DiscoverFilterSheet(
                initial = state.filters,
                options = options,
                region = region,
                lockedServiceName = name,
                onDismiss = { filterOpen = false },
                onApply = { filterOpen = false; viewModel.applyFilters(it) },
            )
        }
    }
}

@Composable
private fun ServiceHeroCard(logo: String?, name: String) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier.fillMaxWidth().height(124.dp).clip(shape).background(StakSurface)
            .border(1.dp, StakBorderSoft, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (!logo.isNullOrBlank()) {
            AsyncImage(
                logo, null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 18.dp),
            )
        } else {
            Text(
                name, fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold,
                fontSize = 22.sp, lineHeight = 28.sp, color = StakText,
                maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                modifier = Modifier.padding(24.dp),
            )
        }
    }
}
