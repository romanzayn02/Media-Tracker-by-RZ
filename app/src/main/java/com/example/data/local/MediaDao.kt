package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaDao {
    @Query("SELECT * FROM media_library ORDER BY lastUpdated DESC")
    fun getAllMedia(): Flow<List<MediaEntity>>

    @Query("SELECT * FROM media_library ORDER BY lastUpdated DESC")
    suspend fun getAllMediaSnapshot(): List<MediaEntity>

    @Query("SELECT * FROM media_library WHERE mediaKey = :mediaKey LIMIT 1")
    suspend fun getMediaByKey(mediaKey: String): MediaEntity?

    @Query("SELECT * FROM media_library WHERE mediaKey = :mediaKey LIMIT 1")
    fun observeMediaByKey(mediaKey: String): Flow<MediaEntity?>

    @Query("SELECT * FROM media_library WHERE isMovie = 0 AND (reminderEnabled = 1 OR userStatus = 'WATCHING' OR seriesStatus = 'Returning Series')")
    suspend fun getSeriesForScheduleRefresh(): List<MediaEntity>

    @Upsert
    suspend fun upsertMedia(media: MediaEntity)

    @Upsert
    suspend fun upsertAllMedia(mediaList: List<MediaEntity>)

    @Delete
    suspend fun deleteMedia(media: MediaEntity)

    @Query("DELETE FROM media_library WHERE mediaKey = :mediaKey")
    suspend fun deleteMediaByKey(mediaKey: String)

    @Transaction
    suspend fun deleteMediaAndEpisodes(mediaKey: String) {
        deleteWatchedEpisodesForMedia(mediaKey)
        deleteMediaByKey(mediaKey)
    }

    @Transaction
    suspend fun deleteCompletedMedia() {
        deleteWatchedEpisodesForCompleted()
        deleteCompletedMediaRows()
    }

    @Query("DELETE FROM watched_episodes WHERE mediaKey IN (SELECT mediaKey FROM media_library WHERE userStatus = 'COMPLETED')")
    suspend fun deleteWatchedEpisodesForCompleted()

    @Query("DELETE FROM media_library WHERE userStatus = 'COMPLETED'")
    suspend fun deleteCompletedMediaRows()

    @Transaction
    suspend fun deleteAllMedia() {
        deleteAllWatchedEpisodes()
        deleteAllMediaRows()
    }

    @Query("DELETE FROM media_library")
    suspend fun deleteAllMediaRows()

    @Query("SELECT COUNT(*) FROM media_library")
    suspend fun getCount(): Int

    // --- Watched Episodes Checklist ---

    @Query("SELECT * FROM watched_episodes WHERE mediaKey = :mediaKey ORDER BY seasonNumber ASC, episodeNumber ASC")
    fun observeWatchedEpisodes(mediaKey: String): Flow<List<WatchedEpisodeEntity>>

    @Query("SELECT * FROM watched_episodes WHERE mediaKey = :mediaKey ORDER BY seasonNumber ASC, episodeNumber ASC")
    suspend fun getWatchedEpisodes(mediaKey: String): List<WatchedEpisodeEntity>

    @Query("SELECT * FROM watched_episodes")
    suspend fun getAllWatchedEpisodesSnapshot(): List<WatchedEpisodeEntity>

    @Query("SELECT COUNT(*) FROM watched_episodes WHERE mediaKey = :mediaKey")
    suspend fun getWatchedEpisodeCount(mediaKey: String): Int

    @Upsert
    suspend fun upsertWatchedEpisode(episode: WatchedEpisodeEntity)

    @Upsert
    suspend fun upsertWatchedEpisodes(episodes: List<WatchedEpisodeEntity>)

    @Query("DELETE FROM watched_episodes WHERE mediaKey = :mediaKey AND seasonNumber = :seasonNumber AND episodeNumber = :episodeNumber")
    suspend fun deleteWatchedEpisode(mediaKey: String, seasonNumber: Int, episodeNumber: Int)

    @Query("DELETE FROM watched_episodes WHERE mediaKey = :mediaKey AND seasonNumber = :seasonNumber")
    suspend fun deleteWatchedEpisodesInSeason(mediaKey: String, seasonNumber: Int)

    @Query("DELETE FROM watched_episodes WHERE mediaKey = :mediaKey")
    suspend fun deleteWatchedEpisodesForMedia(mediaKey: String)

    @Query("DELETE FROM watched_episodes")
    suspend fun deleteAllWatchedEpisodes()

    // --- Dismissed Recommendations ("Not Interested") ---

    @Query("SELECT * FROM dismissed_recommendations ORDER BY dismissedAt DESC")
    fun observeAllDismissed(): Flow<List<DismissedRecommendationEntity>>

    @Query("SELECT * FROM dismissed_recommendations ORDER BY dismissedAt DESC")
    suspend fun getAllDismissedSnapshot(): List<DismissedRecommendationEntity>

    @Upsert
    suspend fun upsertDismissed(item: DismissedRecommendationEntity)

    @Upsert
    suspend fun upsertAllDismissed(items: List<DismissedRecommendationEntity>)

    @Query("DELETE FROM dismissed_recommendations WHERE mediaKey = :mediaKey")
    suspend fun deleteDismissed(mediaKey: String)

    @Query("DELETE FROM dismissed_recommendations")
    suspend fun clearAllDismissed()

    /**
     * Restores records from Google Docs or local JSON inside a single atomic Room transaction
     * while preserving newer unsynced local edits.
     */
    @Transaction
    suspend fun mergeCloudRecordsPreservingLocal(
        cloudItems: List<MediaEntity>,
        cloudEpisodes: List<WatchedEpisodeEntity> = emptyList(),
        cloudDismissed: List<DismissedRecommendationEntity> = emptyList()
    ): Int {
        val localItemsByKey = getAllMediaSnapshot().associateBy { it.mediaKey }
        val toUpsert = ArrayList<MediaEntity>(cloudItems.size)
        for (rawCloud in cloudItems) {
            val cloudItem = rawCloud.normalized()
            val existingLocal = localItemsByKey[cloudItem.mediaKey]
            if (existingLocal == null || cloudItem.lastUpdated >= existingLocal.lastUpdated) {
                toUpsert.add(cloudItem)
            } else {
                toUpsert.add(existingLocal)
            }
        }
        if (toUpsert.isNotEmpty()) {
            upsertAllMedia(toUpsert)
        }
        if (cloudEpisodes.isNotEmpty()) {
            upsertWatchedEpisodes(cloudEpisodes)
        }
        if (cloudDismissed.isNotEmpty()) {
            upsertAllDismissed(cloudDismissed)
        }
        return toUpsert.size
    }
}
