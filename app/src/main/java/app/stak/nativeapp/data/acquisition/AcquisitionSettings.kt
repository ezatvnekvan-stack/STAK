package app.stak.nativeapp.data.acquisition

import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.settings.SettingsStore

/**
 * The acquisition credentials and policy a Find Sources run needs.
 *
 * Taking this interface instead of reading [SettingsStore] directly means the add rules can be
 * exercised with a fake, and the TorBox key stays in one place. The stored implementation is the
 * only code that knows the preference name.
 */
interface AcquisitionSettings {
    fun torboxKey(): String
    fun hasTorboxKey(): Boolean = torboxKey().isNotBlank()
}

class StoredAcquisitionSettings(private val store: SettingsStore = NativeRuntime.settings) : AcquisitionSettings {
    override fun torboxKey(): String = store.torboxKey.orEmpty()
}

/**
 * The single gate in front of `addSource`. Cached-only is still the default: an uncached release is
 * only allowed when the sheet explicitly asked for it (`allowUncached`), and always for the account
 * the sources were loaded with.
 */
fun canAddSource(canImport: Boolean, cached: Boolean, accountMatches: Boolean, allowUncached: Boolean = false): Boolean =
    canImport && (cached || allowUncached) && accountMatches
