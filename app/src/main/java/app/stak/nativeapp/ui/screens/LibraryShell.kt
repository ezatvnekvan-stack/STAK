package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.ui.theme.Lucide
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import app.stak.nativeapp.data.net.text

/**
 * The shared library chrome. The three tabs are one screen with three sections,
 * so the header, the section bar and the state blocks live here and every tab
 * renders them - the same 40 dp glass bar, hairline and type scale the Details
 * page uses.
 */

/** A 1 dp rule in the Details hairline language. */
@Composable
internal fun StakHairline(alpha: Float = .08f) {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = alpha)))
}

/** Header + section bar, identical on Jellyfin, TorBox and Auto-add. */
@Composable
internal fun LibraryTopBar(
    section: String,
    onSection: (String) -> Unit,
    autoAddBadge: String? = null,
    syncState: JellyfinSyncState = JellyfinSyncState.Idle,
    onSync: (() -> Unit)? = null,
    actions: @Composable (onClose: () -> Unit) -> Unit = {}
) {
    Column {
        LibraryHeader(actions, syncState, onSync)
        Spacer(Modifier.height(10.dp))
        StakSectionBar(section, onSection, autoAddBadge)
        Spacer(Modifier.height(14.dp))
    }
}

/**
 * The library's primary navigation as one glass bar: three cells, hairline
 * dividers and a white underline on the selected cell. Red appears only as a
 * count when a section needs attention.
 */
@Composable
internal fun StakSectionBar(
    current: String,
    onSelect: (String) -> Unit,
    autoAddBadge: String? = null,
    modifier: Modifier = Modifier
) {
    GlassBarSurface(modifier.fillMaxWidth()) {
        StakSectionCell("JELLYFIN", current == "jellyfin", null, Modifier.weight(1f)) { onSelect("jellyfin") }
        GlassBarDivider()
        StakSectionCell("TORBOX", current == "torbox", null, Modifier.weight(1f)) { onSelect("torbox") }
        GlassBarDivider()
        StakSectionCell("AUTO-ADD", current == "autoadd", autoAddBadge, Modifier.weight(1f)) { onSelect("autoadd") }
    }
}

@Composable
private fun StakSectionCell(
    label: String,
    selected: Boolean,
    badge: String?,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier
            .height(40.dp)
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics {
                contentDescription = label.lowercase().replaceFirstChar { it.uppercase() }
                stateDescription = if (selected) "Selected" else "Not selected"
            },
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                label,
                fontFamily = SpaceMonoFont, fontSize = 8.5.sp, letterSpacing = .9.sp,
                color = if (selected) StakText else StakTextMuted, maxLines = 1
            )
            if (!badge.isNullOrBlank()) {
                Text(badge, fontFamily = SpaceMonoFont, fontSize = 8.5.sp, letterSpacing = .6.sp, color = StakAccent, maxLines = 1)
            }
        }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .width(26.dp)
                .height(2.dp)
                .background(if (selected) StakText else Color.Transparent)
        )
    }
}

/** A spec line: the count on the left, the current view on the right. */
@Composable
internal fun StakCountLine(
    left: String,
    right: String? = null,
    rightColor: Color = StakTextFaint,
    modifier: Modifier = Modifier
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            left.uppercase(), Modifier.weight(1f),
            fontFamily = SpaceMonoFont, fontSize = 9.5.sp, letterSpacing = 1.sp,
            color = StakTextMuted, maxLines = 1
        )
        if (!right.isNullOrBlank()) Text(
            right.uppercase(),
            fontFamily = SpaceMonoFont, fontSize = 9.5.sp, letterSpacing = .8.sp,
            color = rightColor, maxLines = 1
        )
    }
}

/** A group heading in the Details section scale, with an optional count. */
@Composable
internal fun StakGroupHeader(label: String, count: Int? = null, accent: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label.uppercase(), Modifier.weight(1f),
            style = app.stak.nativeapp.ui.theme.StakType.Group,
            color = if (accent) StakAccent else StakText
        )
        if (count != null && count > 0) Text(
            "$count",
            fontFamily = SpaceMonoFont, fontSize = 9.5.sp, letterSpacing = .8.sp,
            color = if (accent) StakAccent else StakTextMuted
        )
    }
}

/** One empty, error or unconfigured state for all three library tabs. */
@Composable
internal fun StakState(
    title: String,
    body: String,
    action: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.fillMaxWidth().padding(vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StakHairline()
        Text(
            title, style = app.stak.nativeapp.ui.theme.StakType.Section, color = StakText
        )
        Text(body, style = app.stak.nativeapp.ui.theme.StakType.Body, color = StakTextMuted)
        if (action != null && onAction != null) {
            StakButton(action, onAction, compact = true, variant = StakButtonVariant.Outlined)
        }
        StakHairline()
    }
}

