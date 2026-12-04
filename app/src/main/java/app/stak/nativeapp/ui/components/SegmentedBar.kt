package app.stak.nativeapp.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.ui.theme.TextFont
import app.stak.nativeapp.ui.theme.StakText
import app.stak.nativeapp.ui.theme.StakTextMuted
import kotlin.math.roundToInt
import app.stak.nativeapp.data.net.text

/**
 * The shared segmented selector used by the Details season bar and the source
 * sheet: fixed 54 dp cells, hairline dividers, a sliding 2 dp underline and a
 * scroll-into-view for the active cell. The bar is only as wide as its content.
 */
@Composable
fun SegmentedBar(
    items: List<Int>,
    selected: Int,
    label: (Int) -> String,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    accessibilityLabel: (Int) -> String = label,
    testTagPrefix: String = "segment"
) {
    if (items.isEmpty()) return
    val reduced = LocalReducedMotion.current
    val density = LocalDensity.current
    val scroll = rememberScrollState()
    val cell = 54.dp
    val divider = 1.dp
    val pitch = cell + divider
    val height = 40.dp
    val index = items.indexOf(selected).coerceAtLeast(0)
    val offset by animateDpAsState(
        targetValue = pitch * index,
        animationSpec = if (reduced) snap() else tween(StakMotion.Standard),
        label = "segment-pill"
    )
    BoxWithConstraints(modifier) {
        val viewport = maxWidth
        LaunchedEffect(index, items.size, viewport) {
            val targetPx = with(density) { (pitch * index - (viewport - cell) / 2).roundToPx() }
            runCatching { scroll.animateScrollTo(targetPx.coerceIn(0, scroll.maxValue)) }
        }
        GlassBarSurface(Modifier.widthIn(max = viewport)) {
            Box(Modifier.horizontalScroll(scroll)) {
                Box(Modifier.width(pitch * items.size - divider).height(height)) {
                    Box(
                        Modifier.align(Alignment.BottomStart)
                            .offset(x = offset)
                            .width(cell).height(2.dp)
                            .background(StakText)
                    )
                    Row(Modifier.height(height), verticalAlignment = Alignment.CenterVertically) {
                        items.forEachIndexed { position, item ->
                            if (position > 0) GlassBarDivider()
                            val active = item == selected
                            val ink by animateColorAsState(
                                targetValue = if (active) StakText else StakTextMuted,
                                animationSpec = if (reduced) snap() else tween(StakMotion.Standard),
                                label = "segment-ink"
                            )
                            Box(
                                Modifier.width(cell).height(height)
                                    .clickable(role = Role.Button) { onSelect(item) }
                                    .semantics {
                                        contentDescription = accessibilityLabel(item)
                                        this.selected = active
                                    }
                                    .testTag("$testTagPrefix-$item"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    label(item),
                                    fontFamily = TextFont,
                                    fontWeight = if (active) androidx.compose.ui.text.font.FontWeight.Bold
                                    else androidx.compose.ui.text.font.FontWeight.Normal,
                                    fontSize = 11.sp,
                                    color = ink
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
