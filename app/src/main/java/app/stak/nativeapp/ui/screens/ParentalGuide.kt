package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.ParentalCategory
import app.stak.nativeapp.data.ParentalGuide
import app.stak.nativeapp.ui.components.LocalReducedMotion
import app.stak.nativeapp.ui.components.StakMotion
import app.stak.nativeapp.ui.theme.*

/**
 * Severity is the one place a colour is allowed to speak: none is grey, mild green, moderate
 * amber and severe the accent. Nothing else on the page uses those tones for this data.
 */
internal fun parentalLevelColor(category: ParentalCategory, severe: Boolean = false): Color = when {
    category.score <= 0 -> StakTextFaint
    category.score >= 4 -> StakAccent
    category.score >= 3 -> StakWarning
    else -> StakSuccess
}

/** A quiet spec-line entry: the guide is one tap away, never a section on the page. */
@Composable internal fun ParentalGuideEntry(guide: ParentalGuide, onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onOpen)
            .padding(horizontal = 2.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "PARENTAL GUIDE", fontFamily = TextFont, fontSize = 8.5.sp, letterSpacing = .9.sp,
            color = StakTextMuted
        )
        Spacer(Modifier.weight(1f))
        guide.age?.let {
            Text("$it+", fontFamily = TextFont, fontSize = 9.sp, letterSpacing = .4.sp, color = StakTextSoft)
            Spacer(Modifier.width(8.dp))
        }
        Icon(Lucide.ChevronRight, null, Modifier.size(12.dp), tint = StakTextMuted.copy(alpha = .8f))
    }
}

/** The guide itself: monochrome type, the level colour only on the ticks and the level word. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun ParentalGuideSheet(guide: ParentalGuide, onDismiss: () -> Unit) {
    val reduced = LocalReducedMotion.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StakSurface,
        contentColor = StakText,
        dragHandle = null
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 22.dp, bottom = 28.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "PARENTAL GUIDE", Modifier.weight(1f),
                    fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp,
                    letterSpacing = .2.sp, color = StakText
                )
                guide.age?.let {
                    Box(
                        Modifier.clip(RoundedCornerShape(4.dp)).background(StakSurface2)
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text("$it+", fontFamily = TextFont, fontSize = 10.sp, color = StakTextSoft)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                guide.source?.let { sourceLabel(it) } ?: "",
                fontFamily = TextFont, fontSize = 9.sp, letterSpacing = .8.sp, color = StakTextFaint
            )
            Spacer(Modifier.height(14.dp))
            guide.categories.forEachIndexed { index, category ->
                val color = parentalLevelColor(category)
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        category.label.uppercase(), Modifier.weight(1f),
                        fontFamily = TextFont, fontSize = 9.5.sp, letterSpacing = .9.sp, color = StakTextSoft
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        repeat(5) { tick ->
                            Box(
                                Modifier.size(5.dp).clip(RoundedCornerShape(50)).background(
                                    if (tick < category.score) color else Color.White.copy(alpha = .14f)
                                )
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        category.level.uppercase().ifBlank { "RATED" },
                        Modifier.width(64.dp),
                        fontFamily = TextFont, fontSize = 8.5.sp, letterSpacing = .7.sp, color = color,
                        textAlign = androidx.compose.ui.text.style.TextAlign.End
                    )
                }
                category.summary?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        it, Modifier.padding(bottom = 10.dp, end = 74.dp),
                        fontFamily = TextFont, fontSize = 10.5.sp, lineHeight = 17.sp, color = StakTextMuted
                    )
                }
                if (index < guide.categories.lastIndex) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .07f)))
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "Parental guidance from Common Sense Media via MDBList.",
                fontFamily = TextFont, fontSize = 8.5.sp, lineHeight = 14.sp, color = StakTextFaint
            )
        }
    }
}

private fun sourceLabel(source: String): String = when (source.lowercase()) {
    "csm", "commonsense", "commonsensemedia" -> "COMMON SENSE MEDIA"
    else -> source.uppercase()
}
