@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
package app.stak.nativeapp.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontVariation
import app.stak.nativeapp.R
import app.stak.nativeapp.data.net.text

// Both faces are variable fonts: register the requested weights explicitly instead of
// synthesizing them from a single default instance. Unbounded is the display face (section
// headings, big numbers, title fallbacks); Azeret Mono carries every piece of text. Azeret's
// default instance is Thin, so an unregistered weight would render the whole UI too light.
val DisplayFont = FontFamily(listOf(200, 300, 400, 500, 600, 700, 800, 900).map { weight ->
    Font(
        R.font.unbounded,
        weight = FontWeight(weight),
        variationSettings = FontVariation.Settings(FontVariation.weight(weight))
    )
})
val TextFont = FontFamily(listOf(200, 300, 400, 500, 600, 700, 800, 900).map { weight ->
    Font(
        R.font.azeret_mono,
        weight = FontWeight(weight),
        variationSettings = FontVariation.Settings(FontVariation.weight(weight))
    )
})
