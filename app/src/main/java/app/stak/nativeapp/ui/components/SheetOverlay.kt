package app.stak.nativeapp.ui.components

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The flexible bottom sheet lives in its own popup window, which the system still
 * insets below the status bar even when the bars are hidden. That leaves a bright
 * band above the sheet's dim layer, so the activity paints the same dim over the
 * reserved band while a sheet is open.
 */
class SheetOverlayState {
    var open by mutableStateOf(false)
}

val LocalSheetOverlay = compositionLocalOf { SheetOverlayState() }
