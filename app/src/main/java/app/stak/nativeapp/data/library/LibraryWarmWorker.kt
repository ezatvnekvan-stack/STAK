package app.stak.nativeapp.data.library

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.gson.JsonObject
import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.net.objects
import app.stak.nativeapp.data.net.text
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.util.concurrent.TimeUnit

/**
 * One-time sweep that resolves the media streams of every library title never played through
 * Jellyfin. The first PlaybackInfo of a `.strm` item pays the remote probe (seconds, up to ~22 s
 * for a remux); afterwards every client gets the streams in milliseconds. Titles that already
 * report streams are skipped, so a stopped or restarted run resumes where it left off.
 */
class LibraryWarmWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        NativeRuntime.ensureInitialized(applicationContext)
        val settings = NativeRuntime.settings
        if (settings.libraryWarmDone) return Result.success()
        return try {
            val targets = targets()
            if (targets.isEmpty()) {
                settings.libraryWarmDone = true
                return Result.success()
            }
            var warmed = 0
            for (batch in targets.chunked(Parallelism)) {
                if (isStopped) return Result.retry()
                coroutineScope {
                    batch.map { id -> async { runCatching { JellyfinIntelligence.warmPlayback(id) } } }.awaitAll()
                }
                warmed += batch.size
                if (warmed >= MaxPerRun) return Result.retry()
            }
            settings.libraryWarmDone = true
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            if (runAttemptCount < 12) Result.retry() else Result.failure()
        }
    }

    /** Ids of items without streams: every unprobed movie plus the first two episodes of a series. */
    private suspend fun targets(): List<String> {
        val items = JellyfinIntelligence.items(
            mapOf(
                "Recursive" to "true",
                "IncludeItemTypes" to "Movie,Series",
                "SortBy" to "SortName",
                "Limit" to "500",
                "Fields" to "MediaSources,Type",
            )
        ).objects("Items")
        val out = mutableListOf<String>()
        for (item in items) {
            val id = item.text("Id") ?: continue
            if (item.text("Type") != "Series") {
                if (!hasStreams(item)) out += id
                continue
            }
            val episodes = JellyfinIntelligence.items(
                mapOf(
                    "ParentId" to id,
                    "Recursive" to "true",
                    "IncludeItemTypes" to "Episode",
                    "SortBy" to "ParentIndexNumber,IndexNumber",
                    "Limit" to "2",
                    "Fields" to "MediaSources",
                )
            ).objects("Items")
            episodes.filterNot(::hasStreams).forEach { episode -> episode.text("Id")?.let(out::add) }
        }
        return out
    }

    private fun hasStreams(item: JsonObject): Boolean {
        val sources = item.get("MediaSources")?.takeIf { it.isJsonArray }?.asJsonArray ?: return false
        return sources.any { source ->
            val streams = source.takeIf { it.isJsonObject }?.asJsonObject
                ?.get("MediaStreams")?.takeIf { it.isJsonArray }?.asJsonArray
            (streams?.size() ?: 0) > 0
        }
    }

    companion object {
        private const val Parallelism = 3
        private const val MaxPerRun = 12

        fun enqueue(context: Context) {
            val request = OneTimeWorkRequestBuilder<LibraryWarmWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.LINEAR, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork("library-warm-sweep", ExistingWorkPolicy.KEEP, request)
        }
    }
}
