package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.library.ServerSelfTest
import app.stak.nativeapp.ui.components.GlassAlertDialog
import app.stak.nativeapp.ui.components.StakButton
import app.stak.nativeapp.ui.theme.DotoFont
import app.stak.nativeapp.ui.theme.SpaceMonoFont
import app.stak.nativeapp.ui.theme.StakAccent
import app.stak.nativeapp.ui.theme.StakSuccess
import app.stak.nativeapp.ui.theme.StakText
import app.stak.nativeapp.ui.theme.StakTextMuted
import app.stak.nativeapp.data.net.text

/** Plain-language result of the STAK Server's own connectivity checks. */
@Composable
internal fun ServerSelfTestDialog(result: ServerSelfTest, onDismiss: () -> Unit) {
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Server self-test", fontFamily = DotoFont, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = StakText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                result.checks.forEach { check ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                        Text(
                            if (check.ok) "OK" else "FAIL",
                            fontFamily = SpaceMonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            color = if (check.ok) StakSuccess else StakAccent,
                            modifier = Modifier.width(32.dp)
                        )
                        Column(Modifier.weight(1f)) {
                            Text(check.label, fontFamily = SpaceMonoFont, fontSize = 11.5.sp, color = StakText)
                            if (check.detail.isNotBlank()) {
                                Text(check.detail, fontFamily = SpaceMonoFont, fontSize = 10.5.sp, lineHeight = 16.sp, color = StakTextMuted)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { StakButton("Close", onDismiss) }
    )
}