/** One glass bar for search, filters and the view switch. */
@Composable
internal fun StakToolRow(
    query: String,
    onQuery: (String) -> Unit,
    placeholder: String,
    onFilters: (() -> Unit)? = null,
    filterActive: Boolean = false,
    trailingLabel: String? = null,
    trailingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onTrailing: (() -> Unit)? = null,
    enabled: Boolean = true,
    ghost: String? = null,
    onSubmit: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    GlassBarSurface(modifier.fillMaxWidth()) {
        Row(
            Modifier.weight(1f).height(46.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Lucide.Search, null, tint = StakTextMuted, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text(
                    placeholder,
                    fontFamily = SpaceMonoFont, fontSize = 11.5.sp, color = StakTextFaint,
                    maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                androidx.compose.foundation.text.BasicTextField(
                    value = query,
                    onValueChange = onQuery,
                    enabled = enabled,
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontFamily = SpaceMonoFont, fontSize = 12.sp, color = StakText
                    ),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(StakAccent),
                    visualTransformation = if (ghost.isNullOrEmpty()) androidx.compose.ui.text.input.VisualTransformation.None else androidx.compose.ui.text.input.VisualTransformation { text ->
                        val originalLength = text.text.length
                        androidx.compose.ui.text.input.TransformedText(
                            androidx.compose.ui.text.buildAnnotatedString {
                                append(text.text)
                                pushStyle(androidx.compose.ui.text.SpanStyle(color = StakTextFaint))
                                append(ghost)
                                pop()
                            },
                            object : androidx.compose.ui.text.input.OffsetMapping {
                                override fun originalToTransformed(offset: Int): Int = offset.coerceIn(0, originalLength)
                                override fun transformedToOriginal(offset: Int): Int = offset.coerceIn(0, originalLength)
                            }
                        )
                    },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { onSubmit?.invoke() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        if (onFilters != null) {
            GlassBarDivider()
            LibraryBarCell(Lucide.Sliders, null, "Filters", onFilters, filterActive)
        }
        if (onTrailing != null) {
            GlassBarDivider()
            LibraryBarCell(trailingIcon, trailingLabel, trailingLabel ?: "Action", onTrailing)
        }
    }
}

@Composable
private fun LibraryBarCell(
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    label: String?,
    description: String,
    onClick: () -> Unit,
    dot: Boolean = false
) {
    Row(
        Modifier.height(46.dp).widthIn(min = 46.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) Icon(icon, null, tint = StakText, modifier = Modifier.size(15.dp))
        if (dot) {
            Spacer(Modifier.width(5.dp))
            Box(Modifier.size(5.dp).background(StakAccent, androidx.compose.foundation.shape.CircleShape))
        }
        if (label != null) {
            if (icon != null) Spacer(Modifier.width(6.dp))
            Text(label, fontFamily = SpaceMonoFont, fontSize = 8.5.sp, letterSpacing = .8.sp, color = StakText, maxLines = 1)
        }
    }
}

/** Segmented filter row in the same glass language as the section bar. */
@Composable
internal fun StakSegments(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    GlassBarSurface(modifier.fillMaxWidth()) {
        options.forEachIndexed { index, option ->
            if (index > 0) GlassBarDivider()
            val on = option.first == selected
            Box(
                Modifier.weight(1f).height(38.dp)
                    .clickable(role = Role.Tab) { onSelect(option.first) }
                    .semantics {
                        contentDescription = option.second
                        stateDescription = if (on) "Selected" else "Not selected"
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    option.second.uppercase(),
                    fontFamily = SpaceMonoFont, fontSize = 8.5.sp, letterSpacing = .8.sp,
                    color = if (on) StakText else StakTextMuted, maxLines = 1
                )
                Box(
                    Modifier.align(Alignment.BottomCenter).width(22.dp).height(2.dp)
                        .background(if (on) StakText else Color.Transparent)
                )
            }
        }
    }
}

/** A poster tile without card chrome: artwork, two-line title, one meta line. */
@Composable
internal fun StakPosterTile(
    poster: String?,
    title: String,
    meta: String?,
    watched: Boolean,
    progress: Float,
    onClick: () -> Unit,
    artworkModifier: Modifier = Modifier,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(2f / 3f)
                .then(artworkModifier)
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(3.dp))
                .background(StakSurface)
        ) {
            StakArtwork(poster, title, modifier = Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            if (watched) Box(
                Modifier.align(Alignment.TopEnd).padding(6.dp).size(5.dp)
                    .background(StakText, androidx.compose.foundation.shape.CircleShape)
            ) else if (progress > 0f) Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(2.dp)
                    .background(Color.White.copy(alpha = .14f))
            ) {
                Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(2.dp).background(StakAccent))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            title, fontFamily = SpaceMonoFont, fontSize = 10.5.sp, lineHeight = 14.5.sp, color = StakText,
            maxLines = 2, minLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
        )
        if (!meta.isNullOrBlank()) Text(
            meta, fontFamily = SpaceMonoFont, fontSize = 9.sp, color = StakTextMuted,
            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
        )
    }
}

/** The one row shape: artwork rail, title, meta, trailing state, hairline. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun StakRow(
    poster: String?,
    title: String,
    meta: List<String>,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    artworkWidth: Int = 44,
    artworkHeight: Int = 66,
    selected: Boolean = false,
    trailing: @Composable (androidx.compose.foundation.layout.RowScope.() -> Unit)? = null
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth()
                .background(if (selected) Color.White.copy(alpha = .05f) else Color.Transparent)
                .then(
                    if (onLongClick != null) Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
                    else Modifier.clickable(onClick = onClick)
                )
                .padding(horizontal = 2.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LibraryArtwork(poster, title, Modifier.width(artworkWidth.dp).height(artworkHeight.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    title, fontFamily = SpaceMonoFont, fontWeight = FontWeight.SemiBold,
                    fontSize = 12.5.sp, lineHeight = 18.sp, color = StakText,
                    maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                meta.filter { it.isNotBlank() }.forEach { line ->
                    Text(
                        line, fontFamily = SpaceMonoFont, fontSize = 10.sp, lineHeight = 15.sp,
                        color = StakTextMuted, maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            }
            trailing?.invoke(this)
        }
        StakHairline()
    }
}

/** A popup row: uppercase 8,5 sp label, 12 sp value, chevron, hairline. */
@Composable
internal fun StakSheetRow(
    label: String,
    value: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                label.uppercase(), Modifier.weight(1f),
                fontFamily = SpaceMonoFont, fontSize = 8.5.sp, letterSpacing = .9.sp, color = StakTextMuted
            )
            if (!value.isNullOrBlank()) Text(
                value, fontFamily = SpaceMonoFont, fontSize = 12.sp, color = StakText,
                maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            trailing?.invoke()
            if (onClick != null) {
                Spacer(Modifier.width(6.dp))
                Icon(Lucide.ChevronRight, null, tint = StakTextMuted, modifier = Modifier.size(13.dp))
            }
        }
        StakHairline()
    }
}

