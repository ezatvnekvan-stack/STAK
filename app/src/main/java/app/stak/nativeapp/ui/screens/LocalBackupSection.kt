package app.stak.nativeapp.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.cloud.CloudSnapshot
import app.stak.nativeapp.data.cloud.CloudSnapshotStore
import app.stak.nativeapp.data.cloud.LocalBackup
import app.stak.nativeapp.data.cloud.LocalBackupException
import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.ui.components.GlassAlertDialog
import app.stak.nativeapp.ui.components.StakButton
import app.stak.nativeapp.ui.components.StakButtonVariant
import app.stak.nativeapp.ui.components.StakLoadingProgress
import app.stak.nativeapp.ui.components.StakTextField
import app.stak.nativeapp.ui.theme.SpaceMonoFont
import app.stak.nativeapp.ui.theme.StakAccent
import app.stak.nativeapp.ui.theme.StakText
import app.stak.nativeapp.ui.theme.StakTextMuted
import kotlinx.coroutines.launch
import app.stak.nativeapp.data.net.text

/**
 * Manual encrypted backup: the same logical snapshot the optional cloud account uses,
 * written to a user-chosen file. It works without any account and restores on a fresh
 * install, which is what keeps credentials and history safe across reinstalls.
 */
@Composable
fun LocalBackupSection(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val settings = remember(context) { NativeRuntime.settings }
    val store = remember(settings) { CloudSnapshotStore(settings) }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var exportDialog by remember { mutableStateOf(false) }
    var pendingExport by remember { mutableStateOf<String?>(null) }
    var importedText by remember { mutableStateOf<String?>(null) }
    var importDialog by remember { mutableStateOf(false) }
    var importError by remember { mutableStateOf<String?>(null) }
    var pendingRestore by remember { mutableStateOf<CloudSnapshot?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(LocalBackup.MIME)) { uri ->
        val password = pendingExport
        pendingExport = null
        if (uri == null || password == null) {
            status = "Export cancelled."
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            busy = true; status = null
            try {
                LocalBackup.write(context.contentResolver, uri, store.capture().json, password.toCharArray())
                status = "Encrypted backup saved."
            } catch (error: LocalBackupException) {
                status = error.message
            } catch (error: Throwable) {
                status = "The backup could not be saved."
            } finally {
                busy = false
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true; status = null
            try {
                importedText = LocalBackup.read(context.contentResolver, uri)
                importError = null
                importDialog = true
            } catch (error: LocalBackupException) {
                status = error.message
            } catch (error: Throwable) {
                status = "The backup file could not be read."
            } finally {
                busy = false
            }
        }
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("LOCAL BACKUP", fontFamily = SpaceMonoFont, fontSize = 10.sp, letterSpacing = 1.4.sp, color = StakTextMuted)
        Text(
            "Save an encrypted file with your settings, credentials, watchlist and viewing data. It needs the password you choose here and restores on any device — no account required.",
            fontFamily = SpaceMonoFont, fontSize=11.5.sp, lineHeight = 19.sp, color = StakTextMuted
        )
        StakButton("Export data", { exportDialog = true }, Modifier.fillMaxWidth().testTag("backup-export"), enabled = !busy)
        StakButton("Import data", { importLauncher.launch(arrayOf(LocalBackup.MIME, "application/octet-stream", "text/plain")) }, Modifier.fillMaxWidth().testTag("backup-import"), variant = StakButtonVariant.Ghost, enabled = !busy)
        if (busy) StakLoadingProgress()
        status?.let { message -> Text(message, fontFamily = SpaceMonoFont, fontSize=11.sp, lineHeight = 18.sp, color = StakText) }
    }

    if (exportDialog) {
        BackupPasswordDialog(
            title = "Backup password",
            explanation = "The file is encrypted with this password. It is not stored anywhere — without it the backup cannot be restored.",
            confirmLabel = "Choose file",
            repeats = true,
            onDismiss = { exportDialog = false },
            onSubmit = { password ->
                exportDialog = false
                pendingExport = password
                exportLauncher.launch("stak-backup-${java.time.LocalDate.now()}.json")
            }
        )
    }

    if (importDialog) {
        BackupPasswordDialog(
            title = "Restore password",
            explanation = "Enter the password that was used when this backup was exported.",
            confirmLabel = "Open backup",
            repeats = false,
            externalError = importError,
            onDismiss = { importDialog = false; importedText = null; importError = null },
            onSubmit = { password ->
                val text = importedText
                if (text == null) {
                    importDialog = false
                } else scope.launch {
                    busy = true; status = null; importError = null
                    try {
                        pendingRestore = LocalBackup.decode(text, password.toCharArray())
                        importDialog = false
                        importedText = null
                    } catch (error: LocalBackupException) {
                        importError = error.message
                    } catch (error: Throwable) {
                        importError = "This backup could not be opened."
                    } finally {
                        busy = false
                    }
                }
            }
        )
    }

    pendingRestore?.let { snapshot ->
        GlassAlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text("Restore this backup?") },
            text = { Text("Settings, saved titles, viewing data and credentials on this device will be replaced by the backup. This cannot be undone.") },
            confirmButton = {
                StakButton("Restore", {
                    pendingRestore = null
                    scope.launch {
                        busy = true
                        try {
                            store.restore(snapshot) {}
                            restartAfterRestore(context)
                        } catch (error: Throwable) {
                            status = "The backup could not be restored."
                            busy = false
                        }
                    }
                }, variant = StakButtonVariant.Destructive, enabled = !busy)
            },
            dismissButton = { StakButton("Cancel", { pendingRestore = null }, variant = StakButtonVariant.Ghost) }
        )
    }
}

@Composable
private fun BackupPasswordDialog(
    title: String,
    explanation: String,
    confirmLabel: String,
    repeats: Boolean,
    externalError: String? = null,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var password by remember { mutableStateOf("") }
    var repeated by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val shownError = error ?: externalError
    fun submit() {
        if (password.length < 8) { error = "Use at least 8 characters."; return }
        if (repeats && password != repeated) { error = "The passwords do not match."; return }
        error = null
        onSubmit(password)
    }
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(explanation, fontFamily = SpaceMonoFont, fontSize=11.sp, lineHeight = 17.sp, color = StakTextMuted)
                StakTextField(password, { password = it; error = null }, "Password", secret = true, keyboardType = KeyboardType.Password)
                if (repeats) StakTextField(repeated, { repeated = it; error = null }, "Repeat password", secret = true, keyboardType = KeyboardType.Password)
                shownError?.let { Text(it, fontFamily = SpaceMonoFont, fontSize=11.sp, lineHeight = 17.sp, color = StakAccent) }
            }
        },
        confirmButton = { StakButton(confirmLabel, ::submit) },
        dismissButton = { StakButton("Cancel", onDismiss, variant = StakButtonVariant.Ghost) }
    )
}

/** Reloads every model with the restored data, mirroring the cloud restore path. */
private fun restartAfterRestore(context: Context) {
    generateSequence(context) { (it as? ContextWrapper)?.baseContext?.takeUnless { base -> base === it } }
        .filterIsInstance<Activity>().firstOrNull()?.let { activity ->
            (activity as? androidx.activity.ComponentActivity)?.viewModelStore?.clear()
            activity.intent.putExtra("stak_data_restored", true)
            activity.recreate()
        }
}
