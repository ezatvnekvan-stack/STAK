package app.stak.nativeapp.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import coil.request.ImageRequest
import coil.request.SuccessResult
import android.graphics.drawable.BitmapDrawable
import app.stak.nativeapp.ui.theme.StakSurface2
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.LinkedHashMap

/** Small quantized histogram; never scans full artwork or runs in a draw callback. */
fun artworkTint(pixels:IntArray):Int {
    val bins=mutableMapOf<Int,Double>()
    for(pixel in pixels){
        if((pixel ushr 24)<160)continue
        val r=(pixel shr 16)and 255;val g=(pixel shr 8)and 255;val b=pixel and 255
        val max=maxOf(r,g,b);val min=minOf(r,g,b);val saturation=if(max==0)0.0 else (max-min).toDouble()/max
        val luminance=(r*.2126+g*.7152+b*.0722)/255
        if(luminance<.09||luminance>.88||saturation<.16)continue
        val key=((r/32)shl 6)or((g/32)shl 3)or(b/32)
        bins[key]=(bins[key] ?: 0.0)+.3+saturation
    }
    val key=bins.maxByOrNull{it.value}?.key ?: return 0xFF566273.toInt()
    return (0xFF000000.toInt() or ((((key shr 6)and 7)*32+16)shl 16) or ((((key shr 3)and 7)*32+16)shl 8) or ((key and 7)*32+16))
}
private val paletteCache=object:LinkedHashMap<String,Int>(160,.75f,true){override fun removeEldestEntry(eldest:MutableMap.MutableEntry<String,Int>?)=size>160}

private suspend fun loadArtworkTint(context:android.content.Context,artwork:String):Int? {
    if(artwork.isBlank())return null
    synchronized(paletteCache){paletteCache[artwork]}?.let{return it}
    return try{
        val result=coil.Coil.imageLoader(context).execute(ImageRequest.Builder(context).data(artwork).size(48,48).allowHardware(false).build())
        val bitmap=((result as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap ?: return null
        val tint=withContext(Dispatchers.Default){
            val small=android.graphics.Bitmap.createScaledBitmap(bitmap,48,48,true)
            val pixels=IntArray(2304);small.getPixels(pixels,0,48,0,0,48,48)
            val chosen=artworkTint(pixels)
            if(small!==bitmap)small.recycle()
            chosen
        }
        synchronized(paletteCache){paletteCache[artwork]=tint}
        tint
    }catch(cancelled:kotlinx.coroutines.CancellationException){throw cancelled}catch(_:Exception){null}
}

@Composable fun rememberArtworkTint(artwork:String?):State<Color> {
    val context=LocalContext.current
    val target by produceState(Color(0xFF566273),artwork){
        value=Color(0xFF566273)
        loadArtworkTint(context,artwork.orEmpty())?.let{value=Color(it)}
    }
    return animateColorAsState(target,if(LocalReducedMotion.current)snap() else tween(StakMotion.Atmosphere,easing=StakMotion.Ease),label="artwork-atmosphere")
}

/** Cached dominant colour for a poster/backdrop placeholder: no per-card animation. */
@Composable fun rememberPosterTint(artwork:String?):Color {
    val context=LocalContext.current
    val cached=artwork?.let{key->synchronized(paletteCache){paletteCache[key]}}
    val target by produceState(cached?.let{Color(it)} ?: StakSurface2,artwork){
        if(cached!=null){value=Color(cached);return@produceState}
        loadArtworkTint(context,artwork.orEmpty())?.let{value=Color(it)}
    }
    return target
}

/**
 * How bright the hero field may ever get. The field is a radial glow over the near-black page, so a
 * pale poster used to wash the top of Home out; the ceiling holds every tint at or below this
 * relative luminance.
 */
const val HeroFieldMaxLuminance=0.20f

/**
 * The hero field colour for a poster tint: dark enough to sit on the app background, still the
 * poster's own hue. Artwork already at or under the ceiling passes through untouched; a bright one
 * is scaled by one factor on every channel, so red stays red instead of turning grey.
 */
fun heroFieldTint(tint:Color,maxLuminance:Float=HeroFieldMaxLuminance):Color{
    val luminance=.2126f*tint.red+.7152f*tint.green+.0722f*tint.blue
    if(luminance<=maxLuminance)return tint
    val k=maxLuminance/luminance
    return Color(tint.red*k,tint.green*k,tint.blue*k,tint.alpha)
}
val LocalTitleSurface=staticCompositionLocalOf{StakSurface2}
