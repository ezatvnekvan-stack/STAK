package app.stak.nativeapp.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin
import app.stak.nativeapp.data.net.array

/**
 * Details backdrop: a vertical tint from the artwork palette, a sparse dot grid
 * and a very restrained interference field (5.5–7.5% brightness) that drifts
 * diagonally. The phase comes from an endless transition that is never disposed
 * while the screen lives, so scrolling never restarts the pattern.
 *
 * A frame groups the dots into eight brightness buckets and issues eight
 * `drawPoints` calls, which keeps the cost flat on phone hardware.
 */
@Composable
fun DetailBackdrop(
    tint: Color,
    paused: Boolean,
    modifier: Modifier = Modifier
) {
    val reduced = LocalReducedMotion.current
    val density = LocalDensity.current
    val pitch = with(density) { 12.dp.toPx() }
    val stroke = with(density) { 1.1.dp.toPx() }
    val dpPerPx = 1f / density.density

    val transition = rememberInfiniteTransition(label = "detail-dots")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(StakMotion.DriftLong, easing = LinearEasing), RepeatMode.Restart),
        label = "detail-field"
    )
    val animate = !reduced && !paused

    BoxWithConstraints(modifier) {
        val width = constraints.maxWidth.toFloat().takeIf { it.isFinite() } ?: 0f
        val height = constraints.maxHeight.toFloat().takeIf { it.isFinite() } ?: 0f
        val points = remember(width, height, pitch) {
            buildList {
                if (width <= 0f || height <= 0f) return@buildList
                var y = pitch / 2f
                while (y < height) {
                    var x = pitch / 2f
                    while (x < width) {
                        add(Offset(x, y))
                        x += pitch
                    }
                    y += pitch
                }
            }
        }
        val buckets = remember { Array(8) { ArrayList<Offset>(512) } }

        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawRect(Color(0xFF0B0B0C))
            // The page carries the title's own colour instead of sitting under a black wall: the
            // hero bleeds into it, then the field settles to the base by the bottom third. Kept
            // under the same luminance ceiling the Home hero uses, so pale posters stay readable.
            drawRect(
                Brush.verticalGradient(
                    0f to tint.copy(alpha = .46f),
                    .16f to tint.copy(alpha = .34f),
                    .42f to tint.copy(alpha = .20f),
                    .70f to tint.copy(alpha = .09f),
                    1f to Color.Transparent
                )
            )
            drawRect(
                Brush.radialGradient(
                    colors = listOf(tint.copy(alpha = .20f), Color.Transparent),
                    center = Offset(w / 2f, h * .08f),
                    radius = h * .55f
                )
            )
            if (!animate || points.isEmpty()) {
                drawPoints(
                    points = points,
                    pointMode = PointMode.Points,
                    color = Color.White.copy(alpha = .06f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
            } else {
                val phase = progress * 2f * PI.toFloat()
                val kx = 0.07f * dpPerPx
                val ky = 0.05f * dpPerPx
                for (bucket in buckets) bucket.clear()
                for (point in points) {
                    val value = sin(point.x * kx + point.y * ky - phase)
                    val index = (((value + 1f) * .5f) * 7f).toInt().coerceIn(0, 7)
                    buckets[index].add(point)
                }
                for (index in 0..7) {
                    drawPoints(
                        points = buckets[index],
                        pointMode = PointMode.Points,
                        color = Color.White.copy(alpha = .055f + index * (.02f / 7f)),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round
                    )
                }
            }
            drawRect(
                Brush.radialGradient(
                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = .34f)),
                    center = Offset(w / 2f, h * .45f),
                    radius = maxOf(w, h) * .8f
                )
            )
        }
    }
}
