package app.stak.nativeapp.data.catalog
import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.settings.SettingsStore

/**
 * Downloads the daily IMDb datasets in the background and replaces the on-device
 * snapshot. Only wanted ids are kept; the raw files are streamed, never stored.
 */
class ImdbRatingsWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val settings = SettingsStore(applicationContext)
        if (!settings.imdbDailyRatingsEnabled) return Result.success()
        return try {
            val wanted = ImdbRatingsWanted.read(settings)
            val directory = ImdbRatingsCache.ensureDirectory(applicationContext)
            val snapshot = withContext(Dispatchers.IO) {
                ImdbRatingsSync().run(wanted, settings.imdbEpisodeRatingsEnabled, System.currentTimeMillis(), directory)
            }
            // An empty result is not an error: nothing is followed or watched yet.
            if (!snapshot.isEmpty) ImdbRatingsCache.save(snapshot)
            // Last attempt, used to debounce automatic retries.
            settings.imdbRatingsLastSync = System.currentTimeMillis()
            if (!settings.imdbRatingsKeepFiles || !settings.imdbEpisodeRatingsEnabled) ImdbRatingsCache.removeRawFiles()
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
}

/** One daily periodic request plus an on-demand "Update now". */
object ImdbRatingsScheduler {
    private const val PERIODIC = "stak-imdb-ratings-daily"
    private const val NOW = "stak-imdb-ratings-now"

    @Synchronized fun apply(context: Context, enabled: Boolean, wifiOnly: Boolean) {
        try {
            val manager = WorkManager.getInstance(context)
            if (!enabled) {
                manager.cancelUniqueWork(PERIODIC)
                manager.cancelUniqueWork(NOW)
                return
            }
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .build()
            manager.enqueueUniquePeriodicWork(
                PERIODIC, ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<ImdbRatingsWorker>(1, TimeUnit.DAYS)
                    .setConstraints(constraints).build()
            )
            // The first periodic run happens after a day; fill the cache right away.
            if (ImdbRatingsCache.snapshot() == null) syncNow(context, wifiOnly)
        } catch (_: Exception) {
        }
    }

    /** A newly opened title should not wait a whole day for its first scores. */
    fun maybeSyncForNewWanted(settings: SettingsStore = NativeRuntime.settings) {
        if (!settings.imdbDailyRatingsEnabled) return
        if (settings.storageNamespace.isNotEmpty()) return
        // Without local files an on-demand download could not answer locally anyway.
        if (!settings.imdbRatingsKeepFiles) return
        // The stored files already answer locally, so no download is needed.
        if (ImdbRatingsCache.hasFiles()) return
        val now = System.currentTimeMillis()
        if (settings.imdbRatingsLastSync > 0L && now - settings.imdbRatingsLastSync < 5L * 60 * 1000) return
        if (ImdbRatingsWanted.read(settings).isEmpty) return
        syncNow(settings.applicationContext, settings.imdbRatingsWifiOnly)
    }

    @Synchronized fun syncNow(context: Context, wifiOnly: Boolean) {
        try {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                NOW, ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<ImdbRatingsWorker>().setConstraints(constraints).build()
            )
        } catch (_: Exception) {
        }
    }

    fun cancel(context: Context) {
        try {
            WorkManager.getInstance(context).cancelUniqueWork(PERIODIC)
            WorkManager.getInstance(context).cancelUniqueWork(NOW)
        } catch (_: Exception) {
        }
    }
}
