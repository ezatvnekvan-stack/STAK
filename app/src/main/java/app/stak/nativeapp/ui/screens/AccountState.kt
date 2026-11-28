package app.stak.nativeapp.ui.screens

/**
 * The copy and the green/red state of the settings connection rows.
 *
 * `AccountScreen` used to build these strings inline in three places, which made the wording easy to
 * drift (`No key` on the card, `Not verified` in the row). They live here now, with `AccountStateTest`.
 */
data class AccountConnectionRow(val detail: String, val ok: Boolean)

/** The TorBox card summary in the settings index. */
fun torboxCardSummary(key: String): String = if (key.isBlank()) "No key" else "Key saved"

/** The TorBox row under Connections. A saved key is not a verified account, hence the wording. */
fun torboxConnectionRow(key: String): AccountConnectionRow =
    AccountConnectionRow(if (key.isBlank()) "Not verified" else "Key saved", key.isNotBlank())

fun jellyfinConnectionRow(serverUrl: String): AccountConnectionRow =
    AccountConnectionRow(if (serverUrl.isBlank()) "Not configured" else "Configured", serverUrl.isNotBlank())

/** The top bar title for a settings destination id. */
fun accountNavLabel(nav: String): String = when (nav) {
    "account" -> "Settings"
    "torbox" -> "TorBox"
    else -> nav.replaceFirstChar { it.uppercase() }
}
