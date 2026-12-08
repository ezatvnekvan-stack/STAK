package app.stak.nativeapp.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import app.stak.nativeapp.ui.theme.StakGold
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

/**
 * The hero artwork, alive: a slow camera sway, a breathing light field in the artwork's own
 * colour, dust drifting through it and a low haze roll. Everything is read inside draw/graphics
 * lambdas, so a running hero never recomposes; only the settled page animates, the neighbours stay
 * still. Reduced motion falls back to a plain still image.
 */
@Composable
fun HeroArtworkMotion(
    model: Any?,
    fallback: Any?,
    active: Boolean,
    reduced: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val animate = active && !reduced
    val camera: State<Float> = if (animate) {
        val transition = rememberInfiniteTransition(label = "hero-art-camera")
        transition.animateFloatState(StakMotion.DriftLong)
    } else remember { mutableStateOf(0f) }
    val dust: State<Float> = if (animate) {
        val transition = rememberInfiniteTransition(label = "hero-art-dust")
        transition.animateFloatState(StakMotion.DriftMid)
    } else remember { mutableStateOf(0f) }

    Box(modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val phase = camera.value * 2f * PI.toFloat()
                val sway = sin(phase)
                val swell = sin(phase * 2f)
                scaleX = 1.035f + .030f * (sway * .5f + .5f)
                scaleY = 1.050f + .022f * (swell * .5f + .5f)
                translationX = sway * 8.dp.toPx()
                translationY = swell * 5.dp.toPx()
                rotationZ = sway * .15f
            }
        ) {
            StakArtwork(
                model = model, contentDescription = null,
                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                fallbackModel = fallback,
            )
        }
        Canvas(Modifier.fillMaxSize()) {
            val phase = camera.value * 2f * PI.toFloat()
            val breath = sin(phase) * .5f + .5f
            drawRect(
                Brush.radialGradient(
                    colors = listOf(tint.copy(alpha = .10f + .05f * breath), Color.Transparent),
                    center = Offset(size.width * .30f, size.height * .42f),
                    radius = size.height * 1.05f,
                ),
                blendMode = BlendMode.Plus,
            )
            drawRect(
                Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = .04f + .04f * (1f - breath)), Color.Transparent),
                    center = Offset(size.width * .78f, size.height * .28f),
                    radius = size.height * .85f,
                ),
                blendMode = BlendMode.Plus,
            )
            // Dust: deterministic positions from time, one draw pass, no composables per particle.
            val t = dust.value
            repeat(22) { i ->
                val seed = i * .618f
                val speed = .34f + (i % 5) * .11f
                val travel = (t * speed + seed) % 1f
                val fade = sin(travel * PI.toFloat()).coerceAtLeast(0f)
                val x = size.width * ((i * .37f + .07f) % 1f) + sin(phase + i) * (4.dp.toPx() + (i % 3) * 2f)
                val y = size.height * (1.06f - travel * 1.12f)
                val radius = (if (i % 4 == 0) 1.8f else 1.1f) * density
                drawCircle(
                    StakGold.copy(alpha = .06f + .20f * fade),
                    radius,
                    Offset(x, y),
                )
            }
            val shift = sin(phase) * 40f
            drawRect(
                Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, Color.White.copy(alpha = .045f), tint.copy(alpha = .055f), Color.Transparent),
                    startX = -size.width * .3f + shift,
                    endX = size.width * 1.3f + shift,
                ),
                topLeft = Offset(0f, size.height * .64f),
                size = Size(size.width, size.height * .36f),
                blendMode = BlendMode.Plus,
            )
        }
    }
}

@Composable
private fun androidx.compose.animation.core.InfiniteTransition.animateFloatState(durationMillis: Int): State<Float> =
    animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis, easing = LinearEasing), RepeatMode.Restart),
        label = "hero-art-phase",
    )

/**
 * A light band that travels across the wordmark, clipped to the logo's own alpha (SrcAtop on an
 * offscreen layer). Only the active page runs it; the tint is warm so it reads on a white logo.
 */
@Composable
fun HeroLogoShine(
    active: Boolean,
    reduced: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shine = remember { Animatable(-.25f) }
    LaunchedEffect(active, reduced) {
        if (!active || reduced) {
            shine.snapTo(-.25f)
            return@LaunchedEffect
        }
        var first = true
        while (true) {
            delay(if (first) StakMotion.Loop.toLong() else StakMotion.DriftShort.toLong())
            first = false
            shine.animateTo(1.25f, tween(StakMotion.Loop, easing = LinearOutSlowInEasing))
            shine.snapTo(-.25f)
        }
    }
    Box(modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        content()
        Box(
            Modifier.matchParentSize().drawWithContent {
                drawContent()
                val x = shine.value * size.width
                val spread = size.width * .16f
                drawRect(
                    Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, StakGold.copy(alpha = .36f), Color.Transparent),
                        startX = x - spread,
                        endX = x + spread,
                    ),
                    blendMode = BlendMode.SrcAtop,
                )
            }
        )
    }
}
