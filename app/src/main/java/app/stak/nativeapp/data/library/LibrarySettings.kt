package app.stak.nativeapp.data.library

import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.settings.SettingsStore

/**
 * The Jellyfin connection the read-only playback tracking depends on.
 *
 * A narrow interface keeps "Jellyfin is authoritative" out of the screens: they ask whether the
 * server is connected and where it lives, and tests answer with a fake.
 */
interface LibrarySettings {
    fun jellyfinConnected(): Boolean
    fun serverUrl(): String
}

class StoredLibrarySettings(private val store: SettingsStore = NativeRuntime.settings) : LibrarySettings {
    override fun jellyfinConnected(): Boolean = store.jellyfinConnected
    override fun serverUrl(): String = store.jellyfinUrl.orEmpty()
}
