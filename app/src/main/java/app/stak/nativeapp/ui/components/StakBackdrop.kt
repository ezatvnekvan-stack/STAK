package app.stak.nativeapp.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/**
 * The one background tint the shell can show. Home sets it from the hero
 * artwork (the same pipeline Details uses) and clears it when it goes away;
 * every other screen keeps the plain dot grid.
 */
object BackdropTint {
    var tint: Color? by mutableStateOf(null)
}

/**
 * The app-wide background: the sparse dot grid, tinted only when a screen has a
 * single artwork to take the colour from. Static on purpose - one draw per
 * frame change, never a continuous animation behind a whole screen.
 */
@Composable
fun StakBackdrop(modifier: Modifier = Modifier) {
    DetailBackdrop(tint = BackdropTint.tint ?: Color.Transparent, paused = true, modifier = modifier)
}
