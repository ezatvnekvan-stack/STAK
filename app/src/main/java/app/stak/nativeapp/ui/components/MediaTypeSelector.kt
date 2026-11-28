package app.stak.nativeapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.ui.theme.*
import app.stak.nativeapp.data.net.text

/**
 * Content-type filters as the app's one glass segment bar: hairline dividers,
 * 8.5 sp uppercase labels and a white underline on the selected cell. The same
 * surface as the library section bar and the Details action bars.
 */
@Composable fun MediaTypeSelector(
    options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier.fillMaxWidth().selectableGroup().testTag("media-type-selector").glassSurface(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEachIndexed { index, (id, label) ->
            if (index > 0) GlassBarDivider()
            val active = selected == id
            Box(
                Modifier.weight(1f).height(38.dp)
                    .selectable(active, role = Role.RadioButton, onClick = { onSelect(id) })
                    .testTag("media-type-$id"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label.uppercase(), fontFamily = SpaceMonoFont,
                    fontSize = 8.5.sp, letterSpacing = .8.sp,
                    color = if (active) StakText else StakTextMuted,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Box(
                    Modifier.align(Alignment.BottomCenter).width(22.dp).height(2.dp)
                        .background(if (active) StakText else Color.Transparent)
                )
            }
        }
    }
}
