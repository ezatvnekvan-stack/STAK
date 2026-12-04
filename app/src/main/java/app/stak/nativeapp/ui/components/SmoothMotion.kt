package app.stak.nativeapp.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider

val LocalReducedMotion=staticCompositionLocalOf{false}

/**
 * One motion scale for the whole app. Every animation takes its duration from here, so a timing
 * change is one edit instead of forty. Do not pass a bare number to `tween`: the
 * `MotionBudgetTest` fails when a hardcoded duration appears outside this object.
 */
object StakMotion {
    /** Press, chip focus, small fades. */
    const val Quick = 120
    /** Dialogs, visibility changes, field focus, most layout animation. */
    const val Standard = 200
    /** Sheets, reveals, morphs, chart bars. */
    const val Slow = 320
    /** Pager settle and the hero card turn. */
    const val Hero = 620
    /** Ring and progress growth. */
    const val Progress = 700
    /** Ambient colour crossfades. */
    const val Ambient = 900
    /** Shimmer loop. */
    const val Loop = 1100
    /** Loading sweep loop. */
    const val Loading = 1300
    /** Hero autoplay interval. */
    const val Autoplay = 9_000
    /** The poster's slow drift and the hero glow pulse. */
    const val Breath = 7_000
    /** Backdrop and projector drift loops (the only long-running values). */
    const val DriftShort = 6_000
    const val DriftMid = 12_000
    const val DriftLong = 24_000
    const val DriftMax = 32_000
    const val Atmosphere = Ambient
    val Ease = FastOutSlowInEasing
}

data class PressMotion(val source:MutableInteractionSource,val scale:State<Float>)
@Composable fun rememberPressMotion(enabled:Boolean=true):PressMotion {
    val source=remember{MutableInteractionSource()}
    val pressed by source.collectIsPressedAsState()
    val scale=animateFloatAsState(if(pressed&&enabled&&!LocalReducedMotion.current).975f else 1f,if(LocalReducedMotion.current)snap() else spring(dampingRatio=.95f,stiffness=1000f),label="press")
    return PressMotion(source,scale)
}
fun Modifier.pressMotion(motion:PressMotion)=graphicsLayer{scaleX=motion.scale.value;scaleY=motion.scale.value}
@Composable fun LazyItemScope.stakItemMotion():Modifier {
    val reduced=LocalReducedMotion.current
    return Modifier.animateItem(fadeInSpec=if(reduced)null else tween(StakMotion.Quick),placementSpec=if(reduced)null else spring(dampingRatio=1f,stiffness=500f),fadeOutSpec=if(reduced)null else tween(StakMotion.Quick))
}
@Composable fun LazyGridItemScope.stakItemMotion():Modifier {
    val reduced=LocalReducedMotion.current
    return Modifier.animateItem(fadeInSpec=if(reduced)null else tween(StakMotion.Quick),placementSpec=if(reduced)null else spring(dampingRatio=1f,stiffness=500f),fadeOutSpec=if(reduced)null else tween(StakMotion.Quick))
}
@Composable fun SmoothDialogWindow(){
    PauseCinematicMotion()
    val view=LocalView.current
    DisposableEffect(view){
        val window=(view.parent as? DialogWindowProvider)?.window
        if(window!=null&&android.os.Build.VERSION.SDK_INT>=android.os.Build.VERSION_CODES.P){
            // Dialogs are separate windows: they need the same cutout/edge-to-edge setup
            // as the activity, otherwise a cutout-height band stays opaque above them.
            window.attributes=window.attributes.apply{layoutInDisplayCutoutMode=android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES}
        }
        window?.decorView?.post{app.stak.nativeapp.performance.requestSmoothDisplay(window);androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window,false);androidx.core.view.WindowCompat.getInsetsController(window,window.decorView).apply{isAppearanceLightStatusBars=false;isAppearanceLightNavigationBars=false;systemBarsBehavior=androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE;hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())}}
        onDispose{}
    }
}

@Composable fun Modifier.premiumEntrance():Modifier {
    val reduced=LocalReducedMotion.current
    val amount=remember{Animatable(if(reduced)1f else 0f)}
    LaunchedEffect(reduced){if(reduced)amount.snapTo(1f) else amount.animateTo(1f,tween(StakMotion.Standard,easing=StakMotion.Ease))}
    return graphicsLayer{alpha=amount.value;translationY=12f*density*(1f-amount.value);scaleX=.975f+.025f*amount.value;scaleY=scaleX}
}
