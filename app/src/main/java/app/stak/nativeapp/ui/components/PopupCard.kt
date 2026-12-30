package app.stak.nativeapp.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import app.stak.nativeapp.ui.theme.*

/**
 * The app's popup card: an opaque near-black surface with one hairline, rounded
 * 18 dp, entering with a short fade + scale. No blur, no glass - the same
 * surface language as the Details bars, so a popup never looks like a second app.
 *
 * Content owns its own padding; the card only supplies the surface, the width
 * cap, the dismiss scrim and the entrance.
 */
@Composable
fun PopupCard(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    widthMax: Dp = 420.dp,
    horizontalMargin: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val reduced = LocalReducedMotion.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        SmoothDialogWindow()
        val view = LocalView.current
        DisposableEffect(view) {
            val window = (view.parent as? DialogWindowProvider)?.window
            window?.setBackgroundDrawableResource(android.R.color.transparent)
            window?.setDimAmount(.62f)
            window?.setWindowAnimations(0)
            onDispose { }
        }
        var shown by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { shown = true }
        val scale by animateFloatAsState(
            if (shown || reduced) 1f else .96f,
            if (reduced) tween(0) else spring(dampingRatio = .88f, stiffness = 520f),
            label = "popup-scale"
        )
        val alpha by animateFloatAsState(if (shown || reduced) 1f else 0f, if (reduced) tween(0) else tween(StakMotion.Standard), label = "popup-alpha")
        Box(
            Modifier.fillMaxSize().clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier
                    .padding(horizontal = horizontalMargin)
                    .widthIn(max = widthMax)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .graphicsLayer {
                        scaleX = scale; scaleY = scale
                        this.alpha = alpha
                    }
                    .popupSurface(RoundedCornerShape(18.dp)),
                content = content
            )
        }
    }
}

/** A hairline divider between popup rows, matching the Details bars. */
@Composable
fun PopupDivider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .10f)))
}
