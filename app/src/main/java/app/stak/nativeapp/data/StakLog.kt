package app.stak.nativeapp.data

import android.util.Log
import java.util.ArrayDeque

/**
 * Debug-time diagnostics with a small in-memory ring buffer. Release builds
 * stay silent; successful requests log host and path only, never query strings
 * or credentials.
 */
object StakLog {
    data class Entry(val at: Long, val tag: String, val message: String, val error: Boolean)

    private const val LIMIT = 240
    private val entries = ArrayDeque<Entry>(LIMIT)
    private val enabled = app.stak.nativeapp.BuildConfig.DEBUG

    @Synchronized
    fun d(tag: String, message: String) {
        if (enabled) runCatching { Log.d("STAK/$tag", message) }
        push(Entry(System.currentTimeMillis(), tag, message, false))
    }

    @Synchronized
    fun e(tag: String, message: String, error: Throwable? = null) {
        if (enabled) runCatching { Log.e("STAK/$tag", message, error) }
        push(Entry(System.currentTimeMillis(), tag, message, true))
    }

    private fun push(entry: Entry) {
        if (entries.size >= LIMIT) entries.removeFirst()
        entries.addLast(entry)
    }

    @Synchronized
    fun snapshot(): List<Entry> = entries.toList()

    @Synchronized
    fun clear() = entries.clear()
}
