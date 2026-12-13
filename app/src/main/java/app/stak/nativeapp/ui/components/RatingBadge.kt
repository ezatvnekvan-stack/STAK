package app.stak.nativeapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
 * The one age-rating mark of the product: a solid off-white plate with near-black display letters.
 * It is used for every classification (facts line, hero, Details, parental guide, filters) so the
 * stamp reads the same everywhere and never has to compete with a hairline outline.
 *
 * The plate is deliberately not the accent: a rating is information, not state.
 */
@Composable
fun StakRatingBadge(
    value: String?,
    size: TextUnit = 9.sp,
    modifier: Modifier = Modifier
) {
    val label = value?.trim()?.takeIf { it.isNotEmpty() }?.uppercase(Locale.ROOT) ?: return
    Box(
        modifier
            .testTag("rating-badge")
            .semantics(mergeDescendants = true) { contentDescription = "Age rating $label" }
            .clip(RoundedCornerShape(2.dp))
            .background(StakStamp)
            .padding(horizontal = 5.dp, vertical = 1.5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            fontFamily = ratingFontFamily(),
            fontWeight = FontWeight.Black,
            fontSize = size,
            // The plate hugs the letters: the personal face has a 0.70 em cap height, so a line box
            // much taller than the text would leave a band of empty white above and below.
            lineHeight = size * 1.06f,
            letterSpacing = .3.sp,
            color = StakStampInk,
            maxLines = 1,
            softWrap = false
        )
    }
}
