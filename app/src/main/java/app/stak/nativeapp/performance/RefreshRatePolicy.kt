package app.stak.nativeapp.performance

import android.os.Build
import android.view.Window

data class DisplayChoice(val id: Int, val width: Int, val height: Int, val hz: Float)

/**
 * The highest refresh rate at the display's current resolution. Never another resolution:
 * chasing Hz by changing the panel mode would resize the whole UI.
 */
fun preferredSmoothMode(modes: List<DisplayChoice>, width: Int, height: Int): DisplayChoice? {
    val same = modes.filter { it.width == width && it.height == height && it.hz.isFinite() && it.hz > 0 }
    return same.maxByOrNull { it.hz }
}

/**
 * Asks the display for the highest refresh rate it supports, or clears the request when the
 * setting is off. The system still decides; some OEMs only honour this on their high-refresh
 * list, and a static screen may still drop on an adaptive panel.
 */
fun requestSmoothDisplay(window: Window, enabled: Boolean = true) {
    val display = window.decorView.display ?: return
    val current = display.mode
    val attributes = window.attributes

    if (!enabled) {
        if (attributes.preferredRefreshRate == 0f && attributes.preferredDisplayModeId == 0) return
        attributes.preferredRefreshRate = 0f
        attributes.preferredDisplayModeId = 0
        window.attributes = attributes
        app.stak.nativeapp.data.StakLog.d("display", "refresh request cleared, display ${"%.1f".format(display.refreshRate)} Hz")
        return
    }

    val choice = preferredSmoothMode(
        display.supportedModes.map { DisplayChoice(it.modeId, it.physicalWidth, it.physicalHeight, it.refreshRate) },
        current.physicalWidth,
        current.physicalHeight
    ) ?: return

    // Window carries no frame-rate call itself; the mode id and the refresh hint on the
    // window attributes are what the display manager reads. API 34 deprecated the mode id for
    // this purpose, so there the refresh hint alone does the work.
    val modeId = if (Build.VERSION.SDK_INT >= 34) 0 else choice.id
    if (attributes.preferredDisplayModeId != modeId || kotlin.math.abs(attributes.preferredRefreshRate - choice.hz) >= .1f) {
        attributes.preferredDisplayModeId = modeId
        attributes.preferredRefreshRate = choice.hz
        window.attributes = attributes
    }

    app.stak.nativeapp.data.StakLog.d(
        "display",
        "requested ${"%.1f".format(choice.hz)} Hz, display now ${"%.1f".format(display.refreshRate)} Hz"
    )
}