/** Six shimmer rows, so a first load never shows only a thin bar. */
@Composable
internal fun StakSkeleton(count: Int = 6, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(0.dp)) {
        repeat(count) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ShimmerBox(Modifier.width(44.dp).height(66.dp), 3)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    ShimmerBox(Modifier.fillMaxWidth(.62f).height(12.dp), 2)
                    ShimmerBox(Modifier.fillMaxWidth(.38f).height(9.dp), 2)
                }
            }
            StakHairline()
        }
    }
}
/** The sort control as a spec-line action, not a boxed dropdown. */
@Composable
internal fun StakSortAction(
    current: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    val label = options.firstOrNull { it.first == current }?.second ?: current
    Box {
        Row(
            Modifier.height(30.dp).clickable(role = Role.Button) { open = true }
                .semantics { contentDescription = "Sort library, currently $label" }
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                label.uppercase(), fontFamily = SpaceMonoFont, fontSize = 9.5.sp,
                letterSpacing = .8.sp, color = StakTextMuted, maxLines = 1
            )
            Spacer(Modifier.width(4.dp))
            Icon(Lucide.ChevronDown, null, tint = StakTextMuted, modifier = Modifier.size(11.dp))
        }
        GlassDropdownMenu(open, { open = false }) {
            options.forEach { (key, text) ->
                DropdownMenuItem(text = { Text(text) }, onClick = { open = false; onSelect(key) })
            }
        }
    }
}
/** One cell of a glass action bar (selection, operations). */
@Composable
internal fun StakActionCell(
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier.height(40.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Text(
            label.uppercase(),
            fontFamily = SpaceMonoFont, fontSize = 8.5.sp, letterSpacing = .8.sp,
            color = when {
                !enabled -> StakTextFaint
                destructive -> StakAccent
                else -> StakText
            },
            maxLines = 1
        )
    }
}
/** A filter row: label on the left, current value and a chevron on the right. */
@Composable
internal fun StakChoiceRow(
    label: String,
    value: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    Box {
        StakSheetRow(
            label = label,
            value = options.firstOrNull { it.first == value }?.second ?: value,
            onClick = { open = true }
        )
        GlassDropdownMenu(open, { open = false }) {
            options.forEach { (key, text) ->
                DropdownMenuItem(text = { Text(text) }, onClick = { open = false; onSelect(key) })
            }
        }
    }
}
