package app.stak.nativeapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import app.stak.nativeapp.ui.theme.StakGlassScrim

/**
 * One plain-dark surface for every bar on the Details page: no gradient, no
 * translucent blur, just a near-black fill with a hairline to keep it readable
 * on the dark backdrop.
 */
val GlassBarShape: Shape = RoundedCornerShape(12.dp)

val GlassBarColor: Color = Color(0xFF0C0D0F)

/** The opaque popup surface: menus, dialogs and the filter sheet share this one fill. */
val PopupSurfaceColor: Color = Color(0xFF0F1011)

fun Modifier.popupSurface(shape: Shape = RoundedCornerShape(18.dp)): Modifier =
    clip(shape).background(PopupSurfaceColor).border(1.dp, Color.White.copy(alpha = .10f), shape)

fun Modifier.glassSurface(shape: Shape = GlassBarShape): Modifier =
    clip(shape).background(GlassBarColor).border(1.dp, Color.White.copy(alpha = .10f), shape)

@Composable
fun GlassBarSurface(
    modifier: Modifier = Modifier,
    shape: Shape = GlassBarShape,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier.glassSurface(shape),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
fun GlassBarDivider() {
    Box(Modifier.width(1.dp).height(18.dp).background(Color.White.copy(alpha = .09f)))
}

/**
 * The frost used by the Details surfaces: a 14 dp blur of the captured backdrop under a 52% ink
 * wash. The blur happens once per frame in the shared [GlassSource], so every bar samples the same
 * texture instead of blurring its own content.
 */
fun stakFrostStyle() = HazeStyle(
    backgroundColor = Color(0xFF08090B),
    tint = HazeTint(StakGlassScrim),
    blurRadius = 14.dp,
    noiseFactor = .02f,
    fallbackTint = HazeTint(Color(0xF00C0D0F))
)

/**
 * A frosted panel. Falls back to today's solid bar when there is no captured backdrop (Home), when
 * the owner turned "Frosted glass" off, or on a device without the blur path.
 */
@Composable
fun FrostedSurface(
    modifier: Modifier = Modifier,
    shape: Shape = GlassBarShape,
    wash: Color = Color.Transparent,
    content: @Composable BoxScope.() -> Unit
) {
    val source = LocalInlineGlassSource.current
    val enabled = runCatching { app.stak.nativeapp.data.NativeRuntime.settings.frostedGlass }.getOrDefault(true)
    if (source != null && enabled) {
        GlassSurface(
            modifier = modifier,
            source = source,
            shape = shape,
            scrim = StakGlassScrim,
            wash = wash,
            style = stakFrostStyle(),
            content = content
        )
        return
    }
    Box(modifier.clip(shape).background(GlassBarColor).border(1.dp, Color.White.copy(alpha = .10f), shape)) {
        if (wash != Color.Transparent) Box(Modifier.matchParentSize().background(wash))
        content()
    }
}

/** The same frost as a 40 dp action bar: content is one row, centred vertically. */
@Composable
fun FrostedBarSurface(
    modifier: Modifier = Modifier,
    shape: Shape = GlassBarShape,
    wash: Color = Color.Transparent,
    content: @Composable RowScope.() -> Unit
) {
    FrostedSurface(modifier, shape, wash) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, content = content)
    }
}
