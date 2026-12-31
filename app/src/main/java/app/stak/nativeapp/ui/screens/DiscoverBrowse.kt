@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
package app.stak.nativeapp.ui.screens

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.catalog.DiscoverFilters
import app.stak.nativeapp.data.catalog.DiscoveryOption
import app.stak.nativeapp.data.catalog.discoverSorts
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import coil.compose.AsyncImage

/** Provider logo on a small hairline plate with a monogram fallback. */
@Composable
internal fun StreamingBadge(logo: String?, name: String, size: Int = 24) {
    val shape = RoundedCornerShape((size / 3).coerceAtLeast(5).dp)
    Box(
        Modifier.size(size.dp).clip(shape).background(StakSurface2),
        contentAlignment = Alignment.Center,
    ) {
        if (!logo.isNullOrBlank()) {
            AsyncImage(
                logo, null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(2.dp),
            )
        } else {
            Text(
                name.trim().take(2).uppercase(),
                fontFamily = TextFont, fontWeight = FontWeight.Bold,
                fontSize = (size * 0.34f).sp, color = StakTextSoft, maxLines = 1,
            )
        }
    }
}

/** Filter + sort + count bar, with the removable active-filter chips below it. */
@Composable
internal fun DiscoverControlsRow(
    filters: DiscoverFilters,
    providers: List<DiscoveryOption>,
    countText: String,
    onOpenFilters: () -> Unit,
    onSort: (String) -> Unit,
    onClearFilter: (String) -> Unit,
    hideServices: Boolean = false,
) {
    val chips = remember(filters, providers, hideServices) {
        filters.activeChips(providers).filterNot { hideServices && it.key == "services" }
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val active = filters.activeCount() - if (hideServices && filters.services.isNotEmpty()) 1 else 0
            Row(
                Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button, onClick = onOpenFilters)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    Lucide.Sliders, null,
                    tint = if (active > 0) StakAccentInk else StakTextMuted,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    if (active > 0) "FILTERS · $active" else "FILTERS",
                    fontFamily = TextFont, fontSize = 9.5.sp, letterSpacing = .8.sp,
                    color = if (active > 0) StakAccentInk else StakTextMuted, maxLines = 1,
                )
            }
            StakSortAction(filters.sort, discoverSorts, "Sort") { onSort(it) }
            Spacer(Modifier.weight(1f))
            Text(
                countText, fontFamily = TextFont, fontSize = 8.5.sp, letterSpacing = 1.1.sp,
                color = StakTextFaint, maxLines = 1,
            )
        }
        if (chips.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(chips, key = { it.key }) { chip ->
                    Box(
                        Modifier.heightIn(min = 40.dp).border(1.dp, StakAccent.copy(alpha = .35f), RoundedCornerShape(7.dp))
                            .clickable(role = Role.Button) { onClearFilter(chip.key) }
                            .padding(horizontal = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "${chip.label} ×", fontFamily = TextFont, fontSize = 9.5.sp,
                            letterSpacing = .4.sp, color = StakAccentInk, maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** Shared 3-column result grid for the full browse view and service pages. */
@Composable
internal fun DiscoverGrid(
    state: DiscoverBrowseState,
    watchIds: Set<String>,
    onOpen: (MediaItem, String) -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onReset: () -> Unit,
    emptyTitle: String,
    emptyBody: String,
    shared: SharedTransitionScope?,
    animated: AnimatedVisibilityScope?,
    modifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = modifier.fillMaxSize().testTag("discover-grid"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (header != null) {
            item(key = "header", span = { GridItemSpan(maxLineSpan) }) { header() }
        }
        if (state.partialErrors.isNotEmpty() && state.items.isNotEmpty()) {
            item(key = "partial", span = { GridItemSpan(maxLineSpan) }) {
                InlineRetry("Some titles could not load.") { onRetry() }
            }
        }
        if (state.loading && state.items.isEmpty()) {
            items(9) { ShimmerBox(Modifier.fillMaxWidth().aspectRatio(2f / 3f), corner = 3) }
        } else if (state.error != null && state.items.isEmpty()) {
            item(key = "error", span = { GridItemSpan(maxLineSpan) }) {
                InlineRetry(state.error) { onRetry() }
            }
        } else if (state.items.isEmpty()) {
            item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                StakState(emptyTitle, emptyBody, "Reset filters", onAction = onReset)
            }
        } else {
            items(state.items, key = { "${it.type}:${it.mediaKey}" }) { media ->
                val key = "discover-${media.type}-${media.mediaKey}"
                StakPosterTile(
                    poster = media.poster,
                    title = media.name,
                    meta = listOfNotNull(
                        media.year?.takeIf { it.isNotBlank() },
                        if (media.isSeries) "Series" else "Movie",
                    ).joinToString(" · "),
                    watched = media.mediaKey in watchIds,
                    progress = 0f,
                    onClick = { onOpen(media, key) },
                    artworkModifier = Modifier.stakSharedElement(shared, animated, key),
                    modifier = stakItemMotion(),
                )
            }
        }
        if (state.error != null && state.items.isNotEmpty()) {
            item(key = "more-error", span = { GridItemSpan(maxLineSpan) }) {
                InlineRetry(state.error) { onRetry() }
            }
        }
        if (state.items.isNotEmpty() && !state.loading && !state.done && state.error == null) {
            item(key = "more", span = { GridItemSpan(maxLineSpan) }) {
                StakButton(
                    if (state.loadingMore) "Loading…" else "Load more",
                    onLoadMore,
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                    enabled = !state.loadingMore,
                )
            }
        }
        if (state.items.isNotEmpty()) {
            item(key = "foot", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    "Availability data from TMDb / JustWatch.",
                    fontFamily = TextFont, fontSize = 8.5.sp, color = StakTextFaint,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp), textAlign = TextAlign.Center,
                )
            }
        }
    }
}
