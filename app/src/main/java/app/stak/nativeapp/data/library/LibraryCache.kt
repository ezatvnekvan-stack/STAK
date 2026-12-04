package app.stak.nativeapp.data.library

import android.content.Context
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.NativeRuntime
import com.google.gson.Gson

/**
 * The last Jellyfin list, so the grid (and the Home hero that is derived from it) paints before
 * the server answers. A snapshot, not a second source of truth: the live refresh replaces it as
 * soon as the call returns.
 */
object LibraryCache {
    private const val KEY = "items_v1"
    private val prefs by lazy {
        NativeRuntime.settings.applicationContext
            .getSharedPreferences("stak_library_cache", Context.MODE_PRIVATE)
    }

    fun load(): List<MediaItem> = runCatching {
        prefs.getString(KEY, null)
            ?.let { Gson().fromJson(it, Array<MediaItem>::class.java)?.toList() }
            .orEmpty()
    }.getOrDefault(emptyList())

    fun save(items: List<MediaItem>) {
        if (items.isEmpty()) return
        runCatching { prefs.edit().putString(KEY, Gson().toJson(items)).apply() }
    }
}
