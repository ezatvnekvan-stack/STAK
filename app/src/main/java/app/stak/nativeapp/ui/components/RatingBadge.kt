package app.stak.nativeapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import app.stak.nativeapp.ui.theme.DisplayFont
import app.stak.nativeapp.ui.theme.StakStamp
import app.stak.nativeapp.ui.theme.StakStampInk
import app.stak.nativeapp.ui.theme.StakText

/**
 * The rating face. A personal build may drop `assets/fonts/rating_personal.ttf` in (it is
 * git-ignored on purpose), and the stamp uses it; without the file the bundled Unbounded stays,
 * so a fresh checkout compiles and renders exactly as before.
 */
@Composable
private fun ratingFontFamily(): FontFamily {
    val assets = LocalContext.current.assets
    return remember(assets) {
        val path = "fonts/rating_personal.ttf"
        val present = runCatching { assets.open(path).close(); true }.getOrDefault(false)
        if (!present) return@remember DisplayFont
        runCatching {
            FontFamily(Font(path = path, assetManager = assets, weight = FontWeight.Black))
        }.getOrDefault(DisplayFont)
    }
}

/**
 * The one age-rating mark of the product. The default is a hairline box around near-white
 * letters: over a poster the outline reads as a classification without becoming a white sticker.
 * `filled` switches to the solid off-white plate with dark ink, used by the Details ticker card.
 * `scrim` adds a faint dark backing for the hero, where the artwork behind it can be bright.
 *
 * The mark is deliberately not the accent: a rating is information, not state.
 */
@Composable
fun StakRatingBadge(
    value: String?,
    size: TextUnit = 9.sp,
    scrim: Boolean = false,
    filled: Boolean = false,
    modifier: Modifier = Modifier
) {
    val label = value?.trim()?.takeIf { it.isNotEmpty() }?.uppercase(Locale.ROOT) ?: return
    val shape = RoundedCornerShape(3.dp)
    Box(
        modifier
            .testTag("rating-badge")
            .semantics(mergeDescendants = true) { contentDescription = "Age rating $label" }
            .clip(shape)
            .background(
                when {
                    filled -> StakStamp
                    scrim -> Color.Black.copy(alpha = .22f)
                    else -> Color.Transparent
                }
            )
            .then(
                if (filled) Modifier
                else Modifier.border(1.dp, Color.White.copy(alpha = .45f), shape)
            )
            .padding(horizontal = if (filled) 6.dp else 5.dp, vertical = if (filled) 2.dp else 1.5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            fontFamily = ratingFontFamily(),
            fontWeight = FontWeight.Black,
            fontSize = size,
            // The box hugs the letters: the face has a 0.70 em cap height, so a taller line box
            // would leave an empty band inside the outline.
            lineHeight = size * 1.06f,
            letterSpacing = .8.sp,
            color = if (filled) StakStampInk else StakText,
            maxLines = 1,
            softWrap = false
        )
    }
}
