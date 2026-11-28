package app.stak.nativeapp.ui.components

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * STAK runs in immersive mode, so the system-bar insets collapse to zero once the
 * bars are hidden. Headers and controls still need a small gap from the physical
 * screen edge (and the display cutout), and the same values must stay usable when
 * the user swipes the transient bars back in.
 */
@Composable
fun safeTopInset(min: Dp = 16.dp): Dp =
    maxOf(WindowInsets.statusBars.asPaddingValues().calculateTopPadding(), min)

@Composable
fun safeBottomInset(min: Dp = 12.dp): Dp =
    maxOf(WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(), min)
