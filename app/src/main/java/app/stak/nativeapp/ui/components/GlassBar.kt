package app.stak.nativeapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
