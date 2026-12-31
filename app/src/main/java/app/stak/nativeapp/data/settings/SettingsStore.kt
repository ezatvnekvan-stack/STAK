package app.stak.nativeapp.data.settings
import android.content.Context
import android.content.SharedPreferences
import app.stak.nativeapp.data.cloud.cloudBackupKey
import app.stak.nativeapp.data.cloud.decodeBackupPreferences
import app.stak.nativeapp.data.cloud.encodeBackupPreferences
import app.stak.nativeapp.data.net.ApiClient

class SettingsStore(context: Context, namespace:String = "") {
    init { require(namespace.length<128&&namespace.matches(Regex("[A-Za-z0-9_-]*"))) }
    internal val applicationContext=context.applicationContext
    internal val storageNamespace=namespace
    var zurgHealthJson:String?
        get()=secure.getSecret("zurg_health")
        set(value)=secure.putSecret("zurg_health",value)
    var zurgConnectionJson:String?
        get()=secure.getSecret("zurg_connection_v1")
        set(value)=secure.putSecret("zurg_connection_v1",value)
    var playbackDeviceJson:String?
        get()=secure.getSecret("playback_device_v1")
        set(value)=secure.putSecret("playback_device_v1",value)
    private val prefs: SharedPreferences = context.getSharedPreferences("${namespace}stak_settings", Context.MODE_PRIVATE)
    private val secure = SecureStorage(context,namespace)
    internal fun backupValues()=encodeBackupPreferences(prefs.all.filterKeys(::cloudBackupKey))
    internal fun backupSecrets()=secure.backupValues()
    internal fun restoreBackupValues(values:com.google.gson.JsonObject,secrets:Map<String,String>){
        val decoded=decodeBackupPreferences(values)
        val editor=prefs.edit();prefs.all.keys.filter(::cloudBackupKey).forEach(editor::remove)
        decoded.forEach{(key,value)->when(value){
            is String->editor.putString(key,value)
            is Boolean->editor.putBoolean(key,value)
            is Int->editor.putInt(key,value)
            is Long->editor.putLong(key,value)
            is Float->editor.putFloat(key,value)
            is Set<*>->editor.putStringSet(key,value.map{it as String}.toSet())
            else->error("Unsupported setting")
        }}
        check(editor.commit()){"Settings restore failed"};secure.restoreValues(secrets)
    }
    internal fun cloudValue(key:String):String?{require(key.startsWith("cloud_"));return secure.getSecret(key)}
    internal fun cloudValue(key:String,value:String?){require(key.startsWith("cloud_"));if(value==null)secure.removeSecretChecked(key)else secure.putSecretChecked(key,value)}
    internal fun listenForBackup(callback:()->Unit):()->Unit {
        val listener=SharedPreferences.OnSharedPreferenceChangeListener{_,key->if(key==null||cloudBackupKey(key))callback()}
        prefs.registerOnSharedPreferenceChangeListener(listener);val secureClose=secure.listenForBackup(callback)
        return {prefs.unregisterOnSharedPreferenceChangeListener(listener);secureClose()}
    }
    var torznabIndexersJson:String?
        get()=secure.getSecret("torznab_indexers_v1")
        set(value)=secure.putSecret("torznab_indexers_v1",value)
    internal fun saveTorznabIndexersChecked(value:String)=secure.putSecretChecked("torznab_indexers_v1",value)
    var cometSourceJson:String?
        get()=secure.getSecret("comet_source_v1")
        set(value)=secure.putSecret("comet_source_v1",value)
    internal fun saveCometSourceChecked(value:String)=secure.putSecretChecked("comet_source_v1",value)
    var streamAddonsJson:String?
        get()=secure.getSecret("stream_addons")
        set(value)=secure.putSecret("stream_addons",value)

    /** Local artwork overrides: which poster/backdrop/logo the owner picked for a title. */
    var artworkOverridesJson:String?
        get()=prefs.getString("artwork_overrides_v1",null)
        set(value)=prefs.edit().putString("artwork_overrides_v1",value).apply()

    /** Resolved textless season posters, so the rail does not re-ask TMDb on every open. */
    var seasonPostersJson:String?
        get()=prefs.getString("season_posters_v1",null)
        set(value)=prefs.edit().putString("season_posters_v1",value).apply()
    var setupComplete:Boolean
        get()=prefs.getBoolean("setup_1_complete",false)
        set(value)=prefs.edit().putBoolean("setup_1_complete",value).apply()
    fun finishSetup(){ prefs.edit().putBoolean("setup_1_complete",true).putBoolean("onboarded",true).apply() }
    var journalPreferences:String?
        get()=prefs.getString("journal_preferences",null)
        set(value)=prefs.edit().putString("journal_preferences",value).apply()
    var watchlistPreferences:String?
        get()=prefs.getString("watchlist_preferences",null)
        set(value)=prefs.edit().putString("watchlist_preferences",value).apply()
    var libraryApprovalsJson:String?
        get()=secure.getSecret("stak_library_approvals_v1")
        set(value)=secure.putSecret("stak_library_approvals_v1",value)
    internal fun saveLibraryApprovalsChecked(value:String)=secure.putSecretChecked("stak_library_approvals_v1",value)

