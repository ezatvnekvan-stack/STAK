package app.stak.nativeapp.data.library

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import app.stak.nativeapp.data.NativeRuntime
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

/**
 * Durable library chain for a confirmed add.
 *
 * The in-app chain finishes in a couple of seconds, but it dies with the process: if the user
 * leaves the app right after adding, nothing would trigger the Torvia sync or the Jellyfin
 * refresh until the plugin's own schedule. This worker repeats the whole chain - tag, sync,
 * refresh, warm - and survives a process death or a restart. It starts a few seconds after the
 * add; when the in-app chain already finished, it exits immediately.
 */
class LibrarySyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val torrentId = inputData.getString(KEY_ID) ?: return Result.failure()
        val series = inputData.getBoolean(KEY_SERIES, false)
        val enqueuedAt = inputData.getLong(KEY_ENQUEUED, 0L)
        NativeRuntime.ensureInitialized(applicationContext)
        // The in-app chain already completed this add.
        if (TorviaLibrary.lastSuccessAt >= enqueuedAt) return Result.success()
        return try {
            TorviaLibrary.completeAdd(torrentId, series)
            if (TorviaLibrary.lastSuccessAt >= enqueuedAt) Result.success()
            else if (runAttemptCount < 3) Result.retry()
            else Result.failure()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    companion object {
        private const val KEY_ID = "torrentId"
        private const val KEY_SERIES = "series"
        private const val KEY_ENQUEUED = "enqueuedAt"

        /** Gives the in-app chain a head start; the worker only repairs what did not finish. */
        private const val StartDelaySeconds = 12L

        fun enqueue(context: Context, torrentId: String, series: Boolean) {
            if (torrentId.isBlank()) return
            val data = workDataOf(
                KEY_ID to torrentId,
                KEY_SERIES to series,
                KEY_ENQUEUED to System.currentTimeMillis(),
            )
            val request = OneTimeWorkRequestBuilder<LibrarySyncWorker>()
                .setInputData(data)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setInitialDelay(StartDelaySeconds, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork("library-sync-$torrentId", ExistingWorkPolicy.REPLACE, request)
        }
    }
}
