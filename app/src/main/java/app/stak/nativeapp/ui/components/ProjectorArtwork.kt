package app.stak.nativeapp.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.runtime.State
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import app.stak.nativeapp.data.catalog.Halftone
import app.stak.nativeapp.data.catalog.HalftoneField
import app.stak.nativeapp.data.catalog.buildHalftoneField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.sin

/**
 * PROJEKTOR hero artwork: the picture is drawn as a halftone dot field that assembles when the page
 * settles, and then lives with a breath, a hair of gate weave and a quiet grain.
 *
 * The photograph stays underneath until the field is ready, so a slow first load never shows an empty
 * hero; it then dissolves into the dots while they assemble. Every animation is read inside the draw
 * phase — the composable does not recompose while it moves.
 */
@Composable
fun ProjectorArtwork(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.TopCenter,
    fallbackModel: Any? = null,
    animate: Boolean = true
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val reduced = LocalReducedMotion.current || !animate
    var widthPx by remember { mutableIntStateOf(0) }
    var heightPx by remember { mutableIntStateOf(0) }
    var field by remember(model, fallbackModel) { mutableStateOf<HalftoneField?>(null) }
    val assemble = remember(model, fallbackModel) { Animatable(if (reduced) 1f else 0f) }

    var bitmap by remember(model, fallbackModel) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(model, fallbackModel) {
        field = null
        bitmap = null
        assemble.snapTo(if (reduced) 1f else 0f)
        val target = model ?: fallbackModel ?: return@LaunchedEffect
        val request = ImageRequest.Builder(context)
            .data(target)
            .size(384)
            .allowHardware(false)
            .build()
        val result = runCatching { context.imageLoader.execute(request) }.getOrNull()
        val drawable = (result as? SuccessResult)?.drawable ?: return@LaunchedEffect
        bitmap = drawableToBitmap(drawable)
    }

    LaunchedEffect(bitmap, widthPx, heightPx, density) {
        val source = bitmap ?: return@LaunchedEffect
        if (widthPx <= 0 || heightPx <= 0) return@LaunchedEffect
        val built = withContext(Dispatchers.Default) {
            buildHalftoneField(source, widthPx, heightPx, density, safeZone = true)
        }
        field = built
        if (!reduced) assemble.animateTo(1f, tween(StakMotion.Hero, easing = FastOutSlowInEasing))
    }

    val breath: State<Float> = remember { mutableFloatStateOf(0.5f) }
    val drift: State<Float> = remember { mutableFloatStateOf(0f) }
    val motionBreath: State<Float>?
    val motionDrift: State<Float>?
    if (reduced) {
        motionBreath = null
        motionDrift = null
    } else {
        val transition = rememberInfiniteTransition(label = "projector")
        motionBreath = transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(StakMotion.DriftMid, easing = LinearEasing), RepeatMode.Reverse),
            label = "breath"
        )
        motionDrift = transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(StakMotion.DriftShort, easing = LinearEasing), RepeatMode.Restart),
            label = "drift"
        )
    }
    val breathState = motionBreath ?: breath
    val driftState = motionDrift ?: drift
    val grain = remember(density, reduced) { if (reduced) null else grainShader() }

    Box(
        modifier
            .onSizeChanged { widthPx = it.width; heightPx = it.height }
    ) {
        // The photograph is the loading state and the fallback; it fades as the dots take over.
        StakArtwork(
            model,
            contentDescription,
            Modifier.fillMaxSize().graphicsLayer { alpha = 1f - assemble.value },
            contentScale = ContentScale.Crop,
            alignment = alignment,
            fallbackModel = fallbackModel
        )
        val current = field
        if (current != null) {
            Box(
                Modifier.fillMaxSize().drawWithCache {
                    val scratch = FloatArray(current.size * 2)
                    val paints = Array(Halftone.TOTAL_BUCKETS) {
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.STROKE
                            strokeCap = Paint.Cap.ROUND
                        }
                    }
                    val grainPaint = grain?.let { shader -> Paint().apply { this.shader = shader } }
                    onDrawWithContent {
                        val progress = assemble.value
                        val alphaF = if (progress <= 0f) 0f else progress
                        if (alphaF <= 0f) return@onDrawWithContent
                        val alpha = (alphaF * 255f).toInt().coerceIn(0, 255)
                        val breathValue = breathState.value
                        val driftValue = driftState.value
                        drawIntoCanvas { canvas ->
                            val native = canvas.nativeCanvas
                            native.save()
                            // Breath: ±0.4% around the centre. Weave: half a dp, picture only.
                            val scale = 1f + (breathValue - 0.5f) * 0.008f
                            native.scale(scale, scale, size.width / 2f, size.height / 2f)
                            if (!reduced) {
                                val tau = 6.2831855f
                                val wx = (sin(driftValue * tau * 7f) * 0.55f + sin(driftValue * tau * 11.3f) * 0.25f) * density / 2f
                                val wy = (sin(driftValue * tau * 9.1f + 1.7f) * 0.45f + sin(driftValue * tau * 13.7f) * 0.2f) * density / 2f
                                native.translate(wx, wy)
                            }
                            for (bucket in 0 until Halftone.TOTAL_BUCKETS) {
                                val start = current.bucketStart[bucket]
                                val end = current.bucketStart[bucket + 1]
                                if (end <= start) continue
                                val radius = current.bucketRadius[bucket]
                                if (radius <= 0f) continue
                                var slot = start
                                var index = start * 2
                                while (slot < end) {
                                    val delay = current.delay[slot] * 0.35f
                                    val t = if (progress >= 1f) 1f else ((progress - delay) / 0.65f).coerceIn(0f, 1f)
                                    val ease = t * t * (3f - 2f * t)
                                    scratch[index] = current.startX[slot] + (current.x[slot] - current.startX[slot]) * ease
                                    scratch[index + 1] = current.startY[slot] + (current.y[slot] - current.startY[slot]) * ease
                                    slot++
                                    index += 2
                                }
                                val paint = paints[bucket]
                                paint.strokeWidth = radius * 2f
                                paint.color = current.bucketColor[bucket]
                                paint.alpha = alpha
                                native.drawPoints(scratch, start * 2, (end - start) * 2, paint)
                            }
                            native.restore()
                            if (grainPaint != null) {
                                grainPaint.alpha = (alpha * 0.10f).toInt().coerceIn(0, 255)
                                native.drawRect(0f, 0f, size.width, size.height, grainPaint)
                            }
                        }
                    }
                }
            )
        }
    }
}

private fun drawableToBitmap(drawable: android.graphics.drawable.Drawable): Bitmap? {
    if (drawable is android.graphics.drawable.BitmapDrawable) return drawable.bitmap
    val width = drawable.intrinsicWidth.coerceAtLeast(1)
    val height = drawable.intrinsicHeight.coerceAtLeast(1)
    val bitmap = runCatching { Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888) }.getOrNull() ?: return null
    val canvas = android.graphics.Canvas(bitmap)
    drawable.setBounds(0, 0, width, height)
    drawable.draw(canvas)
    return bitmap
}

/** 64x64 of very faint speckles, tiled: a print grain, not a flicker. */
private fun grainShader(): BitmapShader {
    val size = 64
    val pixels = IntArray(size * size)
    var seed = 0x5F3759DF
    for (i in pixels.indices) {
        seed = seed * 1103515245 + 12345
        val noise = ((seed ushr 16) and 0x7FFF) / 32767f
        val alpha = (noise * 26).toInt()
        val tone = 190 + (noise * 50).toInt()
        pixels[i] = (alpha shl 24) or (tone shl 16) or (tone shl 8) or tone
    }
    val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    return BitmapShader(bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
}
