package app.stak.nativeapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import app.stak.nativeapp.ui.theme.*
import app.stak.nativeapp.data.net.text

/** Compact film-classification stamp. Keeps the provider's actual rating, never invents one. */
@Composable fun CertificationBadge(value: String?, modifier: Modifier = Modifier) {
    val label = value?.trim()?.takeIf { it.isNotEmpty() }?.uppercase(Locale.ROOT) ?: return
    Box(modifier.testTag("certification-badge").semantics(mergeDescendants = true) {
        contentDescription = "Age rating $label"
    }.border(1.dp, Color(0xCCE7E7E2), RoundedCornerShape(4.dp))
        .padding(horizontal = 5.dp, vertical = 1.dp), contentAlignment = Alignment.Center) {
        // Same typeface as the rest of the product: the classification is a
        // stamp by its shape, not by a serif that exists nowhere else.
        Text(label, fontFamily = TextFont, fontWeight = FontWeight.Bold,
            fontSize = 9.5.sp, lineHeight = 15.sp, letterSpacing = .8.sp, color = Color(0xFFE7E7E2))
    }
}

/**
 * The hero variant: the same classification stamp, but thinner and filled so a white wordmark
 * and a bright frame cannot wash it out. Never clickable, never accent.
 */
@Composable fun HeroCertification(value: String?, modifier: Modifier = Modifier) {
    val label = value?.trim()?.takeIf { it.isNotEmpty() }?.uppercase(Locale.ROOT) ?: return
    Box(modifier.testTag("hero-certification").heightIn(min = 19.dp).semantics(mergeDescendants = true) {
        contentDescription = "Rated $label"
    }.background(Color.Black.copy(alpha = .24f), RoundedCornerShape(3.dp))
        .border(1.dp, Color.White.copy(alpha = .55f), RoundedCornerShape(3.dp))
        .padding(horizontal = 6.dp, vertical = 1.dp), contentAlignment = Alignment.Center) {
        Text(label, fontFamily = TextFont, fontWeight = FontWeight.Bold,
            fontSize = 9.sp, lineHeight = 11.sp, letterSpacing = 1.sp, color = Color.White.copy(alpha = .92f))
    }
}

/** An editable filter still has a 44dp touch target, with the same stamp inside. */
@Composable fun CertificationFilterChip(value: String, onClear: () -> Unit) {    Row(Modifier.heightIn(min = 44.dp).clickable(role = Role.Button, onClick = onClear)
        .semantics(mergeDescendants = true) { contentDescription = "Clear age rating $value" }
        .padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CertificationBadge(value)
        Icon(Lucide.X, null, tint = StakTextMuted, modifier = Modifier.size(14.dp))
    }
}
