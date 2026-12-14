package app.stak.nativeapp.ui.components


/** Separable box blur, three passes, straight ARGB channels. */
internal fun boxBlurArgb(pixels: IntArray, width: Int, height: Int, radius: Int, passes: Int = 3) {
    if (radius <= 0 || width <= 0 || height <= 0 || pixels.size < width * height) return
    val scratch = IntArray(width * height)
    repeat(passes) {
        blurLines(pixels, scratch, width, height, radius, horizontal = true)
        blurLines(scratch, pixels, width, height, radius, horizontal = false)
    }
}

private fun blurLines(
    src: IntArray,
    dst: IntArray,
    width: Int,
    height: Int,
    radius: Int,
    horizontal: Boolean
) {
    val div = 2 * radius + 1
    val lines = if (horizontal) height else width
    val length = if (horizontal) width else height
    for (line in 0 until lines) {
        var sa = 0
        var sr = 0
        var sg = 0
        var sb = 0
        fun index(position: Int) =
            if (horizontal) line * width + position.coerceIn(0, length - 1)
            else position.coerceIn(0, length - 1) * width + line
        for (offset in -radius..radius) {
            val color = src[index(offset)]
            sa += (color ushr 24) and 255
            sr += (color shr 16) and 255
            sg += (color shr 8) and 255
            sb += color and 255
        }
        for (position in 0 until length) {
            dst[index(position)] =
                (((sa / div) and 255) shl 24) or
                    (((sr / div) and 255) shl 16) or
                    (((sg / div) and 255) shl 8) or
                    ((sb / div) and 255)
            val leaving = src[index(position - radius)]
            val entering = src[index(position + radius + 1)]
            sa += ((entering ushr 24) and 255) - ((leaving ushr 24) and 255)
            sr += ((entering shr 16) and 255) - ((leaving shr 16) and 255)
            sg += ((entering shr 8) and 255) - ((leaving shr 8) and 255)
            sb += (entering and 255) - (leaving and 255)
        }
    }
}


