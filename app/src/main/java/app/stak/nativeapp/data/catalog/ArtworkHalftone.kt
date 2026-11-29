package app.stak.nativeapp.data.catalog

import android.graphics.Bitmap
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * PROJEKTOR: the home artwork drawn as a halftone dot field.
 *
 * The look is a printer's screen, not an LED matrix: a hexagonal grid at a 2.2 dp pitch, dot diameter
 * driven by luminance with a clamped white point, and a nearly monochrome palette that keeps a whisper
 * of the artwork's own colour. Everything here is pure so `HalftoneFieldTest` can pin the numbers.
 */

/** Print-like tuning. Changing these changes the whole look; keep them together. */
object Halftone {
    /** Dot pitch in dp. Finer than 2.0 gets noisy, coarser than 3.0 reads as a pixel grid. */
    const val PITCH_DP = 2.2f
    /** Hexagonal rows: vertical distance = pitch * sqrt(3)/2. */
    val ROW_FACTOR = sqrt(3f) / 2f
    /** Luminance below this is treated as black. */
    const val BLACK_POINT = 0.04f
    /** Everything above this is clipped, so specular highlights never blow out. */
    const val WHITE_POINT = 0.92f
    /** Slightly lifts the mid-tones; below 1.0 crushes them. */
    const val GAMMA = 1.15f
    /** Dot diameter in dp: min at black, max at white. */
    const val MIN_DIAMETER_DP = 0.30f
    const val MAX_DIAMETER_DP = 2.10f
    /** How much of the pixel's own saturation survives (0 = pure monochrome). */
    const val SATURATION = 0.12f
    /** Background the dots are mixed towards. */
    const val BACKGROUND_R = 8
    const val BACKGROUND_G = 9
    const val BACKGROUND_B = 11
    /** Dots are dimmed to this fraction inside the title safe zone. */
    const val SAFE_ZONE_DIM = 0.22f
    /** Brightness buckets per zone. The safe zone is its own set so its dots can be dimmed. */
    const val BUCKETS = 8
    const val ZONES = 2
    const val TOTAL_BUCKETS = BUCKETS * ZONES
}

/** Luminance of one 0xRRGGBB pixel, 0..1. */
fun halftoneLuma(rgb: Int): Float {
    val r = (rgb shr 16) and 0xFF
    val g = (rgb shr 8) and 0xFF
    val b = rgb and 0xFF
    return (0.299f * r + 0.587f * g + 0.114f * b) / 255f
}

/** Luminance after the print curve: black point, white point and gamma, clamped to 0..1. */
fun halftoneCoverage(luma: Float): Float {
    val normalized = ((luma - Halftone.BLACK_POINT) / (Halftone.WHITE_POINT - Halftone.BLACK_POINT)).coerceIn(0f, 1f)
    return normalized.pow(1f / Halftone.GAMMA)
}

/** Dot diameter in dp for a coverage value: monotonic, clamped to the print range. */
fun halftoneDiameterDp(coverage: Float): Float {
    val t = coverage.coerceIn(0f, 1f).pow(0.85f)
    return Halftone.MIN_DIAMETER_DP + (Halftone.MAX_DIAMETER_DP - Halftone.MIN_DIAMETER_DP) * t
}

/** The dot colour: the pixel desaturated almost completely, mixed towards the page background. */
fun halftoneColor(rgb: Int, coverage: Float): Int {
    val r = (rgb shr 16) and 0xFF
    val g = (rgb shr 8) and 0xFF
    val b = rgb and 0xFF
    val grey = (0.299f * r + 0.587f * g + 0.114f * b)
    val sr = grey + (r - grey) * Halftone.SATURATION
    val sg = grey + (g - grey) * Halftone.SATURATION
    val sb = grey + (b - grey) * Halftone.SATURATION
    // Bright dots keep more of their own tone; dark dots sink into the page.
    val mix = (0.55f + 0.45f * coverage.coerceIn(0f, 1f))
    val outR = (Halftone.BACKGROUND_R + (sr - Halftone.BACKGROUND_R) * mix).toInt().coerceIn(0, 255)
    val outG = (Halftone.BACKGROUND_G + (sg - Halftone.BACKGROUND_G) * mix).toInt().coerceIn(0, 255)
    val outB = (Halftone.BACKGROUND_B + (sb - Halftone.BACKGROUND_B) * mix).toInt().coerceIn(0, 255)
    return (0xFF shl 24) or (outR shl 16) or (outG shl 8) or outB
}

