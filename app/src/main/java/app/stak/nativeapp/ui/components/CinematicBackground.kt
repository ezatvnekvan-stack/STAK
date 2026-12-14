package app.stak.nativeapp.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.SystemClock
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.nestedscroll.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.collect
import kotlin.math.*

class CinematicMotion {
    var scrolling by mutableStateOf(false);private set
    var dialogs by mutableIntStateOf(0)
    private var lastScroll=0L
    val busy:Boolean get()=scrolling||dialogs>0
    fun scrolled(){lastScroll=SystemClock.uptimeMillis();if(!scrolling)scrolling=true}
    fun settle(){if(SystemClock.uptimeMillis()-lastScroll>140)scrolling=false}
    val connection=object:NestedScrollConnection{
        override fun onPostScroll(consumed:Offset,available:Offset,source:NestedScrollSource):Offset{if(consumed!=Offset.Zero)scrolled();return Offset.Zero}
    }
}
val LocalCinematicMotion=staticCompositionLocalOf<CinematicMotion?>{null}
val LocalCinematicPalette=staticCompositionLocalOf<MutableState<String?>?>{null}
val LocalCinematicHome=staticCompositionLocalOf{false}
val LocalCinematicEnabled=staticCompositionLocalOf{true}
@Composable fun rememberCinematicMotion():CinematicMotion {
    val state=remember{CinematicMotion()}
    LaunchedEffect(state){snapshotFlow{state.scrolling}.filter{it}.collect{while(state.scrolling){delay(160);state.settle()}}}
    return state
}
@Composable fun PauseCinematicMotion(){
    val state=LocalCinematicMotion.current
    DisposableEffect(state){state?.let{it.dialogs++};onDispose{state?.let{it.dialogs--}}}
}
/** One reusable soft texture, tinted and translated on the GPU; no per-frame blur. */
private val softLight:ImageBitmap by lazy {
    val bitmap=Bitmap.createBitmap(256,256,Bitmap.Config.ARGB_8888)
    val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    val stops=FloatArray(24){it/23f}
    val colors=IntArray(24){i->android.graphics.Color.argb((255*(exp(-5f*stops[i]*stops[i])-exp(-5f))/(1-exp(-5f))).toInt().coerceIn(0,255),255,255,255)}
    paint.shader=RadialGradient(128f,128f,128f,colors,stops,Shader.TileMode.CLAMP)
    Canvas(bitmap).drawRect(0f,0f,256f,256f,paint)
    bitmap.asImageBitmap()
}
private class LightPhase(var value:Float=.22f)
