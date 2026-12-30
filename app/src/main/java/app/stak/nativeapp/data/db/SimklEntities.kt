package app.stak.nativeapp.data.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "simkl_items")
data class SimklItemEntity(
    @PrimaryKey val simklId: Long,
    val kind: String,
    val animeType: String?,
    val title: String,
    val year: Int?,
    val poster: String?,
    val idsJson: String,
    val status: String?,
    val watchedEpisodes: Int,
    val totalEpisodes: Int,
    val notAiredEpisodes: Int,
    val lastWatchedAt: Long?,
    val nextToWatch: String?,
    val addedToWatchlistAt: Long?,
    val userRating: Int?,
    val userRatedAt: Long?,
    val memoText: String?,
    val memoPrivate: Boolean,
    val isRewatch: Boolean,
    val rewatchId: Long?,
    val rewatchStatus: String?,
    val updatedAt: Long,
)

@Entity(tableName = "simkl_episodes", primaryKeys = ["simklId", "season", "episode"])
data class SimklEpisodeEntity(
    val simklId: Long,
    val season: Int,
    val episode: Int,
    val watchedAt: Long?,
    val title: String?,
)

@Entity(tableName = "simkl_playback")
data class SimklPlaybackEntity(
    @PrimaryKey val playbackId: Long,
    val kind: String,
    val simklId: Long,
    val title: String,
    val year: Int?,
    val poster: String?,
    val season: Int?,
    val episode: Int?,
    val progress: Double,
    val pausedAt: Long?,
    val idsJson: String,
)

@Entity(tableName = "simkl_lists")
data class SimklListEntity(
    @PrimaryKey val listId: Long,
    val name: String,
    val slug: String?,
    val mediaType: String?,
    val type: String?,
    val privacy: String?,
    val role: String?,
    val pinned: Boolean,
    val itemCount: Int,
    val description: String?,
    val updatedAt: Long?,
    val topItemsJson: String?,
)

@Entity(tableName = "simkl_list_items", primaryKeys = ["listId", "simklId"])
data class SimklListItemEntity(
    val listId: Long,
    val simklId: Long,
    val title: String,
    val year: Int?,
    val posterUrl: String?,
    val position: Int,
    val userPosition: Int?,
    val mediaType: String?,
    val rawJson: String?,
)

@Entity(tableName = "simkl_snapshot")
data class SimklSnapshotEntity(
    @PrimaryKey val id: Int = 1,
    val activitiesJson: String?,
    val savedAt: Long,
    val phase1Done: Boolean,
)

@Entity(tableName = "simkl_profile")
data class SimklProfileEntity(
    @PrimaryKey val id: Int = 1,
    val userId: Long,
    val name: String,
    val avatar: String?,
    val plan: String,
    val timezone: String,
    val animeTitleLanguage: String,
    val hideAnime: Boolean,
    val spoilersJson: String?,
    val preferencesJson: String?,
    val updatedAt: Long,
)

@Entity(tableName = "simkl_stats")
data class SimklStatsEntity(
    @PrimaryKey val id: Int = 1,
    val totalMinutes: Int,
    val moviesCompleted: Int,
    val moviesMinutes: Int,
    val tvWatching: Int,
    val tvWatchedEpisodes: Int,
    val tvMinutes: Int,
    val animeWatching: Int,
    val animeWatchedEpisodes: Int,
    val animeMinutes: Int,
    val lastWeekMinutes: Int,
    val fetchedAt: Long,
)

@Entity(tableName = "simkl_outbox")
data class SimklOutboxEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String,
    val method: String,
    val path: String,
    val queryJson: String?,
    val bodyJson: String?,
    val coalesceKey: String?,
    val createdAt: Long,
    val attempts: Int = 0,
    val state: String = "pending",
    val lastError: String? = null,
    val label: String? = null,
)

@Dao
interface SimklDao {
    @Query("SELECT * FROM simkl_items ORDER BY title COLLATE NOCASE") fun observeItems(): Flow<List<SimklItemEntity>>
    @Query("SELECT * FROM simkl_episodes") fun observeEpisodes(): Flow<List<SimklEpisodeEntity>>
    @Query("SELECT * FROM simkl_playback ORDER BY pausedAt DESC") fun observePlayback(): Flow<List<SimklPlaybackEntity>>
    @Query("SELECT * FROM simkl_profile WHERE id = 1") fun observeProfile(): Flow<SimklProfileEntity?>
    @Query("SELECT * FROM simkl_stats WHERE id = 1") fun observeStats(): Flow<SimklStatsEntity?>
    @Query("SELECT * FROM simkl_lists ORDER BY pinned DESC, name COLLATE NOCASE") fun observeLists(): Flow<List<SimklListEntity>>
    @Query("SELECT * FROM simkl_list_items WHERE listId = :listId ORDER BY position") fun observeListItems(listId: Long): Flow<List<SimklListItemEntity>>
    @Query("SELECT * FROM simkl_outbox ORDER BY id") fun observeOutbox(): Flow<List<SimklOutboxEntity>>

