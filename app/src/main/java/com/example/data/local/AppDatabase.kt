package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        MediaEntity::class,
        WatchedEpisodeEntity::class,
        DismissedRecommendationEntity::class
    ],
    version = 3,
    exportSchema = false
)
@TypeConverters(MediaTypeConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun mediaDao(): MediaDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE media_library ADD COLUMN runtimeMinutes INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS media_library_v3 (
                        mediaKey TEXT NOT NULL PRIMARY KEY,
                        tmdbId INTEGER NOT NULL,
                        isMovie INTEGER NOT NULL,
                        title TEXT NOT NULL,
                        mediaType TEXT NOT NULL,
                        posterPath TEXT,
                        backdropPath TEXT,
                        overview TEXT NOT NULL,
                        genres TEXT NOT NULL,
                        castList TEXT NOT NULL,
                        releaseDate TEXT NOT NULL,
                        totalSeasons INTEGER NOT NULL,
                        totalEpisodes INTEGER NOT NULL,
                        watchedEpisodes INTEGER NOT NULL,
                        currentSeason INTEGER NOT NULL,
                        userStatus TEXT NOT NULL,
                        userRating REAL NOT NULL,
                        userNotes TEXT NOT NULL,
                        runtimeMinutes INTEGER NOT NULL,
                        reminderEnabled INTEGER NOT NULL,
                        seriesStatus TEXT NOT NULL,
                        nextEpisodeAirDate TEXT NOT NULL,
                        nextEpisodeSeason INTEGER NOT NULL,
                        nextEpisodeNumber INTEGER NOT NULL,
                        nextEpisodeTitle TEXT NOT NULL,
                        nextEpisodeStillPath TEXT,
                        lastUpdated INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    INSERT OR REPLACE INTO media_library_v3 (
                        mediaKey, tmdbId, isMovie, title, mediaType, posterPath, backdropPath,
                        overview, genres, castList, releaseDate, totalSeasons, totalEpisodes,
                        watchedEpisodes, currentSeason, userStatus, userRating, userNotes,
                        runtimeMinutes, reminderEnabled, seriesStatus, nextEpisodeAirDate,
                        nextEpisodeSeason, nextEpisodeNumber, nextEpisodeTitle, nextEpisodeStillPath,
                        lastUpdated
                    )
                    SELECT
                        CASE WHEN UPPER(mediaType) = 'MOVIE' THEN 'movie_' || tmdbId ELSE 'tv_' || tmdbId END,
                        tmdbId,
                        CASE WHEN UPPER(mediaType) = 'MOVIE' THEN 1 ELSE 0 END,
                        title,
                        mediaType,
                        posterPath,
                        backdropPath,
                        overview,
                        genres,
                        castList,
                        releaseDate,
                        totalSeasons,
                        totalEpisodes,
                        watchedEpisodes,
                        currentSeason,
                        userStatus,
                        userRating,
                        userNotes,
                        runtimeMinutes,
                        CASE WHEN userStatus = 'WATCHING' AND UPPER(mediaType) != 'MOVIE' THEN 1 ELSE 0 END,
                        '',
                        '',
                        0,
                        0,
                        '',
                        NULL,
                        lastUpdated
                    FROM media_library
                    """.trimIndent()
                )

                db.execSQL("DROP TABLE media_library")
                db.execSQL("ALTER TABLE media_library_v3 RENAME TO media_library")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS watched_episodes (
                        mediaKey TEXT NOT NULL,
                        seasonNumber INTEGER NOT NULL,
                        episodeNumber INTEGER NOT NULL,
                        watchedAt INTEGER NOT NULL,
                        PRIMARY KEY(mediaKey, seasonNumber, episodeNumber)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_watched_episodes_mediaKey ON watched_episodes (mediaKey)"
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS dismissed_recommendations (
                        mediaKey TEXT NOT NULL PRIMARY KEY,
                        tmdbId INTEGER NOT NULL,
                        isMovie INTEGER NOT NULL,
                        title TEXT NOT NULL,
                        dismissedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "rz_media_tracker_db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
