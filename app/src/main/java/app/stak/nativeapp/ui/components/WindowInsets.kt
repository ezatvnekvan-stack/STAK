package app.stak.nativeapp.ui.components

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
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
/**
 * The phone's camera band is 48 dp tall, but the visible lens ends around 34 dp, so
 * 40 dp clears it. Keeping the cap below the full cutout leaves the header on a
 * comfortable optical line instead of pushing every page a whole band lower.
 */
private val MaxTopInset = 40.dp

@Composable
fun safeTopInset(min: Dp = 16.dp): Dp =
    maxOf(
        WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
        WindowInsets.displayCutout.asPaddingValues().calculateTopPadding().coerceAtMost(MaxTopInset),
        min,
    )

@Composable
fun safeBottomInset(min: Dp = 12.dp): Dp =
    maxOf(WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(), min)