    /** Per-series auto-add rules + watcher connection (secret, like approvals). */
    var watcherRulesJson:String?
        get()=secure.getSecret("watcher_rules_v1")
        set(value)=secure.putSecret("watcher_rules_v1",value)
    internal fun saveWatcherRulesChecked(value:String)=secure.putSecretChecked("watcher_rules_v1",value)

    /** Transient watcher state cache (excluded from cloud backup: it is re-fetched). */
    var watchStatusCacheJson:String?
        get()=prefs.getString("watch_status_cache",null)
        set(value)=prefs.edit().putString("watch_status_cache",value).apply()
    var playbackJson: String?
        get() = secure.getSecret("playback_state")
        set(value) = secure.putSecret("playback_state", value)

    var movieMetadata: String
        get() = prefs.getString("metadata_movie", "tmdb") ?: "tmdb"
        set(value) = prefs.edit().putString("metadata_movie", if (value == "cinemeta") value else "tmdb").apply()
    var seriesMetadata: String
        get() = prefs.getString("metadata_series", "tmdb") ?: "tmdb"
        set(value) = prefs.edit().putString("metadata_series", if (value == "cinemeta") value else "tmdb").apply()
    var ratingsEnabled: Boolean
        get() = prefs.getBoolean("metadata_ratings", true)
        set(value) = prefs.edit().putBoolean("metadata_ratings", value).apply()
    var imdbOnLists: Boolean
        get() = prefs.getBoolean("metadata_imdb_lists", false)
        set(value) = prefs.edit().putBoolean("metadata_imdb_lists", value).apply()
    var jellyfinUserName: String?
        get() = prefs.getString("jellyfin_user_name", null)
        set(value) = prefs.edit().putString("jellyfin_user_name", value).apply()
    val jellyfinDeviceId: String
        get() = prefs.getString("jellyfin_device_id", null) ?: java.util.UUID.randomUUID().toString().also { prefs.edit().putString("jellyfin_device_id", it).apply() }

    var savedPublicLists:String?
        get()=prefs.getString("saved_public_lists",null)
        set(value)=prefs.edit().putString("saved_public_lists",value).apply()

    /** Named Auto-add quality profiles (created by the user, stored on device). */
    var qualityProfilesJson:String?
        get()=prefs.getString("quality_profiles_v1",null)
        set(value)=prefs.edit().putString("quality_profiles_v1",value).apply()

    /** Daily IMDb ratings from the official datasets (kept on device, no third-party quota). */
    var imdbDailyRatingsEnabled:Boolean
        get()=prefs.getBoolean("imdb_daily_ratings",true)
        set(value)=prefs.edit().putBoolean("imdb_daily_ratings",value).apply()
    var imdbEpisodeRatingsEnabled:Boolean
        get()=prefs.getBoolean("imdb_episode_ratings",true)
        set(value)=prefs.edit().putBoolean("imdb_episode_ratings",value).apply()
    var imdbRatingsWifiOnly:Boolean
        get()=prefs.getBoolean("imdb_ratings_wifi_only",true)
        set(value)=prefs.edit().putBoolean("imdb_ratings_wifi_only",value).apply()
    /** Keep the downloaded dataset files for the 48 h window (instant local lookups). */
    var imdbRatingsKeepFiles:Boolean
        get()=prefs.getBoolean("imdb_ratings_keep_files",true)
        set(value)=prefs.edit().putBoolean("imdb_ratings_keep_files",value).apply()
    /** Set once the one-time playback warm-up sweep has resolved every library title. */
    var libraryWarmDone:Boolean
        get()=prefs.getBoolean("library_warm_done",false)
        set(value)=prefs.edit().putBoolean("library_warm_done",value).apply()
    /** The last submitted searches, newest first, as a JSON string array. */
    var searchHistoryJson:String?
        get()=prefs.getString("search_history_v1",null)
        set(value){if(value==null)prefs.edit().remove("search_history_v1").apply() else prefs.edit().putString("search_history_v1",value).apply()}
    /** IMDb ids the next daily download should keep. */
    var imdbRatingsWantedJson:String?
        get()=prefs.getString("imdb_ratings_wanted_v1",null)
        set(value)=prefs.edit().putString("imdb_ratings_wanted_v1",value).apply()
    var imdbRatingsLastSync:Long
        get()=prefs.getLong("imdb_ratings_last_sync",0L)
        set(value)=prefs.edit().putLong("imdb_ratings_last_sync",value).apply()

