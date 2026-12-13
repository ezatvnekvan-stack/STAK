package app.stak.nativeapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import app.stak.nativeapp.ui.theme.DisplayFont
import app.stak.nativeapp.ui.theme.StakStamp
import app.stak.nativeapp.ui.theme.StakStampInk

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
            .padding(horizontal = 5.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            fontFamily = DisplayFont,
            fontWeight = FontWeight.Black,
            fontSize = size,
            lineHeight = size * 1.28f,
            letterSpacing = .4.sp,
            color = StakStampInk,
            maxLines = 1,
            softWrap = false
        )
    }
}
