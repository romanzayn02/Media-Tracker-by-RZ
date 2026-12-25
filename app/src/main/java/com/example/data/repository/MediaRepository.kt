package com.example.data.repository

import com.example.data.local.DismissedRecommendationEntity
import com.example.data.local.MediaDao
import com.example.data.local.MediaEntity
import com.example.data.local.MediaType
import com.example.data.local.UserStatus
import com.example.data.local.WatchedEpisodeEntity
import com.example.data.local.buildMediaKey
import com.example.data.remote.GeminiRecommendationService
import com.example.data.remote.TmdbApiService
import com.example.data.remote.TmdbCollectionDetailDto
import com.example.data.remote.TmdbCollectionSummaryDto
import com.example.data.remote.TmdbEpisodeDto
import com.example.data.remote.TmdbMediaSummaryDto
import com.example.data.remote.TmdbMovieDetailDto
import com.example.data.remote.TmdbPersonDetailDto
import com.example.data.remote.TmdbPersonSearchResultDto
import com.example.data.remote.TmdbSeasonDetailDto
import com.example.data.remote.TmdbTvDetailDto
import com.example.data.remote.currentIsoDateString
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import java.util.Locale
import kotlin.math.abs
import kotlin.random.Random

enum class DiscoverSearchMode(val displayName: String) {
    ALL("All"),
    MEDIA("Series & Movies"),
    PEOPLE("People & Crew"),
    FRANCHISES("Franchises")
}

enum class ForYouFilter(val label: String) {
    ALL("All"),
    MOVIES("Movies"),
    TV("TV Series"),
    ANIME("Anime"),
    SERIOUS("Serious")
}

enum class DiscoverCategory(
    val title: String,
    val subtitle: String,
    val supportsSort: Boolean
) {
    FOR_YOU(
        title = "For You",
        subtitle = "Smart picks learned from your tracked ratings & completed titles",
        supportsSort = false
    ),
    AI_PICKS(
        title = "AI Picks",
        subtitle = "Mood-matched recommendations powered by Gemini",
        supportsSort = false
    ),
    TRENDING_NOW(
        title = "Trending",
        subtitle = "Most talked-about series, anime, and films this week",
        supportsSort = false
    ),
    TOP_RATED(
        title = "Top Rated",
        subtitle = "Critically acclaimed series and feature films",
        supportsSort = false
    ),
    POPULAR_MOVIES(
        title = "Movies",
        subtitle = "Essential box-office hits and acclaimed feature films",
        supportsSort = true
    ),
    SCI_FI(
        title = "Sci-Fi",
        subtitle = "Speculative worlds, dystopias, and sci-fi series",
        supportsSort = true
    ),
    MYSTERY(
        title = "Mystery",
        subtitle = "Psychological thrillers and slow-burn puzzles",
        supportsSort = true
    ),
    ANIME_HUB(
        title = "Anime",
        subtitle = "Japanese animation across seinen, shonen, and drama",
        supportsSort = true
    ),
    ACCLAIMED_DRAMA(
        title = "Drama",
        subtitle = "Prestige character studies and acclaimed series",
        supportsSort = true
    ),
    ACTION_CRIME(
        title = "Crime & Action",
        subtitle = "Detective noir, heists, and high-stakes drama",
        supportsSort = true
    ),
    CURRENTLY_AIRING(
        title = "Airing Now",
        subtitle = "Series currently releasing new episodes",
        supportsSort = false
    )
}

enum class DiscoverSortOption(
    val displayName: String,
    val tvSortParam: String,
    val movieSortParam: String
) {
    MOST_POPULAR("Most Popular", "popularity.desc", "popularity.desc"),
    HIGHEST_RATED("Highest Rated", "vote_average.desc", "vote_average.desc"),
    NEWEST_FIRST("Newest First", "first_air_date.desc", "primary_release_date.desc")
}

data class DiscoverPageResult(
    val items: List<TmdbMediaSummaryDto>,
    val page: Int,
    val totalPages: Int,
    val patternSummary: String? = null,
    val matchingPeople: List<TmdbPersonSearchResultDto> = emptyList(),
    val matchingCollections: List<TmdbCollectionSummaryDto> = emptyList()
)

data class ScoredCandidate(
    val dto: TmdbMediaSummaryDto,
    val score: Double,
    val consensusCount: Int,
    val reason: String
)

data class EpisodeLogUndoSnapshot(
    val previousEntity: MediaEntity,
    val addedEpisode: WatchedEpisodeEntity? = null,
    val description: String
)

