package app.stak.nativeapp.data
import android.content.Context
import app.stak.nativeapp.data.acquisition.SourceSettings
import app.stak.nativeapp.data.settings.SettingsStore

/**
 * Composition root of the app.
 *
 * The activity creates exactly one [SettingsStore] at startup and assigns it here; stores, clients,
 * screens and workers resolve their dependencies from it. Tests replace it with a namespaced
 * [SettingsStore], which is why the seam stays a single assignment instead of a second injection
 * mechanism.
 *
 * New feature code should not read settings fields directly from this object. Give the feature a
 * narrow interface (see [SourceSettings]) whose default implementation is built from this store, so
 * its rules can be tested with a fake and no Android preferences.
 */
object NativeRuntime {
    lateinit var settings: SettingsStore

    /** Application context for work that must outlive the activity (background workers). */
    lateinit var context: Context

    /** A worker can start the process before the activity ran; initialize the runtime for it. */
    fun ensureInitialized(applicationContext: Context) {
        if (!::settings.isInitialized) settings = SettingsStore(applicationContext)
        if (!::context.isInitialized) context = applicationContext.applicationContext
    }
}
