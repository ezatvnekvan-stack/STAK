package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.settings.SettingsStore
import app.stak.nativeapp.ui.theme.*

/**
 * The PROJEKTOR hero switch.
 *
 * Kept as its own row so the Appearance section stays a list of decisions, not a wall of copy. The
 * choice is stored in `SettingsStore.projectorHero`; the home hero reads it once per composition, so
 * switching it here and going back is enough.
 */
@Composable
fun ProjectorHeroSetting(settings: SettingsStore = NativeRuntime.settings) {
    var enabled by remember { mutableStateOf(settings.projectorHero) }
    Column(
        Modifier.fillMaxWidth()
            .background(StakCardTint, RoundedCornerShape(16.dp))
            .border(1.dp, StakHairline, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Projector hero", fontFamily = DotoFont, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, fontSize = 15.sp, color = StakText)
                Text(
                    if (enabled) "Artwork drawn as printer dots" else "Classic photograph",
                    fontFamily = SpaceMonoFont, fontSize = 11.sp, color = StakTextMuted
                )
            }
            Switch(enabled, { value -> enabled = value; settings.projectorHero = value })
        }
        Text(
            "The home artwork becomes a halftone dot field: it assembles when a new title appears, then breathes with a fine print grain. Turn it off for the plain picture.",
            fontFamily = SpaceMonoFont, fontSize = 10.5.sp, lineHeight = 17.sp, color = StakTextMuted
        )
    }
}
