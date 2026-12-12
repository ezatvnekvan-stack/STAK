package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import app.stak.nativeapp.data.artwork.ArtworkImages
import app.stak.nativeapp.data.artwork.ArtworkKind
import app.stak.nativeapp.data.artwork.ArtworkOption
import app.stak.nativeapp.ui.theme.DisplayFont
import app.stak.nativeapp.ui.theme.Lucide
import app.stak.nativeapp.ui.theme.StakSurface2
import app.stak.nativeapp.ui.theme.StakText
import app.stak.nativeapp.ui.theme.StakTextFaint
import app.stak.nativeapp.ui.theme.StakTextMuted
import app.stak.nativeapp.ui.theme.StakTextSoft
import app.stak.nativeapp.ui.theme.TextFont

/**
 * The artwork picker: TMDb's own image list for one title, season or episode, with a textless
 * filter. A pick is local to this device (see `ArtworkOverrides`); RESET hands the slot back to the
 * provider. Nothing here writes to Jellyfin.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun ArtworkSheet(
    title: String,
    tmdbId: String,
    isSeries: Boolean,
    season: Int?,
    episode: Int?,
    currentUrl: (ArtworkKind) -> String?,
    onPick: (ArtworkKind, String?) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // The context tab comes first: opening from a season poster starts on that season.
    val tabs = remember(season, episode, isSeries) {
        buildList {
            when {
                season != null -> add(ArtworkKind.SeasonPoster)
                episode != null -> add(ArtworkKind.Still)
            }
            add(ArtworkKind.Poster)
            add(ArtworkKind.Backdrop)
            add(ArtworkKind.Logo)
        }
    }
    var index by remember(tabs) { mutableIntStateOf(0) }
    var filter by remember(tabs) { mutableIntStateOf(0) }
    var options by remember(tabs) { mutableStateOf<List<ArtworkOption>?>(null) }
    var failed by remember(tabs) { mutableStateOf(false) }
    val kind = tabs[index.coerceIn(0, tabs.lastIndex)]

    LaunchedEffect(kind) {
        failed = false
        options = null
        options = runCatching { ArtworkImages.load(kind, tmdbId, isSeries, season, episode) }
            .onFailure { failed = true }
            .getOrNull()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = app.stak.nativeapp.ui.theme.StakSurface,
        contentColor = StakText,
        dragHandle = null
    ) {
        Column(Modifier.fillMaxWidth().padding(top = 20.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "ARTWORK", fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp, letterSpacing = .2.sp, color = StakText
                    )
                    Text(
                        title, fontFamily = TextFont, fontSize = 9.sp, letterSpacing = .6.sp,
                        color = StakTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                val current = currentUrl(kind)
                if (current != null) {
                    Text(
                        "RESET",
                        Modifier.clip(RoundedCornerShape(6.dp))
                            .clickable(role = Role.Button) { onPick(kind, null) }
                            .border(1.dp, Color.White.copy(alpha = .14f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                        fontFamily = TextFont, fontSize = 8.sp, letterSpacing = .9.sp, color = StakTextSoft
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                tabs.forEachIndexed { tabIndex, tab ->
                    val active = tabIndex == index
                    Column(Modifier.clickable(role = Role.Tab) { index = tabIndex; filter = 0 }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            artworkTabLabel(tab, season, episode), fontFamily = TextFont,
                            fontSize = 8.sp, letterSpacing = .8.sp,
                            color = if (active) StakText else StakTextFaint, maxLines = 1
                        )
                        Spacer(Modifier.height(5.dp))
                        Box(
                            Modifier.fillMaxWidth().height(2.dp)
                                .background(if (active) StakText else Color.Transparent)
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                listOf("ALL", "EN", "TEXTLESS").forEachIndexed { chip, label ->
                    val active = chip == filter
                    Text(
                        label,
                        Modifier.clip(RoundedCornerShape(20.dp))
                            .clickable(role = Role.Button) { filter = chip }
                            .border(1.dp, if (active) StakText.copy(alpha = .55f) else Color.White.copy(alpha = .12f), RoundedCornerShape(20.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        fontFamily = TextFont, fontSize = 7.5.sp, letterSpacing = .9.sp,
                        color = if (active) StakText else StakTextMuted
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            val rows = options.orEmpty().filter {
                when (filter) {
                    1 -> it.language == "en"
                    2 -> it.textless
                    else -> true
                }
            }
            when {
                failed -> Text(
                    "Artwork could not load. Check the TMDb key in Settings.",
                    Modifier.padding(horizontal = 18.dp, vertical = 24.dp),
                    fontFamily = TextFont, fontSize = 11.sp, color = StakTextMuted
                )
                options == null -> Box(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(180.dp)
                        .clip(RoundedCornerShape(6.dp)).background(StakSurface2)
                )
                rows.isEmpty() -> Text(
                    if (filter == 2) "No textless artwork for this title." else "No artwork for this title.",
                    Modifier.padding(horizontal = 18.dp, vertical = 24.dp),
                    fontFamily = TextFont, fontSize = 11.sp, color = StakTextMuted
                )
                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxWidth().fillMaxHeight(.62f),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(rows, key = { it.url }) { option ->
                        ArtworkTile(
                            option = option,
                            kind = kind,
                            chosen = option.url == currentUrl(kind),
                            onClick = { onPick(kind, option.url) }
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "Artwork from TMDb. The choice stays on this device.",
                Modifier.padding(horizontal = 18.dp).padding(bottom = 22.dp),
                fontFamily = TextFont, fontSize = 8.5.sp, letterSpacing = .5.sp, color = StakTextFaint
            )
        }
    }
}

@Composable private fun ArtworkTile(
    option: ArtworkOption,
    kind: ArtworkKind,
    chosen: Boolean,
    onClick: () -> Unit
) {
    Box(
        Modifier.fillMaxWidth().aspectRatio(kind.aspect)
            .clip(RoundedCornerShape(4.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .background(StakSurface2)
    ) {
        AsyncImage(
            model = option.thumb,
            contentDescription = null,
            // A logo is a wordmark on transparency: cropping it removes the word. Fit it inside
            // the tile with a margin so every candidate is legible before it is picked.
            contentScale = if (kind == ArtworkKind.Logo) ContentScale.Fit else ContentScale.Crop,
            modifier = Modifier.fillMaxSize().then(
                if (kind == ArtworkKind.Logo) Modifier.padding(horizontal = 10.dp, vertical = 8.dp) else Modifier
            )
        )
        if (chosen) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(4.dp).size(16.dp)
                    .clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = .72f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Lucide.Check, "Selected artwork", tint = StakText, modifier = Modifier.size(10.dp))
            }
        }
        if (option.textless) {
            Text(
                "TEXT",
                Modifier.align(Alignment.BottomStart).padding(4.dp)
                    .clip(RoundedCornerShape(3.dp)).background(Color.Black.copy(alpha = .62f))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
                fontFamily = TextFont, fontSize = 6.5.sp, letterSpacing = .6.sp, color = StakTextSoft
            )
        }
    }
}

private fun artworkTabLabel(kind: ArtworkKind, season: Int?, episode: Int?): String = when (kind) {
    ArtworkKind.SeasonPoster -> if (season == 0) "SPECIALS" else "SEASON ${season ?: 1}"
    ArtworkKind.Still -> "E${(episode ?: 1).toString().padStart(2, '0')} STILL"
    else -> kind.label
}
