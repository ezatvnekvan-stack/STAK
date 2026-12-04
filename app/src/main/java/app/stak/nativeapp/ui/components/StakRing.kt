package app.stak.nativeapp.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.stak.nativeapp.ui.theme.StakAccent
import kotlin.math.PI

/**
 * The app's progress ring: 24 dashes, the consumed part in the accent. Shared by
 * the Details watched block and Continue Watching so both draw the same shape.
 */
@Composable
fun StakRing(
    fraction: Float,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    complete: Boolean = false,
    ticks: Int = 24,
    track: Color = Color.White.copy(alpha = .16f),
    fill: Color = StakAccent
) {
    val reduced = LocalReducedMotion.current
    val target = fraction.coerceIn(0f, 1f)
    val anim = remember(ticks) { Animatable(0f) }
    LaunchedEffect(target, reduced) {
        if (reduced) anim.snapTo(target) else anim.animateTo(target, tween(StakMotion.Progress, easing = FastOutSlowInEasing))
    }
    val progress = if (complete) 1f else anim.value
    Canvas(modifier.size(size)) {
        val stroke = if (size >= 28.dp) 2.2.dp.toPx() else 1.9.dp.toPx()
        val radius = (this.size.minDimension - stroke) / 2f
        val circumference = (2f * PI * radius).toFloat()
        val segment = circumference / ticks
        val dash = PathEffect.dashPathEffect(floatArrayOf(segment * .42f, segment * .58f))
        drawCircle(if (complete) fill else track, radius, center, style = Stroke(stroke, pathEffect = dash))
        if (progress > 0f && !complete) drawArc(
            color = fill,
            startAngle = -90f,
            sweepAngle = 360f * progress,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = Size(radius * 2, radius * 2),
            style = Stroke(stroke, pathEffect = dash, cap = StrokeCap.Butt)
        )
    }
}