    var discoveryJson: String?
        get() = prefs.getString("discovery_state", null)
        set(value) = prefs.edit().putString("discovery_state", value).apply()

    /** Region of the new Discover hub / filters (ISO-3166-1 alpha-2); HU by default. */
    var discoverRegion: String
        get() = prefs.getString("discover_region_v1", "HU") ?: "HU"
        set(value) = prefs.edit().putString("discover_region_v1", value).apply()

    /** Last applied detailed Discover filters (JSON). */
    var discoverFiltersJson: String?
        get() = prefs.getString("discover_filters_v1", null)
        set(value) { if (value == null) prefs.edit().remove("discover_filters_v1").apply() else prefs.edit().putString("discover_filters_v1", value).apply() }

    /** The user's personal streaming shelf: JSON array of SelectedService. */
    var streamingServicesJson: String?
        get() = prefs.getString("streaming_services_v1", null)
        set(value) { if (value == null) prefs.edit().remove("streaming_services_v1").apply() else prefs.edit().putString("streaming_services_v1", value).apply() }

    var serverUrl: String
        get() = prefs.getString("server_url", DEFAULT_SERVER) ?: DEFAULT_SERVER
        set(value) {
            prefs.edit().putString("server_url", value).apply()
            ApiClient.configure(value)
        }

    var hasOnboarded: Boolean
        get() = prefs.getBoolean("onboarded", false)
        set(value) = prefs.edit().putBoolean("onboarded", value).apply()

    var navigationJson: String?
        get() = prefs.getString("navigation", null)
        set(value) = prefs.edit().putString("navigation", value).apply()

    var homeRowsJson: String?
        get() = prefs.getString("home_rows", null)
        set(value) = prefs.edit().putString("home_rows", value).apply()

    var accentColor: Long
        get() = prefs.getLong("accent_color", DEFAULT_ACCENT)
        set(value) = prefs.edit().putLong("accent_color", value).apply()

    var torboxKey: String?
        get() = secure.getSecret("torbox_key")
        set(value) = secure.putSecret("torbox_key", value)

    var tmdbKey: String?
        get() = secure.getSecret("tmdb_key")
        set(value) = secure.putSecret("tmdb_key", value)

    internal fun saveTraktClientIdChecked(value:String)=secure.putSecretChecked("trakt_client_id",value)
    var traktClientId:String?
        get()=secure.getSecret("trakt_client_id")
        set(value)=secure.putSecret("trakt_client_id",value)

    /** Optional override for the MDBList key baked into the build (see BuildConfig). */
    var mdbListKey: String?
        get() = secure.getSecret("mdblist_key")
        set(value) = secure.putSecret("mdblist_key", value)

    /** The key actually used: the user's override first, then the build-time baked key. */
    val effectiveMdbListKey: String
        get() = mdbListKey?.takeIf { it.isNotBlank() } ?: app.stak.nativeapp.BuildConfig.MDBLIST_KEY

    /** Per-source rating switches (Metadata & ratings). */
    var ratingImdbEnabled: Boolean
        get() = prefs.getBoolean("rating_imdb_enabled", true)
        set(value) = prefs.edit().putBoolean("rating_imdb_enabled", value).apply()
    var ratingTomatoesEnabled: Boolean
        get() = prefs.getBoolean("rating_tomatoes_enabled", true)
        set(value) = prefs.edit().putBoolean("rating_tomatoes_enabled", value).apply()
    var ratingMetacriticEnabled: Boolean
        get() = prefs.getBoolean("rating_metacritic_enabled", true)
        set(value) = prefs.edit().putBoolean("rating_metacritic_enabled", value).apply()
    var ratingLetterboxdEnabled: Boolean
        get() = prefs.getBoolean("rating_letterboxd_enabled", true)
        set(value) = prefs.edit().putBoolean("rating_letterboxd_enabled", value).apply()

    var jellyfinUrl: String?
        get() = prefs.getString("jellyfin_url", null)
        set(value) = prefs.edit().putString("jellyfin_url", value).apply()

    var jellyfinToken: String?
        get() = secure.getSecret("jellyfin_token")
        set(value) = secure.putSecret("jellyfin_token", value)

    var jellyfinUserId: String?
        get() = secure.getSecret("jellyfin_user_id")
        set(value) = secure.putSecret("jellyfin_user_id", value)

    val jellyfinConnected: Boolean get() = !jellyfinUrl.isNullOrBlank() && !jellyfinToken.isNullOrBlank() && !jellyfinUserId.isNullOrBlank()

    var backgroundStyle: BackgroundStyle
        get() = BackgroundStyle.fromKey(prefs.getString("background_style", null))
        set(value) = prefs.edit().putString("background_style", value.key).apply()