    @Query("SELECT * FROM simkl_items") suspend fun items(): List<SimklItemEntity>
    @Query("SELECT * FROM simkl_items WHERE simklId = :id") suspend fun item(id: Long): SimklItemEntity?
    @Query("SELECT * FROM simkl_episodes") suspend fun allEpisodes(): List<SimklEpisodeEntity>
    @Query("SELECT * FROM simkl_episodes WHERE simklId = :simklId") suspend fun episodesFor(simklId: Long): List<SimklEpisodeEntity>
    @Query("SELECT * FROM simkl_playback") suspend fun playback(): List<SimklPlaybackEntity>
    @Query("SELECT * FROM simkl_profile WHERE id = 1") suspend fun profile(): SimklProfileEntity?
    @Query("SELECT * FROM simkl_stats WHERE id = 1") suspend fun stats(): SimklStatsEntity?
    @Query("SELECT * FROM simkl_snapshot WHERE id = 1") suspend fun snapshot(): SimklSnapshotEntity?
    @Query("SELECT * FROM simkl_lists") suspend fun lists(): List<SimklListEntity>
    @Query("SELECT * FROM simkl_list_items WHERE listId = :listId ORDER BY position") suspend fun listItems(listId: Long): List<SimklListItemEntity>
    @Query("SELECT * FROM simkl_outbox ORDER BY id") suspend fun outbox(): List<SimklOutboxEntity>
    @Query("SELECT * FROM simkl_outbox WHERE id = :id") suspend fun outboxRow(id: Long): SimklOutboxEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertItem(item: SimklItemEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertItems(items: List<SimklItemEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertEpisodes(episodes: List<SimklEpisodeEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertPlayback(rows: List<SimklPlaybackEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertProfile(row: SimklProfileEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertStats(row: SimklStatsEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertSnapshot(row: SimklSnapshotEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertLists(rows: List<SimklListEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertListItems(rows: List<SimklListItemEntity>)
    @Insert suspend fun insertOutbox(row: SimklOutboxEntity): Long
    @Update suspend fun updateOutbox(row: SimklOutboxEntity)

    @Query("UPDATE simkl_items SET userRating = :rating, userRatedAt = :ratedAt WHERE simklId = :simklId") suspend fun updateRating(simklId: Long, rating: Int?, ratedAt: Long?)
    @Query("UPDATE simkl_items SET status = :status WHERE simklId = :simklId") suspend fun updateStatus(simklId: Long, status: String?)
    @Query("UPDATE simkl_items SET memoText = :text, memoPrivate = :private WHERE simklId = :simklId") suspend fun updateMemo(simklId: Long, text: String?, private: Boolean)
    @Query("UPDATE simkl_episodes SET watchedAt = :watchedAt WHERE simklId = :simklId AND season = :season AND episode = :episode") suspend fun updateEpisodeWatched(simklId: Long, season: Int, episode: Int, watchedAt: Long?)
    @Query("UPDATE simkl_items SET lastWatchedAt = :watchedAt WHERE simklId = :simklId") suspend fun updateLastWatched(simklId: Long, watchedAt: Long?)
    @Query("UPDATE simkl_items SET status = :status, watchedEpisodes = :watchedEpisodes, nextToWatch = :nextToWatch, lastWatchedAt = :lastWatchedAt WHERE simklId = :simklId")
    suspend fun updateWatchState(simklId: Long, status: String?, watchedEpisodes: Int, nextToWatch: String?, lastWatchedAt: Long?)

    @Query("DELETE FROM simkl_episodes WHERE simklId = :simklId") suspend fun deleteEpisodesFor(simklId: Long)
    @Query("DELETE FROM simkl_episodes WHERE simklId = :simklId AND season = :season AND episode = :episode") suspend fun deleteEpisode(simklId: Long, season: Int, episode: Int)
    @Query("DELETE FROM simkl_items WHERE simklId = :simklId") suspend fun deleteItem(simklId: Long)
    @Query("DELETE FROM simkl_items WHERE simklId IN (:ids)") suspend fun deleteItems(ids: List<Long>)
    @Query("DELETE FROM simkl_episodes WHERE simklId IN (:ids)") suspend fun deleteEpisodesForItems(ids: List<Long>)
    @Query("DELETE FROM simkl_playback") suspend fun clearPlayback()
    @Query("DELETE FROM simkl_playback WHERE playbackId = :id") suspend fun deletePlayback(id: Long)
    @Query("DELETE FROM simkl_lists") suspend fun clearLists()
    @Query("DELETE FROM simkl_list_items") suspend fun clearListItems()
    @Query("DELETE FROM simkl_list_items WHERE listId = :listId") suspend fun clearListItemsFor(listId: Long)
    @Query("DELETE FROM simkl_outbox WHERE id = :id") suspend fun deleteOutbox(id: Long)
    @Query("DELETE FROM simkl_outbox WHERE coalesceKey = :key AND state != 'done'") suspend fun deleteOutboxByKey(key: String)
    @Query("UPDATE simkl_outbox SET state = 'pending', attempts = 0, lastError = NULL WHERE state = 'failed'") suspend fun retryFailedOutbox()
    @Query("DELETE FROM simkl_outbox") suspend fun clearOutbox()

    @Query("DELETE FROM simkl_items") suspend fun clearItems()
    @Query("DELETE FROM simkl_episodes") suspend fun clearEpisodes()
    @Query("DELETE FROM simkl_profile") suspend fun clearProfile()
    @Query("DELETE FROM simkl_snapshot") suspend fun clearSnapshot()
    @Query("DELETE FROM simkl_stats") suspend fun clearStats()
}

@Database(
    entities = [
        SimklItemEntity::class, SimklEpisodeEntity::class, SimklPlaybackEntity::class,
        SimklListEntity::class, SimklListItemEntity::class, SimklSnapshotEntity::class,
        SimklProfileEntity::class, SimklStatsEntity::class, SimklOutboxEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class SimklDatabase : RoomDatabase() {
    abstract fun simklDao(): SimklDao
}
