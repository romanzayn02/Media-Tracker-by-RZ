package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.AppSettings
import com.example.data.local.DismissedRecommendationEntity
import com.example.data.local.MediaEntity
import com.example.data.local.MediaType
import com.example.data.local.ThemePreference
import com.example.data.local.UserStatus
import com.example.data.local.WatchedEpisodeEntity
import com.example.data.local.buildMediaKey
import com.example.data.remote.GeminiRecommendationService
import com.example.data.remote.GoogleDocsSyncService
import com.example.data.remote.TmdbMediaSummaryDto
import com.example.data.repository.MediaRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Media Tracker by RZ", appName)
    }

    @Test
    fun `dual format google doc generation and v3 two-way json restore`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val service = GoogleDocsSyncService(context)

        val breakingBad = MediaEntity(
            mediaKey = buildMediaKey(1396, isMovie = false),
            tmdbId = 1396,
            isMovie = false,
            title = "Breaking Bad",
            mediaType = MediaType.TV.name,
            posterPath = "/ggFHVNu6YYI5L9pCfOacjizRGt.jpg",
            backdropPath = "/tsRy63Mu5cu8etL1X7ZLyf7UP1M.jpg",
            overview = "A chemistry teacher turns to manufacturing methamphetamine.",
            genres = "Drama, Crime",
            castList = "Bryan Cranston, Aaron Paul",
            releaseDate = "2008-01-20",
            totalSeasons = 5,
            totalEpisodes = 62,
            watchedEpisodes = 62,
            currentSeason = 5,
            userStatus = UserStatus.COMPLETED.name,
            userRating = 9.5f,
            userNotes = "Masterpiece finale",
            lastUpdated = 1700000000000L
        )
        val episodes = listOf(
            WatchedEpisodeEntity(mediaKey = breakingBad.mediaKey, seasonNumber = 1, episodeNumber = 1),
            WatchedEpisodeEntity(mediaKey = breakingBad.mediaKey, seasonNumber = 5, episodeNumber = 16)
        )
        val dismissed = listOf(
            DismissedRecommendationEntity(
                mediaKey = "movie_999",
                tmdbId = 999,
                isMovie = true,
                title = "Noise Pick"
            )
        )
        val sampleSettings = AppSettings(
            themePreference = ThemePreference.DARK,
            compactCards = true,
            autoSyncGoogleDocs = true,
            googleUserEmail = "rz@example.com",
            googleUserName = "RZ User"
        )

        val docContent = service.buildDualFormatDocumentContent(
            items = listOf(breakingBad),
            settings = sampleSettings,
            syncTimestampMs = 1700000000000L,
            watchedEpisodes = episodes,
            dismissedRecommendations = dismissed
        )

        assertTrue(docContent.contains("MEDIA TRACKER BY RZ"))
        assertTrue(docContent.contains("Breaking Bad [TV Series]"))
        assertTrue(docContent.contains(GoogleDocsSyncService.JSON_START_MARKER))
        assertTrue(docContent.contains(GoogleDocsSyncService.JSON_END_MARKER))

        val restored = service.parseBackupPayloadFromDocText(docContent)
        assertEquals(3, restored.schemaVersion)
        assertEquals(1, restored.records.size)
        assertEquals("tv_1396", restored.records[0].mediaKey)
        assertEquals("Breaking Bad", restored.records[0].title)
        assertEquals(9.5f, restored.records[0].userRating, 0.01f)
        assertEquals(2, restored.watchedEpisodes.orEmpty().size)
        assertEquals(1, restored.dismissedRecommendations.orEmpty().size)
        assertEquals(true, restored.preferences?.compactCards)

        val extractedId = GoogleDocsSyncService.extractDocIdFromInput(
            "https://docs.google.com/document/d/1AbCdEfGhIjKlMnOpQrStUvWxYz_123/edit?usp=sharing"
        )
        assertEquals("1AbCdEfGhIjKlMnOpQrStUvWxYz_123", extractedId)
    }

    @Test
    fun `legacy v2 json backup restores cleanly and normalizes keys`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val service = GoogleDocsSyncService(context)

        val legacyV2Json = """
            ${GoogleDocsSyncService.JSON_START_MARKER}
            {
              "schemaVersion": 2,
              "records": [
                {
                  "tmdbId": 550,
                  "title": "Fight Club",
                  "mediaType": "MOVIE",
                  "totalSeasons": 1,
                  "totalEpisodes": 1,
                  "watchedEpisodes": 1,
                  "currentSeason": 1,
                  "userStatus": "COMPLETED",
                  "userRating": 9.0,
                  "userNotes": "Classic",
                  "lastUpdated": 1690000000000
                }
              ]
            }
            ${GoogleDocsSyncService.JSON_END_MARKER}
        """.trimIndent()

        val payload = service.parseBackupPayloadFromDocText(legacyV2Json)
        assertEquals(1, payload.records.size)
        val normalized = payload.records[0].normalized()
        assertEquals("movie_550", normalized.mediaKey)
        assertTrue(normalized.isMovie)
        assertEquals(9.0f, normalized.userRating, 0.01f)
        assertEquals(0, payload.watchedEpisodes.orEmpty().size)
    }

    @Test
    fun `local json backup export and import roundtrip`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val service = GoogleDocsSyncService(context)

        val movie = MediaEntity(
            mediaKey = buildMediaKey(129, isMovie = true),
            tmdbId = 129,
            isMovie = true,
            title = "Spirited Away",
            mediaType = MediaType.ANIME.name,
            posterPath = null,
            backdropPath = null,
            overview = "A young girl enters a spirit world.",
            genres = "Animation, Fantasy",
            castList = "Rumi Hiiragi",
            releaseDate = "2001-07-20",
            totalSeasons = 1,
            totalEpisodes = 1,
            watchedEpisodes = 1,
            userStatus = UserStatus.COMPLETED.name,
            userRating = 9.5f
        )
        val eps = listOf(WatchedEpisodeEntity(mediaKey = "tv_1396", seasonNumber = 1, episodeNumber = 2))
        val dismissed = listOf(
            DismissedRecommendationEntity(
                mediaKey = "movie_42",
                tmdbId = 42,
                isMovie = true,
                title = "Skip Me"
            )
        )

        val json = service.buildLocalJsonBackup(listOf(movie), eps, dismissed, AppSettings())
        val parsed = service.parseLocalJsonBackup(json)

        assertEquals(1, parsed.records.size)
        assertEquals("movie_129", parsed.records[0].mediaKey)
        assertTrue(parsed.records[0].isMovie)
        assertEquals(MediaType.ANIME, parsed.records[0].parsedMediaType)
        assertEquals(1, parsed.watchedEpisodes.orEmpty().size)
        assertEquals(1, parsed.dismissedRecommendations.orEmpty().size)
    }

    @Test
    fun `migration 2 to 3 preserves data and separates same tmdbId movie vs tv`() {
        runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_v2_v3.db"
        context.deleteDatabase(dbName)

        // Create a v2 schema database manually
        val rawDb: SQLiteDatabase = context.openOrCreateDatabase(dbName, Context.MODE_PRIVATE, null)
        rawDb.execSQL(
            """
            CREATE TABLE media_library (
                tmdbId INTEGER NOT NULL PRIMARY KEY,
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
                runtimeMinutes INTEGER NOT NULL DEFAULT 0,
                lastUpdated INTEGER NOT NULL
            )
            """.trimIndent()
        )
        rawDb.execSQL(
            """
            INSERT INTO media_library VALUES (
                100, 'Sample Series', 'TV', NULL, NULL, 'Overview', 'Drama', 'Actor A',
                '2020-01-01', 2, 16, 8, 1, 'WATCHING', 8.5, 'Good', 45, 1700000000000
            )
            """.trimIndent()
        )
        rawDb.version = 2
        rawDb.close()

        // Open with Room v3 and run MIGRATION_2_3
        val roomDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()

        val dao = roomDb.mediaDao()
        val migrated = dao.getMediaByKey("tv_100")
        assertEquals("Sample Series", migrated?.title)
        assertFalse(migrated?.isMovie ?: true)
        assertTrue(migrated?.reminderEnabled ?: false)

        // Verify same numeric tmdbId movie & tv coexist without collision
        dao.upsertMedia(
            MediaEntity(
                mediaKey = buildMediaKey(100, isMovie = true),
                tmdbId = 100,
                isMovie = true,
                title = "Same ID Movie",
                mediaType = MediaType.MOVIE.name,
                posterPath = null,
                backdropPath = null,
                overview = "Movie overview",
                genres = "Drama",
                castList = "Actor B",
                releaseDate = "2022-05-01",
                totalSeasons = 1,
                totalEpisodes = 1,
                watchedEpisodes = 1,
                userStatus = UserStatus.COMPLETED.name
            )
        )
        val all = dao.getAllMediaSnapshot()
        assertEquals(2, all.size)
        assertEquals("Same ID Movie", dao.getMediaByKey("movie_100")?.title)
        assertEquals("Sample Series", dao.getMediaByKey("tv_100")?.title)

        roomDb.close()
        context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `recommendation bayesian rating consensus and dropped penalty scoring`() {
        val highConfidence = MediaRepository.computeBayesianRating(voteAverage = 8.6, voteCount = 12000)
        val lowVoteHype = MediaRepository.computeBayesianRating(voteAverage = 9.5, voteCount = 12)
        assertTrue(highConfidence > lowVoteHype)

        val crimeDrama = TmdbMediaSummaryDto(
            id = 1,
            mediaType = "movie",
            title = "Serious Crime Film",
            voteAverage = 8.2,
            voteCount = 5000,
            genreIds = listOf(18, 80),
            originalLanguage = "en",
            popularity = 60.0
        )
        val sitcom = TmdbMediaSummaryDto(
            id = 2,
            mediaType = "tv",
            name = "Goofy Comedy Show",
            voteAverage = 8.1,
            voteCount = 4000,
            genreIds = listOf(35, 10751),
            originalLanguage = "en",
            popularity = 80.0
        )
        val consensusPick = TmdbMediaSummaryDto(
            id = 3,
            mediaType = "movie",
            title = "Multi-Seed Favorite",
            voteAverage = 8.0,
            voteCount = 4500,
            genreIds = listOf(18, 53),
            originalLanguage = "ko",
            popularity = 50.0
        )

        val ranked = MediaRepository.scoreRecommendationCandidates(
            candidates = listOf(
                Triple(crimeDrama, 1, "Because you liked Breaking Bad"),
                Triple(sitcom, 1, "Popular"),
                Triple(consensusPick, 3, "Matches 3 favorites")
            ),
            droppedGenrePenalties = mapOf(35 to 3),
            preferredLanguages = setOf("en", "ko"),
            seriousOnly = true
        )

        assertEquals(3, ranked[0].dto.id) // consensus bonus pushes to #1
        assertEquals(1, ranked[1].dto.id) // serious drama ranks ahead of dropped sitcom genre
        assertEquals(2, ranked[2].dto.id)
    }

    @Test
    fun `gemini interactions response parser reads steps model_output text json`() {
        val mockResponse = """
            {
              "id": "int_abc123",
              "status": "completed",
              "steps": [
                { "type": "user_input", "content": [{ "type": "text", "text": "prompt" }] },
                { "type": "thought", "summary": [{ "type": "text", "text": "thinking..." }] },
                {
                  "type": "model_output",
                  "content": [
                    {
                      "type": "text",
                      "text": "{\"taste_summary\":\"Gritty prestige crime dramas\",\"picks\":[{\"title\":\"Sicario\",\"year\":2015,\"media_type\":\"movie\",\"reason\":\"Tense moral thriller matching your top-rated picks.\"}]}"
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val extracted = GeminiRecommendationService.extractTextFromInteractionsResponse(mockResponse)
        val parsed = GeminiRecommendationService.parseRecommendationsJson(extracted)

        assertEquals("Gritty prestige crime dramas", parsed.tasteSummary)
        assertEquals(1, parsed.picks.size)
        assertEquals("Sicario", parsed.picks[0].title)
        assertEquals(2015, parsed.picks[0].year)
        assertEquals("movie", parsed.picks[0].mediaType)
    }

    @Test
    fun `google docs sync refuses to overwrite with empty library by default`() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val service = GoogleDocsSyncService(context)
            val result = service.syncToGoogleDoc(
                accessToken = "dummy-token",
                items = emptyList(),
                settings = AppSettings(syncedGoogleDocId = "doc_123")
            )
            assertTrue(result.isFailure)
            assertTrue(
                result.exceptionOrNull()?.message?.contains("Safety guard", ignoreCase = true) == true
            )
        }
    }
}