    var reducedMotion: Boolean
        get() = prefs.getBoolean("reduced_motion", false)
        set(value) = prefs.edit().putBoolean("reduced_motion", value).apply()

    /** The Home hero: the poster takeover (default) or the editorial split. */
    var posterHero: Boolean
        get() = prefs.getBoolean("poster_hero", true)
        set(value) = prefs.edit().putBoolean("poster_hero", value).apply()

    /** Blurred glass surfaces on Details; off (the default) keeps the solid bars. */
    var frostedGlass: Boolean
        get() = prefs.getBoolean("frosted_glass", false)
        set(value) = prefs.edit().putBoolean("frosted_glass", value).apply()

    /** Ask the display for its highest refresh rate instead of letting the system pick one. */
    var highRefreshRate: Boolean
        get() = prefs.getBoolean("high_refresh_rate", true)
        set(value) = prefs.edit().putBoolean("high_refresh_rate", value).apply()

    var haptics: Boolean
        get() = prefs.getBoolean("haptics", true)
        set(value) = prefs.edit().putBoolean("haptics", value).apply()

    var ambientEnabled: Boolean
        get() = prefs.getBoolean("ambient", true)
        set(value) = prefs.edit().putBoolean("ambient", value).apply()

    /** Home hero renders the artwork as a halftone dot field (PROJEKTOR) instead of a photograph. */
    var projectorHero: Boolean
        get() = prefs.getBoolean("projector_hero_v1", true)
        set(value) = prefs.edit().putBoolean("projector_hero_v1", value).apply()

    /** Removed Home Wall style key; kept out of the UI and cleaned on start. */
    fun removeRetiredHomeStyle() {
        if (prefs.contains("home_style_v1")) prefs.edit().remove("home_style_v1").apply()
    }

    /** Daily reminder; off until the owner enables it (needs the notification permission). */
    var dailyReminder: Boolean
        get() = prefs.getBoolean("daily_reminder", false)
        set(value) = prefs.edit().putBoolean("daily_reminder", value).apply()

    /** Last reminder posted, used to keep it to at most one per day. */
    var lastReminderAt: Long
        get() = prefs.getLong("last_reminder_at", 0L)
        set(value) = prefs.edit().putLong("last_reminder_at", value).apply()

    /** One-time seed so the offline experience matches the shipped reference. */
    var watchlistSeeded: Boolean
        get() = prefs.getBoolean("watchlist_seeded", false)
        set(value) = prefs.edit().putBoolean("watchlist_seeded", value).apply()

    // Simkl AUTH V2 tokens live in the encrypted store and are excluded from backups (see cloudBackupKey).
    internal fun simklAccessToken(): String? = secure.getSecret("simkl_access_token")
    internal fun simklRefreshToken(): String? = secure.getSecret("simkl_refresh_token")
    internal fun simklTokenExpiresAt(): Long = secure.getSecret("simkl_token_expires_at")?.toLongOrNull() ?: 0L
    internal fun simklTokenScope(): String? = secure.getSecret("simkl_token_scope")
    internal fun saveSimklTokens(accessToken: String, refreshToken: String, expiresAt: Long, scope: String) {
        secure.putSecretChecked("simkl_access_token", accessToken)
        secure.putSecretChecked("simkl_refresh_token", refreshToken)
        secure.putSecretChecked("simkl_token_expires_at", expiresAt.toString())
        secure.putSecretChecked("simkl_token_scope", scope)
    }
    internal fun clearSimklTokens() {
        listOf("simkl_access_token", "simkl_refresh_token", "simkl_token_expires_at", "simkl_token_scope").forEach { secure.putSecret(it, null) }
    }

    var simklRewatchEnabled: Boolean
        get() = prefs.getBoolean("simkl_rewatch_enabled", false)
        set(value) = prefs.edit().putBoolean("simkl_rewatch_enabled", value).apply()

    var simklLastSyncAttempt: Long
        get() = prefs.getLong("simkl_last_sync_attempt", 0L)
        set(value) = prefs.edit().putLong("simkl_last_sync_attempt", value).apply()

    var simklBackfillState: String?
        get() = prefs.getString("simkl_backfill_state", null)
        set(value) = prefs.edit().putString("simkl_backfill_state", value).apply()

    var simklJellyfinMirrorCheckpoint: Long
        get() = prefs.getLong("simkl_jellyfin_mirror_checkpoint", 0L)
        set(value) = prefs.edit().putLong("simkl_jellyfin_mirror_checkpoint", value).apply()

    var simklUnwatchTombstones: String?
        get() = prefs.getString("simkl_unwatch_tombstones", null)
        set(value) = prefs.edit().putString("simkl_unwatch_tombstones", value).apply()

    companion object {
        const val DEFAULT_SERVER = "http://10.0.2.2:8000/api/"
        const val DEFAULT_ACCENT = 0xFFD71921L
    }
}
