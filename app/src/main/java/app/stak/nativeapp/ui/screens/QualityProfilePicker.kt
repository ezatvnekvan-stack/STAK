package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.settings.QualityChoice
import app.stak.nativeapp.data.settings.QualityProfileDocument
import app.stak.nativeapp.data.settings.QualityProfiles
import app.stak.nativeapp.data.settings.QualityPresets
import app.stak.nativeapp.data.settings.summary
import app.stak.nativeapp.data.settings.warnings
import app.stak.nativeapp.ui.components.StakButton
import app.stak.nativeapp.ui.components.StakButtonVariant
import app.stak.nativeapp.ui.components.StakChip
import app.stak.nativeapp.ui.theme.*
import app.stak.nativeapp.data.net.text

/**
 * Auto-add starts from a named profile: pick one, or open the details for a
 * one-off change. The profiles themselves live in Settings → Quality profiles,
 * so a follow can never silently drift from what the user saved.
 */
@Composable fun QualityProfilePicker(
    choice: QualityChoice,
    onChange: (QualityChoice) -> Unit,
    kind: String,
    seasons: List<Int> = emptyList(),
    onManageProfiles: () -> Unit,
    refreshKey: Int = 0
) {
    val names = remember(refreshKey) { QualityProfiles.saved().map { it.name } }
    val selected = remember(choice, refreshKey) { QualityProfiles.nameFor(choice) }
    // Only the user's own profiles are offered; the built-in presets are gone.
    val ordered = remember(names, selected) { if (selected in names) names else names }
    var details by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        QLabel("Quality profile")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (ordered.isEmpty()) {
                StakChip("Default", true, {})
            } else {
                ordered.forEach { name ->
                    StakChip(name, selected == name, {
                        onChange(QualityProfiles.applyProfile(name, choice))
                        details = false
                    })
                }
                if (selected == QualityProfileDocument.CUSTOM) StakChip(QualityProfileDocument.CUSTOM, true, {})
            }
        }
        if (!details) {
            Text(choice.summary(kind), fontFamily = SpaceMonoFont, fontSize=11.sp, lineHeight = 18.sp, color = StakText)
            choice.warnings().forEach { warning ->
                Text("⚠ $warning", fontFamily = SpaceMonoFont, fontSize=10.5.sp, lineHeight = 16.sp, color = StakAccent)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StakButton(
                if (details) "Hide details" else "Customise for this title",
                { details = !details }, compact = true, variant = StakButtonVariant.Ghost
            )
            StakButton("Manage profiles", onManageProfiles, compact = true, variant = StakButtonVariant.Ghost)
        }
        if (details) QualitySettingsUi(choice, onChange, kind, seasons, showPresets = false)
    }
}
