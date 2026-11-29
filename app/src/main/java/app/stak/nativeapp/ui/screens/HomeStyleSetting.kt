package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.settings.SettingsStore
import app.stak.nativeapp.ui.theme.*

/**
 * Home style switch: the library wall (new) or the classic hero + shelves.
 *
 * Stored in `SettingsStore.homeStyle`, so the wall survives restarts, updates and backup restores.
 */
@Composable
fun HomeStyleSetting(settings: SettingsStore = NativeRuntime.settings) {
    var style by remember { mutableStateOf(parseHomeStyle(settings.homeStyle)) }
    Column(
        Modifier.fillMaxWidth()
            .background(StakCardTint, RoundedCornerShape(16.dp))
            .border(1.dp, StakHairline, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("Home style", fontFamily = DotoFont, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = StakText)
            Text(
                if (style == "wall") "Library wall" else "Classic shelves",
                fontFamily = SpaceMonoFont, fontSize = 11.sp, color = StakTextMuted
            )
        }
        StakSegments(
            options = listOf("wall" to "Wall", "classic" to "Classic"),
            selected = style,
            onSelect = { picked -> style = picked; settings.homeStyle = picked }
        )
        Text(
            if (style == "wall")
                "Your library as one poster wall: a continue insert, the Coming band after the third row, and long-press to expand a title in place. No hero, no shelves."
            else
                "The rotating hero and the curated shelves: Up next, Coming up, Most anticipated, For you and Trending. Use this for discovery on the home screen.",
            fontFamily = SpaceMonoFont, fontSize = 10.5.sp, lineHeight = 17.sp, color = StakTextMuted
        )
    }
}