class MediaRepository(
    private val mediaDao: MediaDao,
    private val apiService: TmdbApiService,
    private val geminiService: GeminiRecommendationService = GeminiRecommendationService()
) {
    companion object {
        const val EXCLUDED_TV_GENRES_DOC_TALK = "99,10763,10764,10766,10767"
        const val EXCLUDED_TV_GENRES_KIDS = "10762"
        const val EXCLUDED_MOVIE_GENRES_DOC = "99"
        const val EXCLUDED_MOVIE_GENRES_FAMILY = "10751"

        private val SERIOUS_GENRE_IDS = setOf(18, 80, 53, 9648, 878, 10768, 10752, 36)

        /**
         * Bayesian weighted rating score balancing rating value vs vote count so low-vote hype
         * titles never outrank critically acclaimed classics.
         */
        fun computeBayesianRating(voteAverage: Double, voteCount: Int, globalMean: Double = 7.1, minVotes: Double = 450.0): Double {
            if (voteCount <= 0 || voteAverage <= 0.0) return 0.0
            val v = voteCount.toDouble()
            return (v / (v + minVotes)) * voteAverage + (minVotes / (v + minVotes)) * globalMean
        }

        /**
         * Pure scoring helper (unit-testable) ranking recommendation candidates using:
         * - Bayesian quality rating
         * - Multi-seed consensus bonus (items recommended by multiple favorites jump to top!)
         * - Serious/mature tone alignment
         * - Anti-preference penalty for genres the user repeatedly dropped
         */
        fun scoreRecommendationCandidates(
            candidates: List<Triple<TmdbMediaSummaryDto, Int, String>>,
            droppedGenrePenalties: Map<Int, Int>,
            preferredLanguages: Set<String>,
            seriousOnly: Boolean = false
        ): List<ScoredCandidate> {
            return candidates.map { (dto, consensusCount, reason) ->
                val rating = dto.voteAverage ?: 0.0
                val votes = dto.voteCount ?: 0
                val bayesian = computeBayesianRating(rating, votes)
                val consensusBonus = (consensusCount - 1).coerceAtLeast(0) * 1.45
                val popularityTieBreak = ((dto.popularity ?: 0.0).coerceAtMost(200.0)) / 400.0

                val ids = dto.genreIds.orEmpty()
                val seriousBonus = if (ids.any { it in SERIOUS_GENRE_IDS }) 0.45 else 0.0
                val lightPenalty = if (seriousOnly && ids.any { it in setOf(35, 10751, 10762) } && ids.none { it in setOf(18, 80, 53, 9648) }) -2.5 else 0.0

                val dropPenalty = ids.sumOf { (droppedGenrePenalties[it] ?: 0) }.coerceAtMost(6) * 0.35
                val langBonus = if (preferredLanguages.isNotEmpty() &&
                    preferredLanguages.contains(dto.originalLanguage?.lowercase(Locale.US))
                ) 0.35 else 0.0

                val totalScore = bayesian + consensusBonus + popularityTieBreak + seriousBonus + lightPenalty + langBonus - dropPenalty
                ScoredCandidate(
                    dto = dto,
                    score = totalScore,
                    consensusCount = consensusCount,
                    reason = reason
                )
            }.sortedByDescending { it.score }
        }
    }

    val allTrackedMedia: Flow<List<MediaEntity>> = mediaDao.getAllMedia()
    val allDismissedRecommendations: Flow<List<DismissedRecommendationEntity>> = mediaDao.observeAllDismissed()

    fun observeMediaByKey(mediaKey: String): Flow<MediaEntity?> = mediaDao.observeMediaByKey(mediaKey)
    fun observeWatchedEpisodes(mediaKey: String): Flow<List<WatchedEpisodeEntity>> = mediaDao.observeWatchedEpisodes(mediaKey)

    suspend fun getLocalMediaByKey(mediaKey: String): MediaEntity? = mediaDao.getMediaByKey(mediaKey)
    suspend fun getAllMediaSnapshot(): List<MediaEntity> = mediaDao.getAllMediaSnapshot()
    suspend fun getAllWatchedEpisodesSnapshot(): List<WatchedEpisodeEntity> = mediaDao.getAllWatchedEpisodesSnapshot()
    suspend fun getAllDismissedSnapshot(): List<DismissedRecommendationEntity> = mediaDao.getAllDismissedSnapshot()
    suspend fun getWatchedEpisodes(mediaKey: String): List<WatchedEpisodeEntity> = mediaDao.getWatchedEpisodes(mediaKey)

    suspend fun upsertMedia(media: MediaEntity) {
        mediaDao.upsertMedia(media.normalized().copy(lastUpdated = System.currentTimeMillis()))
    }

    suspend fun restoreSnapshot(entity: MediaEntity, removedEpisode: WatchedEpisodeEntity?) {
        mediaDao.upsertMedia(entity)
        if (removedEpisode != null) {
            mediaDao.deleteWatchedEpisode(
                removedEpisode.mediaKey,
                removedEpisode.seasonNumber,
                removedEpisode.episodeNumber
            )
        }
    }

    suspend fun deleteMedia(media: MediaEntity) {
        mediaDao.deleteMediaAndEpisodes(media.mediaKey)
    }

    suspend fun deleteCompletedMedia() {
        mediaDao.deleteCompletedMedia()
    }

    suspend fun deleteAllMedia() {
        mediaDao.deleteAllMedia()
    }

    suspend fun restoreMediaLibrary(
        items: List<MediaEntity>,
        episodes: List<WatchedEpisodeEntity> = emptyList(),
        dismissed: List<DismissedRecommendationEntity> = emptyList()
    ): Int = mediaDao.mergeCloudRecordsPreservingLocal(items, episodes, dismissed)

    suspend fun dismissRecommendation(summary: TmdbMediaSummaryDto) {
        mediaDao.upsertDismissed(
            DismissedRecommendationEntity(
                mediaKey = summary.mediaKey,
                tmdbId = summary.id,
                isMovie = summary.isMovieCandidate,
                title = summary.resolvedTitle,
                dismissedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun restoreDismissedRecommendation(mediaKey: String) {
        mediaDao.deleteDismissed(mediaKey)
    }

    suspend fun clearAllDismissed() {
        mediaDao.clearAllDismissed()
    }

    /**
     * Smoothly maps a legacy flat `watchedEpisodes` count onto explicit `WatchedEpisodeEntity` rows
     * the first time a series is opened with real TMDB season metadata.
     */
    suspend fun seedEpisodeChecklistFromLegacyCount(
        media: MediaEntity,
        seasonCounts: List<Pair<Int, Int>> // sorted (seasonNumber, episodeCount) for seasonNumber > 0
    ): List<WatchedEpisodeEntity> {
        if (media.isMovie) return mediaDao.getWatchedEpisodes(media.mediaKey)
        val totalStandard = seasonCounts.sumOf { it.second }
        val targetWatched = if (media.parsedUserStatus == UserStatus.COMPLETED) {
            maxOf(media.watchedEpisodes, totalStandard)
        } else {
            media.watchedEpisodes
        }
        if (targetWatched <= 0) return mediaDao.getWatchedEpisodes(media.mediaKey)

        val existing = mediaDao.getWatchedEpisodes(media.mediaKey)
        // If already seeded (and not a Completed show missing rows), keep user's exact selections
        if (existing.isNotEmpty() && (media.parsedUserStatus != UserStatus.COMPLETED || existing.size >= targetWatched)) {
            return existing
        }

        var remaining = targetWatched
        val seeded = mutableListOf<WatchedEpisodeEntity>()
        val now = System.currentTimeMillis()
        for ((sNum, epCount) in seasonCounts.sortedBy { it.first }) {
            if (remaining <= 0) break
            val takeInSeason = remaining.coerceAtMost(epCount)
            for (ep in 1..takeInSeason) {
                seeded.add(WatchedEpisodeEntity(media.mediaKey, sNum, ep, now))
            }
            remaining -= takeInSeason
        }
        if (seeded.isNotEmpty()) {
            mediaDao.upsertWatchedEpisodes(seeded)
        }
        return seeded
    }

    suspend fun toggleEpisodeWatched(
        media: MediaEntity,
        seasonNumber: Int,
        episodeNumber: Int,
        isCurrentlyWatched: Boolean,
        autoCompleteOnMax: Boolean = true
    ): MediaEntity {
        if (media.isMovie || media.isUnreleased) return media
        if (isCurrentlyWatched) {
            mediaDao.deleteWatchedEpisode(media.mediaKey, seasonNumber, episodeNumber)
        } else {
            mediaDao.upsertWatchedEpisode(
                WatchedEpisodeEntity(media.mediaKey, seasonNumber, episodeNumber, System.currentTimeMillis())
            )
        }
        val watchedCount = mediaDao.getWatchedEpisodeCount(media.mediaKey)
        val updatedCount = watchedCount.coerceAtMost(media.totalEpisodes.coerceAtLeast(watchedCount))
        val updatedStatus = when {
            autoCompleteOnMax && media.totalEpisodes > 0 && updatedCount >= media.totalEpisodes ->
                UserStatus.COMPLETED.name
            updatedCount == 0 -> UserStatus.PLAN_TO_WATCH.name
            media.userStatus == UserStatus.PLAN_TO_WATCH.name || media.userStatus == UserStatus.COMPLETED.name ->
                UserStatus.WATCHING.name
            else -> media.userStatus
        }
        val nextSeason = if (!isCurrentlyWatched) seasonNumber.coerceAtLeast(1) else media.currentSeason
        val updated = media.copy(
            watchedEpisodes = updatedCount,
            currentSeason = nextSeason.coerceIn(1, media.totalSeasons.coerceAtLeast(1)),
            userStatus = updatedStatus,
            reminderEnabled = if (updatedStatus == UserStatus.WATCHING.name) true else media.reminderEnabled,
            lastUpdated = System.currentTimeMillis()
        )
        mediaDao.upsertMedia(updated)
        return updated
    }

    suspend fun markEpisodesUpTo(
        media: MediaEntity,
        seasonCounts: List<Pair<Int, Int>>,
        targetSeason: Int,
        targetEpisode: Int,
        autoCompleteOnMax: Boolean = true
    ): MediaEntity {
        if (media.isMovie || media.isUnreleased) return media
        val now = System.currentTimeMillis()
        val batch = mutableListOf<WatchedEpisodeEntity>()
        for ((sNum, epCount) in seasonCounts.sortedBy { it.first }) {
            if (sNum < targetSeason) {
                for (ep in 1..epCount) {
                    batch.add(WatchedEpisodeEntity(media.mediaKey, sNum, ep, now))
                }
            } else if (sNum == targetSeason) {
                for (ep in 1..targetEpisode.coerceAtMost(epCount)) {
                    batch.add(WatchedEpisodeEntity(media.mediaKey, sNum, ep, now))
                }
            }
        }
        if (batch.isNotEmpty()) {
            mediaDao.upsertWatchedEpisodes(batch)
        }
        val totalChecked = mediaDao.getWatchedEpisodeCount(media.mediaKey)
        val status = when {
            autoCompleteOnMax && media.totalEpisodes > 0 && totalChecked >= media.totalEpisodes ->
                UserStatus.COMPLETED.name
            totalChecked == 0 -> UserStatus.PLAN_TO_WATCH.name
            else -> UserStatus.WATCHING.name
        }
        val updated = media.copy(
            watchedEpisodes = totalChecked,
            currentSeason = targetSeason.coerceIn(1, media.totalSeasons.coerceAtLeast(1)),
            userStatus = status,
            reminderEnabled = if (status == UserStatus.WATCHING.name) true else media.reminderEnabled,
            lastUpdated = now
        )
        mediaDao.upsertMedia(updated)
        return updated
    }

    suspend fun setSeasonAllWatched(
        media: MediaEntity,
        seasonNumber: Int,
        episodeCount: Int,
        markWatched: Boolean,
        autoCompleteOnMax: Boolean = true
    ): MediaEntity {
        if (media.isMovie || media.isUnreleased) return media
        val now = System.currentTimeMillis()
        if (markWatched) {
            val batch = (1..episodeCount).map { ep ->
                WatchedEpisodeEntity(media.mediaKey, seasonNumber, ep, now)
            }
            mediaDao.upsertWatchedEpisodes(batch)
        } else {
            mediaDao.deleteWatchedEpisodesInSeason(media.mediaKey, seasonNumber)
        }
        val totalChecked = mediaDao.getWatchedEpisodeCount(media.mediaKey)
        val status = when {
            autoCompleteOnMax && media.totalEpisodes > 0 && totalChecked >= media.totalEpisodes ->
                UserStatus.COMPLETED.name
            totalChecked == 0 -> UserStatus.PLAN_TO_WATCH.name
            else -> UserStatus.WATCHING.name
        }
        val updated = media.copy(
            watchedEpisodes = totalChecked,
            currentSeason = if (markWatched) seasonNumber.coerceIn(1, media.totalSeasons.coerceAtLeast(1)) else media.currentSeason,
            userStatus = status,
            lastUpdated = now
        )
        mediaDao.upsertMedia(updated)
        return updated
    }

    suspend fun syncEpisodeCountFromLegacyUpdate(
        media: MediaEntity,
        newStatus: UserStatus,
        newSeason: Int,
        newWatchedEpisodes: Int,
        newRating: Float,
        newNotes: String,
        seasonCounts: List<Pair<Int, Int>>? = null
    ): MediaEntity {
        val now = System.currentTimeMillis()
        val updated = media.copy(
            userStatus = newStatus.name,
            userRating = newRating,
            currentSeason = newSeason,
            watchedEpisodes = newWatchedEpisodes,
            userNotes = newNotes,
            reminderEnabled = if (!media.isMovie && newStatus == UserStatus.WATCHING) true else media.reminderEnabled,
            lastUpdated = now
        )
        mediaDao.upsertMedia(updated)

        if (!media.isMovie && !seasonCounts.isNullOrEmpty()) {
            mediaDao.deleteWatchedEpisodesForMedia(media.mediaKey)
            if (newWatchedEpisodes > 0) {
                var rem = newWatchedEpisodes
                val rows = mutableListOf<WatchedEpisodeEntity>()
                for ((sNum, epCount) in seasonCounts.sortedBy { it.first }) {
                    if (rem <= 0) break
                    val takeCount = rem.coerceAtMost(epCount)
                    for (ep in 1..takeCount) {
                        rows.add(WatchedEpisodeEntity(media.mediaKey, sNum, ep, now))
                    }
                    rem -= takeCount
                }
                if (rows.isNotEmpty()) mediaDao.upsertWatchedEpisodes(rows)
            }
        }
        return updated
    }

    suspend fun incrementEpisode(
        media: MediaEntity,
        autoCompleteOnMax: Boolean = true,
        seasonCounts: List<Pair<Int, Int>>? = null
    ): EpisodeLogUndoSnapshot {
        if (media.isMovie || media.isUnreleased) {
            return EpisodeLogUndoSnapshot(media, null, "Cannot increment episode")
        }
        val maxEpisodes = if (media.totalEpisodes > 0) media.totalEpisodes else Int.MAX_VALUE
        val nextWatched = (media.watchedEpisodes + 1).coerceAtMost(maxEpisodes)

        var addedEpRow: WatchedEpisodeEntity? = null
        var computedSeason = media.currentSeason
        if (!seasonCounts.isNullOrEmpty()) {
            var remaining = nextWatched
            for ((sNum, epCount) in seasonCounts.sortedBy { it.first }) {
                if (remaining <= epCount) {
                    computedSeason = sNum
                    addedEpRow = WatchedEpisodeEntity(media.mediaKey, sNum, remaining, System.currentTimeMillis())
                    mediaDao.upsertWatchedEpisode(addedEpRow)
                    break
                }
                remaining -= epCount
            }
        }

        val updatedStatus = when {
            autoCompleteOnMax && media.totalEpisodes > 0 && nextWatched >= media.totalEpisodes ->
                UserStatus.COMPLETED.name
            nextWatched > 0 && media.userStatus == UserStatus.PLAN_TO_WATCH.name ->
                UserStatus.WATCHING.name
            else -> media.userStatus
        }
        val updated = media.copy(
            watchedEpisodes = nextWatched,
            currentSeason = computedSeason.coerceIn(1, media.totalSeasons.coerceAtLeast(1)),
            userStatus = updatedStatus,
            reminderEnabled = if (updatedStatus == UserStatus.WATCHING.name) true else media.reminderEnabled,
            lastUpdated = System.currentTimeMillis()
        )
        mediaDao.upsertMedia(updated)
        val desc = if (addedEpRow != null) {
            String.format(Locale.US, "Logged %s S%02d · E%02d", media.title, addedEpRow.seasonNumber, addedEpRow.episodeNumber)
        } else {
            "Logged ${media.title} Ep $nextWatched/${media.totalEpisodes}"
        }
        return EpisodeLogUndoSnapshot(media, addedEpRow, desc)
    }

    suspend fun markMovieWatchedLocal(media: MediaEntity): MediaEntity {
        if (media.isUnreleased) return media
        val updated = media.copy(
            watchedEpisodes = 1,
            currentSeason = 1,
            userStatus = UserStatus.COMPLETED.name,
            lastUpdated = System.currentTimeMillis()
        )
        mediaDao.upsertMedia(updated)
        return updated
    }

    suspend fun fetchSeasonDetails(
        seriesId: Int,
        seasonNumber: Int,
        language: String = "en-US"
    ): Result<TmdbSeasonDetailDto> = runCatching {
        apiService.getTvSeasonDetails(seriesId = seriesId, seasonNumber = seasonNumber, language = language)
    }

    suspend fun searchMultiMediaPage(
        query: String,
        searchMode: DiscoverSearchMode = DiscoverSearchMode.ALL,
        page: Int = 1,
        hideDocsAndTalkShows: Boolean = true,
        language: String = "en-US",
        includeAdult: Boolean = false
    ): Result<DiscoverPageResult> = runCatching {
        val trimmed = query.trim()
        when (searchMode) {
            DiscoverSearchMode.PEOPLE -> {
                val personResp = apiService.searchPerson(
                    query = trimmed,
                    includeAdult = includeAdult,
                    language = language,
                    page = page
                )
                DiscoverPageResult(
                    items = emptyList(),
                    page = personResp.page,
                    totalPages = personResp.totalPages.coerceAtLeast(1),
                    matchingPeople = personResp.results.orEmpty()
                )
            }

            DiscoverSearchMode.FRANCHISES -> coroutineScope {
                val colDeferred = async {
                    runCatching {
                        apiService.searchCollections(trimmed, includeAdult, language, page)
                    }.getOrNull()
                }
                val multiDeferred = async {
                    runCatching {
                        apiService.searchMulti(trimmed, includeAdult, language, page)
                    }.getOrNull()
                }
                val colResp = colDeferred.await()
                val multiResp = multiDeferred.await()
                val mediaItems = multiResp?.results.orEmpty().filter { dto ->
                    val type = dto.mediaType?.lowercase(Locale.US)
                    val isMedia = type == "tv" || type == "movie" || (type == null && (dto.title != null || dto.name != null))
                    isMedia && (!hideDocsAndTalkShows || !dto.isDocOrTalkOrReality)
                }
                DiscoverPageResult(
                    items = mediaItems,
                    page = colResp?.page ?: multiResp?.page ?: page,
                    totalPages = maxOf(colResp?.totalPages ?: 1, multiResp?.totalPages ?: 1).coerceAtLeast(1),
                    matchingCollections = colResp?.results.orEmpty()
                )
            }

            DiscoverSearchMode.MEDIA -> {
                val response = apiService.searchMulti(trimmed, includeAdult, language, page)
                val valid = response.results.filter { dto ->
                    val type = dto.mediaType?.lowercase(Locale.US)
                    val isMedia = type == "tv" || type == "movie" || (type == null && (dto.title != null || dto.name != null))
                    isMedia && (!hideDocsAndTalkShows || !dto.isDocOrTalkOrReality)
                }
                DiscoverPageResult(
                    items = valid,
                    page = response.page,
                    totalPages = response.totalPages.coerceAtLeast(1)
                )
            }

            DiscoverSearchMode.ALL -> coroutineScope {
                val multiDeferred = async {
                    apiService.searchMulti(trimmed, includeAdult, language, page)
                }
                val personDeferred = async {
                    if (page == 1) {
                        runCatching {
                            apiService.searchPerson(trimmed, includeAdult, language, 1).results.orEmpty().take(10)
                        }.getOrDefault(emptyList())
                    } else emptyList()
                }
                val collectionDeferred = async {
                    if (page == 1) {
                        runCatching {
                            apiService.searchCollections(trimmed, includeAdult, language, 1).results.orEmpty().take(8)
                        }.getOrDefault(emptyList())
                    } else emptyList()
                }
                val response = multiDeferred.await()
                val people = personDeferred.await()
                val collections = collectionDeferred.await()
                val valid = response.results.filter { dto ->
                    val type = dto.mediaType?.lowercase(Locale.US)
                    val isMedia = type == "tv" || type == "movie" || (type == null && (dto.title != null || dto.name != null))
                    isMedia && (!hideDocsAndTalkShows || !dto.isDocOrTalkOrReality)
                }
                DiscoverPageResult(
                    items = valid,
                    page = response.page,
                    totalPages = response.totalPages.coerceAtLeast(1),
                    matchingPeople = people,
                    matchingCollections = collections
                )
            }
        }
    }

    suspend fun fetchCategoryPage(
        category: DiscoverCategory,
        sortOption: DiscoverSortOption,
        page: Int = 1,
        libraryItems: List<MediaEntity>,
        dismissedKeys: Set<String> = emptySet(),
        forYouFilter: ForYouFilter = ForYouFilter.ALL,
        hideTrackedItems: Boolean = true,
        hideDocsAndTalkShows: Boolean = true,
        hideKidsAndFamily: Boolean = true,
        shuffleNonce: Int = 0,
        language: String = "en-US",
        includeAdult: Boolean = false
    ): Result<DiscoverPageResult> = runCatching {
        val trackedKeys = if (hideTrackedItems) libraryItems.map { it.mediaKey }.toSet() else emptySet()
        val tvWithout = buildList {
            if (hideDocsAndTalkShows) add(EXCLUDED_TV_GENRES_DOC_TALK)
            if (hideKidsAndFamily) add(EXCLUDED_TV_GENRES_KIDS)
        }.joinToString(",").takeIf { it.isNotBlank() }
        val movieWithout = buildList {
            if (hideDocsAndTalkShows) add(EXCLUDED_MOVIE_GENRES_DOC)
            if (hideKidsAndFamily) add(EXCLUDED_MOVIE_GENRES_FAMILY)
        }.joinToString(",").takeIf { it.isNotBlank() }
        val today = currentIsoDateString()

        val rawResult = when (category) {
            DiscoverCategory.FOR_YOU -> fetchPersonalizedForYouPage(
                libraryItems = libraryItems,
                dismissedKeys = dismissedKeys,
                forYouFilter = forYouFilter,
                hideTrackedItems = hideTrackedItems,
                hideDocsAndTalkShows = hideDocsAndTalkShows,
                hideKidsAndFamily = hideKidsAndFamily,
                page = page,
                shuffleNonce = shuffleNonce,
                language = language,
                includeAdult = includeAdult
            )

            DiscoverCategory.AI_PICKS -> DiscoverPageResult(
                items = emptyList(),
                page = 1,
                totalPages = 1
            )

            DiscoverCategory.TRENDING_NOW -> {
                val resp = apiService.getTrendingAllWeek(language = language, page = page)
                val filtered = resp.results.filter { dto ->
                    val type = dto.mediaType?.lowercase(Locale.US)
                    type == "tv" || type == "movie" || (type == null && (dto.title != null || dto.name != null))
                }
                DiscoverPageResult(filtered, resp.page, resp.totalPages.coerceAtLeast(1))
            }

            DiscoverCategory.TOP_RATED -> coroutineScope {
                val tvD = async { apiService.getTopRatedTv(language, page) }
                val mvD = async { apiService.getTopRatedMovies(language, page) }
                val tvResp = tvD.await()
                val mvResp = mvD.await()
                val combined = (tvResp.results.map { it.copy(mediaType = "tv") } +
                    mvResp.results.map { it.copy(mediaType = "movie") })
                    .sortedByDescending { computeBayesianRating(it.voteAverage ?: 0.0, it.voteCount ?: 0) }
                DiscoverPageResult(combined, page, maxOf(tvResp.totalPages, mvResp.totalPages).coerceAtLeast(1))
            }

            DiscoverCategory.SCI_FI -> {
                val minVotes = if (sortOption == DiscoverSortOption.HIGHEST_RATED) 200 else 40
                val resp = apiService.discoverTv(
                    withGenres = "10765", withoutGenres = tvWithout,
                    sortBy = sortOption.tvSortParam, minVoteCount = minVotes,
                    firstAirDateLte = today, includeAdult = includeAdult, language = language, page = page
                )
                DiscoverPageResult(resp.results.map { it.copy(mediaType = "tv") }, resp.page, resp.totalPages.coerceAtLeast(1))
            }

            DiscoverCategory.MYSTERY -> {
                val minVotes = if (sortOption == DiscoverSortOption.HIGHEST_RATED) 200 else 40
                val resp = apiService.discoverTv(
                    withGenres = "9648", withoutGenres = tvWithout,
                    sortBy = sortOption.tvSortParam, minVoteCount = minVotes,
                    firstAirDateLte = today, includeAdult = includeAdult, language = language, page = page
                )
                DiscoverPageResult(resp.results.map { it.copy(mediaType = "tv") }, resp.page, resp.totalPages.coerceAtLeast(1))
            }

            DiscoverCategory.ANIME_HUB -> {
                val minVotes = if (sortOption == DiscoverSortOption.HIGHEST_RATED) 140 else 30
                val resp = apiService.discoverTv(
                    withGenres = "16", withoutGenres = tvWithout, withOriginCountry = "JP",
                    sortBy = sortOption.tvSortParam, minVoteCount = minVotes,
                    firstAirDateLte = today, includeAdult = includeAdult, language = language, page = page
                )
                DiscoverPageResult(
                    resp.results.map {
                        it.copy(
                            mediaType = "tv",
                            genreIds = (it.genreIds.orEmpty() + 16).distinct(),
                            originCountry = (it.originCountry.orEmpty() + "JP").distinct()
                        )
                    },
                    resp.page, resp.totalPages.coerceAtLeast(1)
                )
            }

            DiscoverCategory.ACCLAIMED_DRAMA -> {
                val minVotes = if (sortOption == DiscoverSortOption.NEWEST_FIRST) 60 else 250
                val resp = apiService.discoverTv(
                    withGenres = "18", withoutGenres = tvWithout,
                    sortBy = sortOption.tvSortParam, minVoteCount = minVotes,
                    firstAirDateLte = today, includeAdult = includeAdult, language = language, page = page
                )
                DiscoverPageResult(resp.results.map { it.copy(mediaType = "tv") }, resp.page, resp.totalPages.coerceAtLeast(1))
            }

            DiscoverCategory.ACTION_CRIME -> {
                val minVotes = if (sortOption == DiscoverSortOption.HIGHEST_RATED) 200 else 60
                val resp = apiService.discoverTv(
                    withGenres = "10759|80", withoutGenres = tvWithout,
                    sortBy = sortOption.tvSortParam, minVoteCount = minVotes,
                    firstAirDateLte = today, includeAdult = includeAdult, language = language, page = page
                )
                DiscoverPageResult(resp.results.map { it.copy(mediaType = "tv") }, resp.page, resp.totalPages.coerceAtLeast(1))
            }

            DiscoverCategory.POPULAR_MOVIES -> {
                val minVotes = if (sortOption == DiscoverSortOption.HIGHEST_RATED) 400 else 100
                val resp = apiService.discoverMovies(
                    withoutGenres = movieWithout,
                    sortBy = sortOption.movieSortParam, minVoteCount = minVotes,
                    primaryReleaseDateLte = today, includeAdult = includeAdult, language = language, page = page
                )
                DiscoverPageResult(resp.results.map { it.copy(mediaType = "movie") }, resp.page, resp.totalPages.coerceAtLeast(1))
            }

            DiscoverCategory.CURRENTLY_AIRING -> {
                val resp = apiService.getOnTheAirTv(language = language, page = page)
                DiscoverPageResult(resp.results.map { it.copy(mediaType = "tv") }, resp.page, resp.totalPages.coerceAtLeast(1))
            }
        }

        val filtered = rawResult.items.filter { dto ->
            val keepTracked = !hideTrackedItems || !trackedKeys.contains(dto.mediaKey)
            val keepDismissed = !dismissedKeys.contains(dto.mediaKey)
            val keepDocTalk = !hideDocsAndTalkShows || !dto.isDocOrTalkOrReality
            val keepKids = !hideKidsAndFamily || !dto.isKidsOrFamily
            keepTracked && keepDismissed && keepDocTalk && keepKids
        }
        rawResult.copy(items = filtered)
    }

    /**
     * Re-engineered Local Recommendation Engine:
     * - Separate Movie (up to 3) & TV/Anime (up to 3) Seed Pools (unrated movies are never starved!)
     * - Multi-Seed Consensus Scoring across /recommendations + /similar
     * - Genre Intersection (AND) queries with Bayesian quality weighting & strict Kids/Talk/Unreleased filters
     * - Proper negative weighting for DROPPED titles
     */
    private suspend fun fetchPersonalizedForYouPage(
        libraryItems: List<MediaEntity>,
        dismissedKeys: Set<String>,
        forYouFilter: ForYouFilter,
        hideTrackedItems: Boolean,
        hideDocsAndTalkShows: Boolean,
        hideKidsAndFamily: Boolean,
        page: Int,
        shuffleNonce: Int,
        language: String,
        includeAdult: Boolean
    ): DiscoverPageResult = coroutineScope {
        val trackedKeys = if (hideTrackedItems) libraryItems.map { it.mediaKey }.toSet() else emptySet()
        val today = currentIsoDateString()
        val random = Random(shuffleNonce * 17 + page * 31)

        val tvWithout = buildList {
            if (hideDocsAndTalkShows) add(EXCLUDED_TV_GENRES_DOC_TALK)
            if (hideKidsAndFamily) add(EXCLUDED_TV_GENRES_KIDS)
        }.joinToString(",").takeIf { it.isNotBlank() }

        val movieWithout = buildList {
            if (hideDocsAndTalkShows) add(EXCLUDED_MOVIE_GENRES_DOC)
            if (hideKidsAndFamily) add(EXCLUDED_MOVIE_GENRES_FAMILY)
        }.joinToString(",").takeIf { it.isNotBlank() }

        val activeItems = libraryItems.filter { it.parsedUserStatus != UserStatus.DROPPED }

        // Separate Movie & TV/Anime Seed Pools so Movies are never starved by TV episode counts!
        val moviePool = activeItems.filter { it.isMovie }.sortedWith(
            compareByDescending<MediaEntity> { it.userRating >= 8.0f }
                .thenByDescending { it.userRating }
                .thenByDescending { it.parsedUserStatus == UserStatus.COMPLETED }
                .thenByDescending { it.lastUpdated }
        )
        val tvPool = activeItems.filter { !it.isMovie }.sortedWith(
            compareByDescending<MediaEntity> { it.userRating >= 8.0f }
                .thenByDescending { it.userRating }
                .thenByDescending { it.parsedUserStatus == UserStatus.WATCHING || it.parsedUserStatus == UserStatus.COMPLETED }
                .thenByDescending { it.lastUpdated }
        )

        val movieSeeds = if (shuffleNonce > 0) moviePool.take(15).shuffled(random).take(3) else moviePool.take(3)
        val tvSeeds = if (shuffleNonce > 0) tvPool.take(15).shuffled(random).take(3) else tvPool.take(3)
        val allSeeds = when (forYouFilter) {
            ForYouFilter.MOVIES -> if (movieSeeds.isNotEmpty()) movieSeeds else tvSeeds.take(2)
            ForYouFilter.TV -> if (tvSeeds.filter { it.parsedMediaType == MediaType.TV }.isNotEmpty()) {
                tvSeeds.filter { it.parsedMediaType == MediaType.TV }
            } else tvSeeds
            ForYouFilter.ANIME -> tvPool.filter { it.parsedMediaType == MediaType.ANIME }.take(4).ifEmpty { tvSeeds }
            ForYouFilter.ALL, ForYouFilter.SERIOUS -> (movieSeeds + tvSeeds)
        }

        // Compute genre affinities + proper negative DROPPED penalties (no coerceAtLeast bug!)
        val tvGenreWeights = mutableMapOf<Int, Int>()
        val movieGenreWeights = mutableMapOf<Int, Int>()
        val droppedGenrePenalties = mutableMapOf<Int, Int>()
        var hasAnimeInterest = false
        var hasMovieInterest = false

        libraryItems.forEach { entity ->
            val isDropped = entity.parsedUserStatus == UserStatus.DROPPED || (entity.userRating in 0.5f..4.5f)
            val baseWeight = when {
                isDropped -> -3
                entity.userRating >= 8.5f -> 5
                entity.userRating >= 7.5f -> 3
                entity.parsedUserStatus == UserStatus.COMPLETED -> 2
                entity.parsedUserStatus == UserStatus.WATCHING -> 2
                else -> 1
            }
            if (!isDropped) {
                if (entity.parsedMediaType == MediaType.ANIME) hasAnimeInterest = true
                if (entity.isMovie) hasMovieInterest = true
            }
            entity.genreList.forEach { gName ->
                mapGenreNameToTvGenreId(gName)?.let { gid ->
                    if (isDropped) {
                        droppedGenrePenalties[gid] = (droppedGenrePenalties[gid] ?: 0) + 1
                    }
                    tvGenreWeights[gid] = (tvGenreWeights[gid] ?: 0) + baseWeight
                }
                mapGenreNameToMovieGenreId(gName)?.let { gid ->
                    if (isDropped) {
                        droppedGenrePenalties[gid] = (droppedGenrePenalties[gid] ?: 0) + 1
                    }
                    movieGenreWeights[gid] = (movieGenreWeights[gid] ?: 0) + baseWeight
                }
            }
        }

        // Preferred language inferred from user's history
        val preferredLanguages = setOf("en", "ja", "ko").filter { code ->
            when (code) {
                "ja" -> hasAnimeInterest
                else -> true
            }
        }.toSet()

        if (allSeeds.isEmpty()) {
            val targetPage = if (shuffleNonce > 0) ((page + shuffleNonce) % 5) + 1 else page
            val starterResp = apiService.discoverMovies(
                withoutGenres = movieWithout,
                sortBy = "vote_average.desc",
                minVoteCount = 1200,
                primaryReleaseDateLte = today,
                includeAdult = includeAdult,
                language = language,
                page = targetPage
            )
            val items = starterResp.results
                .map { it.copy(mediaType = "movie", recommendationReason = "Acclaimed Starter Pick") }
                .filter { !trackedKeys.contains(it.mediaKey) && !dismissedKeys.contains(it.mediaKey) }
            return@coroutineScope DiscoverPageResult(
                items = if (shuffleNonce > 0) items.shuffled(random) else items,
                page = page,
                totalPages = starterResp.totalPages.coerceAtLeast(5),
                patternSummary = "Showing acclaimed starter picks — track & rate titles to refine"
            )
        }

        // 1. Fetch /recommendations for all seeds + /similar for top 2 seeds
        val seedRecDeferreds = allSeeds.map { seed ->
            async {
                runCatching {
                    val resp = if (seed.isMovie) {
                        apiService.getMovieRecommendations(seed.tmdbId, language, page)
                    } else {
                        apiService.getTvRecommendations(seed.tmdbId, language, page)
                    }
                    val reason = if (seed.userRating >= 7.5f) {
                        "Because you rated ${seed.title} ${String.format(Locale.US, "%.1f", seed.userRating)}"
                    } else {
                        "Similar taste to ${seed.title}"
                    }
                    resp.results.map { dto ->
                        dto.copy(mediaType = dto.mediaType ?: if (seed.isMovie) "movie" else "tv") to reason
                    }
                }.getOrDefault(emptyList())
            }
        }

        val seedSimilarDeferreds = allSeeds.take(2).map { seed ->
            async {
                runCatching {
                    val resp = if (seed.isMovie) {
                        apiService.getMovieSimilar(seed.tmdbId, language, page)
                    } else {
                        apiService.getTvSimilar(seed.tmdbId, language, page)
                    }
                    val reason = "Matches themes of ${seed.title}"
                    resp.results.map { dto ->
                        dto.copy(mediaType = dto.mediaType ?: if (seed.isMovie) "movie" else "tv") to reason
                    }
                }.getOrDefault(emptyList())
            }
        }

        // 2. High-quality Genre Intersection (AND = comma-separated!) Discover Queries
        val topMovieGenreIds = movieGenreWeights.entries
            .filter { it.value > 0 && it.key != 99 && (!hideKidsAndFamily || it.key != 10751) }
            .sortedByDescending { it.value }
            .map { it.key }
            .take(2)
        val topTvGenreIds = tvGenreWeights.entries
            .filter { it.value > 0 && it.key != 99 && (!hideKidsAndFamily || it.key != 10762) }
            .sortedByDescending { it.value }
            .map { it.key }
            .take(2)

        val discoverMovieDeferred = async {
            if (forYouFilter == ForYouFilter.TV || forYouFilter == ForYouFilter.ANIME || (!hasMovieInterest && forYouFilter != ForYouFilter.MOVIES)) {
                emptyList()
            } else {
                runCatching {
                    val genreAnd = if (forYouFilter == ForYouFilter.SERIOUS) "18,53" else topMovieGenreIds.joinToString(",").takeIf { it.isNotBlank() }
                    val discoverPage = if (shuffleNonce > 0) ((page + shuffleNonce - 1) % 6) + 1 else page
                    val resp = apiService.discoverMovies(
                        withGenres = genreAnd,
                        withoutGenres = movieWithout,
                        sortBy = "vote_average.desc",
                        minVoteCount = 500,
                        minVoteAverage = 7.2,
                        primaryReleaseDateLte = today,
                        includeAdult = includeAdult,
                        language = language,
                        page = discoverPage
                    )
                    resp.results.map { it.copy(mediaType = "movie") to "Critically acclaimed match for your taste" }
                }.getOrDefault(emptyList())
            }
        }

        val discoverTvDeferred = async {
            if (forYouFilter == ForYouFilter.MOVIES || forYouFilter == ForYouFilter.ANIME) {
                emptyList()
            } else {
                runCatching {
                    val genreAnd = if (forYouFilter == ForYouFilter.SERIOUS) "18,80" else topTvGenreIds.joinToString(",").takeIf { it.isNotBlank() }
                    val discoverPage = if (shuffleNonce > 0) ((page + shuffleNonce - 1) % 6) + 1 else page
                    val resp = apiService.discoverTv(
                        withGenres = genreAnd,
                        withoutGenres = tvWithout,
                        sortBy = "vote_average.desc",
                        minVoteCount = 240,
                        minVoteAverage = 7.5,
                        firstAirDateLte = today,
                        includeAdult = includeAdult,
                        language = language,
                        page = discoverPage
                    )
                    resp.results.map { it.copy(mediaType = "tv") to "Top-rated series matching your pattern" }
                }.getOrDefault(emptyList())
            }
        }

        val discoverAnimeDeferred = async {
            if (forYouFilter == ForYouFilter.MOVIES || forYouFilter == ForYouFilter.TV || (!hasAnimeInterest && forYouFilter != ForYouFilter.ANIME)) {
                emptyList()
            } else {
                runCatching {
                    val discoverPage = if (shuffleNonce > 0) ((page + shuffleNonce) % 5) + 1 else page
                    val resp = apiService.discoverTv(
                        withGenres = "16",
                        withoutGenres = tvWithout,
                        withOriginCountry = "JP",
                        sortBy = "vote_average.desc",
                        minVoteCount = 200,
                        minVoteAverage = 7.7,
                        firstAirDateLte = today,
                        includeAdult = includeAdult,
                        language = language,
                        page = discoverPage
                    )
                    resp.results.map {
                        it.copy(
                            mediaType = "tv",
                            genreIds = (it.genreIds.orEmpty() + 16).distinct(),
                            originCountry = (it.originCountry.orEmpty() + "JP").distinct()
                        ) to "Acclaimed anime matching your library"
                    }
                }.getOrDefault(emptyList())
            }
        }

        val allRaw = seedRecDeferreds.awaitAll().flatten() +
            seedSimilarDeferreds.awaitAll().flatten() +
            discoverMovieDeferred.await() +
            discoverTvDeferred.await() +
            discoverAnimeDeferred.await()

        // Aggregate consensus counts per mediaKey
        val candidateMap = LinkedHashMap<String, Triple<TmdbMediaSummaryDto, Int, String>>()
        for ((dto, reason) in allRaw) {
            val key = dto.mediaKey
            if (trackedKeys.contains(key) || dismissedKeys.contains(key)) continue
            if (dto.isUnreleased) continue
            if (hideDocsAndTalkShows && dto.isDocOrTalkOrReality) continue
            if (hideKidsAndFamily && dto.isKidsOrFamily) continue
            if (forYouFilter == ForYouFilter.MOVIES && !dto.isMovieCandidate) continue
            if (forYouFilter == ForYouFilter.TV && (dto.isMovieCandidate || dto.isAnimeCandidate)) continue
            if (forYouFilter == ForYouFilter.ANIME && !dto.isAnimeCandidate) continue
            if (forYouFilter == ForYouFilter.SERIOUS && dto.genreIds.orEmpty().none { it in SERIOUS_GENRE_IDS }) continue

            val existing = candidateMap[key]
            if (existing == null) {
                candidateMap[key] = Triple(dto, 1, reason)
            } else {
                val upgradedReason = if (existing.second == 1) {
                    "Recommended by multiple favorites in your library"
                } else existing.third
                candidateMap[key] = Triple(existing.first, existing.second + 1, upgradedReason)
            }
        }

        val scored = scoreRecommendationCandidates(
            candidates = candidateMap.values.toList(),
            droppedGenrePenalties = droppedGenrePenalties,
            preferredLanguages = preferredLanguages,
            seriousOnly = forYouFilter == ForYouFilter.SERIOUS
        )

        val finalItems = if (shuffleNonce > 0) {
            // Shuffle within top quality tiers so shuffle stays high-quality!
            scored.take(40).shuffled(random).map { it.dto.copy(recommendationReason = it.reason) }
        } else {
            scored.map { it.dto.copy(recommendationReason = it.reason) }
        }

        val seedLabels = allSeeds.take(3).joinToString(", ") { it.title }
        val summaryText = buildString {
            append("Learned from ")
            append(seedLabels)
            if (forYouFilter != ForYouFilter.ALL) {
                append(" · ")
                append(forYouFilter.label)
            }
        }

        DiscoverPageResult(
            items = finalItems,
            page = page,
            totalPages = 10,
            patternSummary = summaryText
        )
    }

    /**
     * Calls Gemini Interactions API with the user's real library + optional mood prompt,
     * then verifies every pick against TMDB `/search/multi` for real posters, ratings, and IDs.
     */
    suspend fun fetchGeminiRecommendations(
        apiKey: String,
        model: String,
        moodPrompt: String,
        libraryItems: List<MediaEntity>,
        dismissedItems: List<DismissedRecommendationEntity>,
        language: String = "en-US"
    ): Result<DiscoverPageResult> = runCatching {
        val aiResponse = geminiService.requestRecommendations(
            apiKey = apiKey,
            model = model,
            libraryItems = libraryItems,
            dismissedItems = dismissedItems,
            moodPrompt = moodPrompt
        ).getOrThrow()

        val trackedKeys = libraryItems.map { it.mediaKey }.toSet()
        val dismissedKeys = dismissedItems.map { it.mediaKey }.toSet()

        val verified = coroutineScope {
            aiResponse.picks.map { pick ->
                async {
                    runCatching {
                        val searchResp = apiService.searchMulti(
                            query = pick.title,
                            includeAdult = false,
                            language = language,
                            page = 1
                        )
                        val match = searchResp.results
                            .filter { it.mediaType == "movie" || it.mediaType == "tv" }
                            .filter { candidate ->
                                val matchesType = if (pick.mediaType == "tv") !candidate.isMovieCandidate else candidate.isMovieCandidate
                                matchesType
                            }
                            .minByOrNull { candidate ->
                                val titleDiff = if (candidate.resolvedTitle.equals(pick.title, ignoreCase = true)) 0 else 5
                                val yearVal = candidate.resolvedYear.toIntOrNull()
                                val yearDiff = if (pick.year != null && yearVal != null) abs(yearVal - pick.year) else 2
                                titleDiff + yearDiff
                            } ?: searchResp.results.firstOrNull { it.mediaType == "movie" || it.mediaType == "tv" }

                        match?.takeIf { !trackedKeys.contains(it.mediaKey) && !dismissedKeys.contains(it.mediaKey) }
                            ?.copy(recommendationReason = pick.reason.ifBlank { "Curated by Gemini AI" })
                    }.getOrNull()
                }
            }.awaitAll().filterNotNull().distinctBy { it.mediaKey }
        }

        DiscoverPageResult(
            items = verified,
            page = 1,
            totalPages = 1,
            patternSummary = aiResponse.tasteSummary.ifBlank { "Personalized picks generated by $model" }
        )
    }

    suspend fun testGeminiConnection(apiKey: String, model: String): Result<String> =
        geminiService.testConnection(apiKey, model)

    private fun mapGenreNameToTvGenreId(genreName: String): Int? {
        val lower = genreName.lowercase(Locale.US)
        return when {
            lower.contains("sci-fi") || lower.contains("science fiction") || lower.contains("fantasy") -> 10765
            lower.contains("mystery") -> 9648
            lower.contains("anim") -> 16
            lower.contains("drama") -> 18
            lower.contains("action") || lower.contains("adventure") -> 10759
            lower.contains("crime") -> 80
            lower.contains("comedy") -> 35
            lower.contains("documentary") -> 99
            lower.contains("family") -> 10751
            lower.contains("war") || lower.contains("politics") -> 10768
            lower.contains("western") -> 37
            else -> null
        }
    }

    private fun mapGenreNameToMovieGenreId(genreName: String): Int? {
        val lower = genreName.lowercase(Locale.US)
        return when {
            lower.contains("sci-fi") || lower.contains("science fiction") -> 878
            lower.contains("fantasy") -> 14
            lower.contains("mystery") -> 9648
            lower.contains("thriller") -> 53
            lower.contains("anim") -> 16
            lower.contains("drama") -> 18
            lower.contains("action") -> 28
            lower.contains("adventure") -> 12
            lower.contains("crime") -> 80
            lower.contains("comedy") -> 35
            lower.contains("horror") -> 27
            lower.contains("romance") -> 10749
            else -> null
        }
    }

    suspend fun fetchTvDetailsOnly(seriesId: Int, language: String = "en-US"): Result<TmdbTvDetailDto> =
        runCatching { apiService.getTvDetails(seriesId = seriesId, language = language) }

    suspend fun fetchMovieDetailsOnly(movieId: Int, language: String = "en-US"): Result<TmdbMovieDetailDto> =
        runCatching { apiService.getMovieDetails(movieId = movieId, language = language) }

    suspend fun fetchCollectionDetails(collectionId: Int, language: String = "en-US"): Result<TmdbCollectionDetailDto> =
        runCatching { apiService.getCollectionDetails(collectionId = collectionId, language = language) }

    suspend fun fetchPersonDetails(personId: Int, language: String = "en-US"): Result<TmdbPersonDetailDto> =
        runCatching { apiService.getPersonDetails(personId = personId, language = language) }

    suspend fun fetchPersonDetailsByName(personName: String, language: String = "en-US"): Result<TmdbPersonDetailDto> =
        runCatching {
            val cleanName = personName.substringBefore("(").trim()
            val searchResp = apiService.searchPerson(query = cleanName, language = language)
            val personId = searchResp.results?.firstOrNull()?.id
                ?: throw IllegalStateException("No filmography found for \"$cleanName\"")
            apiService.getPersonDetails(personId = personId, language = language)
        }

    suspend fun fetchAndSaveMediaFromTmdb(
        summary: TmdbMediaSummaryDto,
        targetStatus: UserStatus = UserStatus.PLAN_TO_WATCH,
        customCurrentSeason: Int? = null,
        customWatchedEpisodes: Int? = null,
        customRating: Float? = null,
        prefetchedTvDetail: TmdbTvDetailDto? = null,
        language: String = "en-US"
    ): Result<MediaEntity> = runCatching {
        val isMovie = summary.isMovieCandidate
        val key = buildMediaKey(summary.id, isMovie)
        val existing = mediaDao.getMediaByKey(key)

        val entity = if (isMovie) {
            val detail = apiService.getMovieDetails(movieId = summary.id, language = language)
            val genreIds = detail.genres?.map { it.id }.orEmpty()
            val origins = detail.originCountry.orEmpty()
            val isAnimeMovie = genreIds.contains(16) &&
                (origins.any { it.equals("JP", ignoreCase = true) } ||
                    detail.originalLanguage.equals("ja", ignoreCase = true))

            val resolvedMediaType = if (isAnimeMovie) MediaType.ANIME else MediaType.MOVIE
            val topCast = detail.credits?.cast
                ?.sortedBy { it.order }?.take(10)
                ?.joinToString(", ") { member ->
                    if (!member.character.isNullOrBlank()) "${member.name} (${member.character})" else member.name
                }.orEmpty()

            val isMovieUnreleased = detail.isUnreleased || summary.isUnreleased
            val effectiveStatus = if (isMovieUnreleased) UserStatus.PLAN_TO_WATCH else targetStatus
            val watchedEp = if (isMovieUnreleased) 0 else {
                customWatchedEpisodes ?: if (effectiveStatus == UserStatus.COMPLETED) 1 else 0
            }
            val movieRuntime = (detail.runtime?.takeIf { it > 0 } ?: existing?.runtimeMinutes?.takeIf { it > 0 } ?: 115)

            MediaEntity(
                mediaKey = key,
                tmdbId = detail.id,
                isMovie = true,
                title = (detail.title ?: detail.originalTitle ?: summary.resolvedTitle).trim(),
                mediaType = resolvedMediaType.name,
                posterPath = detail.posterPath ?: summary.posterPath,
                backdropPath = detail.backdropPath ?: summary.backdropPath,
                overview = detail.overview?.takeIf { it.isNotBlank() }
                    ?: summary.overview?.takeIf { it.isNotBlank() } ?: "No plot synopsis available.",
                genres = detail.genres?.joinToString(", ") { it.name }.orEmpty().ifEmpty { "Feature Film" },
                castList = topCast.ifEmpty { "Cast details not listed" },
                releaseDate = detail.releaseDate ?: summary.resolvedDate,
                totalSeasons = 1,
                totalEpisodes = 1,
                watchedEpisodes = watchedEp.coerceIn(0, 1),
                currentSeason = 1,
                userStatus = effectiveStatus.name,
                userRating = customRating ?: existing?.userRating ?: 0f,
                userNotes = existing?.userNotes ?: "",
                runtimeMinutes = movieRuntime,
                reminderEnabled = false,
                seriesStatus = detail.status.orEmpty(),
                lastUpdated = System.currentTimeMillis()
            )
        } else {
            val detail = prefetchedTvDetail ?: apiService.getTvDetails(seriesId = summary.id, language = language)
            val genreIds = detail.genres?.map { it.id }.orEmpty()
            val origins = detail.originCountry.orEmpty()
            val isAnime = (genreIds.contains(16) || summary.genreIds?.contains(16) == true) &&
                (origins.any { it.equals("JP", ignoreCase = true) } ||
                    summary.originCountry?.any { it.equals("JP", ignoreCase = true) } == true ||
                    detail.originalLanguage.equals("ja", ignoreCase = true))

            val resolvedMediaType = if (isAnime) MediaType.ANIME else MediaType.TV
            val topCast = detail.credits?.cast
                ?.sortedBy { it.order }?.take(10)
                ?.joinToString(", ") { member ->
                    if (!member.character.isNullOrBlank()) "${member.name} (${member.character})" else member.name
                }.orEmpty()

            val seasons = (detail.numberOfSeasons ?: 1).coerceAtLeast(1)
            val episodes = (detail.numberOfEpisodes ?: 12).coerceAtLeast(1)
            val epRuntime = detail.resolvedEpisodeRuntimeMinutes

            val isSeriesUnreleased = detail.isUnreleased || summary.isUnreleased
            val maxWatchableEp = if (isSeriesUnreleased) 0 else detail.maxReleasedEpisodes.coerceIn(0, episodes)
            val maxWatchableSeason = if (isSeriesUnreleased) 1 else detail.maxReleasedSeasonNumber.coerceIn(1, seasons)

            val resolvedWatchedEpisodes = when {
                isSeriesUnreleased -> 0
                customWatchedEpisodes != null -> customWatchedEpisodes.coerceIn(0, maxWatchableEp)
                targetStatus == UserStatus.COMPLETED -> maxWatchableEp
                else -> 0
            }
            val resolvedSeason = when {
                isSeriesUnreleased -> 1
                customCurrentSeason != null -> customCurrentSeason.coerceIn(1, maxWatchableSeason)
                targetStatus == UserStatus.COMPLETED -> maxWatchableSeason
                else -> 1
            }
            val effectiveStatus = when {
                isSeriesUnreleased -> UserStatus.PLAN_TO_WATCH
                targetStatus == UserStatus.COMPLETED && maxWatchableEp < episodes -> UserStatus.WATCHING
                else -> targetStatus
            }
            val nextEp = detail.nextEpisodeToAir

            MediaEntity(
                mediaKey = key,
                tmdbId = detail.id,
                isMovie = false,
                title = (detail.name ?: detail.originalName ?: summary.resolvedTitle).trim(),
                mediaType = resolvedMediaType.name,
                posterPath = detail.posterPath ?: summary.posterPath,
                backdropPath = detail.backdropPath ?: summary.backdropPath,
                overview = detail.overview?.takeIf { it.isNotBlank() }
                    ?: summary.overview?.takeIf { it.isNotBlank() } ?: "No series overview available.",
                genres = detail.genres?.joinToString(", ") { it.name }.orEmpty().ifEmpty { "Drama" },
                castList = topCast.ifEmpty { "Cast details not listed" },
                releaseDate = detail.firstAirDate ?: summary.resolvedDate,
                totalSeasons = seasons,
                totalEpisodes = episodes,
                watchedEpisodes = resolvedWatchedEpisodes,
                currentSeason = resolvedSeason,
                userStatus = effectiveStatus.name,
                userRating = customRating ?: existing?.userRating ?: 0f,
                userNotes = existing?.userNotes ?: "",
                runtimeMinutes = epRuntime,
                reminderEnabled = existing?.reminderEnabled ?: (effectiveStatus == UserStatus.WATCHING),
                seriesStatus = detail.status.orEmpty(),
                nextEpisodeAirDate = nextEp?.airDate.orEmpty(),
                nextEpisodeSeason = nextEp?.seasonNumber ?: 0,
                nextEpisodeNumber = nextEp?.episodeNumber ?: 0,
                nextEpisodeTitle = nextEp?.resolvedName.orEmpty(),
                nextEpisodeStillPath = nextEp?.stillPath,
                lastUpdated = System.currentTimeMillis()
            )
        }

        mediaDao.upsertMedia(entity)

        // Seed episode checklist if saving a series with watchedEpisodes > 0
        if (!entity.isMovie && entity.watchedEpisodes > 0) {
            val seasonPairs = prefetchedTvDetail?.seasons
                ?.filter { it.seasonNumber > 0 && it.episodeCount > 0 }
                ?.map { it.seasonNumber to it.episodeCount }
                .orEmpty()
            if (seasonPairs.isNotEmpty()) {
                seedEpisodeChecklistFromLegacyCount(entity, seasonPairs)
            }
        }
        entity
    }
}
