package app.stak.nativeapp.data.simkl

import app.stak.nativeapp.data.settings.SettingsStore

/** Narrow seam over Simkl token/settings storage so repository tests can use an in-memory fake. */
interface SimklSettings {
    fun accessToken(): String?
    fun refreshToken(): String?
    fun tokenExpiresAt(): Long
    fun tokenScope(): String?
    fun saveTokens(accessToken: String, refreshToken: String, expiresAt: Long, scope: String)
    fun clearTokens()
    var rewatchEnabled: Boolean
    var lastSyncAttempt: Long
    var backfillState: String?
    /** Last Jellyfin watched timestamp (ms) already considered by the automatic catch-up. */
    var jellyfinMirrorCheckpoint: Long
    /** JSON map of unwatch tombstones (title/episode key -> timestamp ms). */
    var unwatchTombstones: String?
}

class StoreSimklSettings(private val settings: SettingsStore) : SimklSettings {
    override fun accessToken(): String? = settings.simklAccessToken()
    override fun refreshToken(): String? = settings.simklRefreshToken()
    override fun tokenExpiresAt(): Long = settings.simklTokenExpiresAt()
    override fun tokenScope(): String? = settings.simklTokenScope()
    override fun saveTokens(accessToken: String, refreshToken: String, expiresAt: Long, scope: String) =
        settings.saveSimklTokens(accessToken, refreshToken, expiresAt, scope)

    override fun clearTokens() = settings.clearSimklTokens()
    override var rewatchEnabled: Boolean
        get() = settings.simklRewatchEnabled
        set(value) { settings.simklRewatchEnabled = value }
    override var lastSyncAttempt: Long
        get() = settings.simklLastSyncAttempt
        set(value) { settings.simklLastSyncAttempt = value }
    override var backfillState: String?
        get() = settings.simklBackfillState
        set(value) { settings.simklBackfillState = value }
    override var jellyfinMirrorCheckpoint: Long
        get() = settings.simklJellyfinMirrorCheckpoint
        set(value) { settings.simklJellyfinMirrorCheckpoint = value }
    override var unwatchTombstones: String?
        get() = settings.simklUnwatchTombstones
        set(value) { settings.simklUnwatchTombstones = value }
}