/**
 * The title safe zone: dots fade to [Halftone.SAFE_ZONE_DIM] inside an ellipse and return to 1 outside
 * `feather` dp. A gradient would band; dimming the dots opens the field instead.
 */
fun safeZoneAttenuation(
    x: Float, y: Float,
    centerX: Float, centerY: Float,
    radiusX: Float, radiusY: Float,
    feather: Float
): Float {
    val nx = (x - centerX) / max(radiusX, 1f)
    val ny = (y - centerY) / max(radiusY, 1f)
    val distance = sqrt(nx * nx + ny * ny)
    val edge = 1f + feather / max(radiusX, 1f)
    val t = ((distance - 1f) / max(edge - 1f, 0.0001f)).coerceIn(0f, 1f)
    return Halftone.SAFE_ZONE_DIM + (1f - Halftone.SAFE_ZONE_DIM) * t
}

/**
 * One built field: dots sorted into brightness buckets so drawing is [Halftone.BUCKETS] batched calls.
 * Positions are view pixels; `startX/startY` are the scattered origins used while the field assembles.
 */
class HalftoneField(
    val width: Int,
    val height: Int,
    /** Bucket k owns dots [bucketStart[k], bucketStart[k+1]). */
    val bucketStart: IntArray,
    val x: FloatArray,
    val y: FloatArray,
    val startX: FloatArray,
    val startY: FloatArray,
    /** Radius in pixels per dot (kept per dot for the assemble animation). */
    val radius: FloatArray,
    /** 0..1 delay per dot, used to stagger the assemble. */
    val delay: FloatArray,
    /** ARGB colour per bucket. */
    val bucketColor: IntArray,
    /** Mean dot radius per bucket, used as the stroke width of one batched draw call. */
    val bucketRadius: FloatArray
) {
    val size: Int get() = x.size
}

/**
 * Samples [bitmap] into a halftone field for a view of [widthPx] x [heightPx].
 *
 * The crop matches `ContentScale.Crop` with a top-centre alignment, which is what the hero uses.
 */
fun buildHalftoneField(
    bitmap: Bitmap,
    widthPx: Int,
    heightPx: Int,
    density: Float,
    safeZone: Boolean = true
): HalftoneField {
    val pitch = (Halftone.PITCH_DP * density).coerceAtLeast(2f)
    val rowHeight = pitch * Halftone.ROW_FACTOR
    val columns = ceil(widthPx / pitch).toInt() + 1
    val rows = ceil(heightPx / rowHeight).toInt() + 1
    val count = columns * rows

    val bitmapWidth = bitmap.width.coerceAtLeast(1)
    val bitmapHeight = bitmap.height.coerceAtLeast(1)
    val scale = max(widthPx.toFloat() / bitmapWidth, heightPx.toFloat() / bitmapHeight)
    val drawWidth = bitmapWidth * scale
    val drawHeight = bitmapHeight * scale
    val offsetX = (widthPx - drawWidth) / 2f
    val offsetY = 0f

    val xs = FloatArray(count)
    val ys = FloatArray(count)
    val starts = FloatArray(count * 2)
    val radii = FloatArray(count)
    val delays = FloatArray(count)
    val bucketOf = IntArray(count)
    val bucketColors = IntArray(Halftone.TOTAL_BUCKETS)
    val safeCx = widthPx * 0.5f
    val safeCy = heightPx * 0.80f
    val safeRx = widthPx * 0.34f
    val safeRy = heightPx * 0.16f
    val feather = 36f * density

    var index = 0
    for (row in 0 until rows) {
        val y = row * rowHeight
        val shift = if (row % 2 == 0) 0f else pitch * 0.5f
        for (column in 0 until columns) {
            val x = column * pitch + shift
            xs[index] = x
            ys[index] = y
            // Scatter origin: near the vertical centre, spread horizontally, deterministic per dot.
            val noise = ((row * 7349 + column * 9151) % 1000) / 1000f
            val noise2 = ((row * 1337 + column * 3571) % 1000) / 1000f
            starts[index * 2] = widthPx * (0.18f + 0.64f * noise)
            starts[index * 2 + 1] = heightPx * (0.50f + (noise2 - 0.5f) * 0.06f)

            val sourceX = ((x - offsetX) / scale).toInt().coerceIn(0, bitmapWidth - 1)
            val sourceY = ((y - offsetY) / scale).toInt().coerceIn(0, bitmapHeight - 1)
            val rgb = bitmap.getPixel(sourceX, sourceY) and 0xFFFFFF
            val coverage = halftoneCoverage(halftoneLuma(rgb))
            var diameter = halftoneDiameterDp(coverage) * density
            val attenuation = if (safeZone) safeZoneAttenuation(x, y, safeCx, safeCy, safeRx, safeRy, feather) else 1f
            diameter *= attenuation
            radii[index] = diameter * 0.5f
            val brightness = (coverage * (Halftone.BUCKETS - 1)).toInt().coerceIn(0, Halftone.BUCKETS - 1)
            val zone = if (attenuation < 0.90f) 1 else 0
            val bucket = brightness + zone * Halftone.BUCKETS
            bucketOf[index] = bucket
            bucketColors[bucket] = halftoneColor(rgb, coverage * if (zone == 1) Halftone.SAFE_ZONE_DIM else 1f)
            // Dots assemble from the middle outwards.
            val dx = (x - widthPx * 0.5f) / (widthPx * 0.5f)
            val dy = (y - heightPx * 0.5f) / (heightPx * 0.5f)
            delays[index] = (sqrt(dx * dx + dy * dy) / 1.4142f).coerceIn(0f, 1f)
            index++
        }
    }

    // Stable partition by bucket so each bucket is one contiguous array slice.
    val bucketStart = IntArray(Halftone.TOTAL_BUCKETS + 1)
    for (dot in 0 until count) bucketStart[bucketOf[dot] + 1]++
    for (bucket in 1..Halftone.TOTAL_BUCKETS) bucketStart[bucket] += bucketStart[bucket - 1]
    val cursor = bucketStart.copyOf()
    val orderedX = FloatArray(count)
    val orderedY = FloatArray(count)
    val orderedStartX = FloatArray(count)
    val orderedStartY = FloatArray(count)
    val orderedRadius = FloatArray(count)
    val orderedDelay = FloatArray(count)
    for (dot in 0 until count) {
        val slot = cursor[bucketOf[dot]]++
        orderedX[slot] = xs[dot]
        orderedY[slot] = ys[dot]
        orderedStartX[slot] = starts[dot * 2]
        orderedStartY[slot] = starts[dot * 2 + 1]
        orderedRadius[slot] = radii[dot]
        orderedDelay[slot] = delays[dot]
    }
    val bucketRadius = FloatArray(Halftone.TOTAL_BUCKETS)
    for (bucket in 0 until Halftone.TOTAL_BUCKETS) {
        var sum = 0f
        var n = 0
        for (slot in bucketStart[bucket] until bucketStart[bucket + 1]) {
            sum += orderedRadius[slot]
            n++
        }
        bucketRadius[bucket] = if (n > 0) sum / n else 0f
    }
    return HalftoneField(
        width = widthPx,
        height = heightPx,
        bucketStart = bucketStart,
        x = orderedX,
        y = orderedY,
        startX = orderedStartX,
        startY = orderedStartY,
        radius = orderedRadius,
        delay = orderedDelay,
        bucketColor = bucketColors,
        bucketRadius = bucketRadius
    )
}
