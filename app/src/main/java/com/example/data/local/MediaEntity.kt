package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import com.example.data.remote.isTmdbDateReleased
import com.google.gson.annotations.SerializedName

enum class MediaType(val displayName: String) {
    TV("TV Series"),
    ANIME("Anime"),
    MOVIE("Movie")
}

enum class UserStatus(val displayName: String) {
    WATCHING("Tracking"),
    COMPLETED("Completed"),
    PLAN_TO_WATCH("Watchlist"),
    ON_HOLD("On Hold"),
    DROPPED("Dropped")
}

fun buildMediaKey(tmdbId: Int, isMovie: Boolean): String =
    if (isMovie) "movie_$tmdbId" else "tv_$tmdbId"

@Entity(tableName = "media_library")
data class MediaEntity(
    @PrimaryKey
    @SerializedName("mediaKey")
    val mediaKey: String,
    @SerializedName("tmdbId")
    val tmdbId: Int,
    @SerializedName("isMovie")
    val isMovie: Boolean = false,
    @SerializedName("title")
    val title: String,
    @SerializedName("mediaType")
    val mediaType: String, // "TV", "ANIME", or "MOVIE"
    @SerializedName("posterPath")
    val posterPath: String?,
    @SerializedName("backdropPath")
    val backdropPath: String?,
    @SerializedName("overview")
    val overview: String,
    @SerializedName("genres")
    val genres: String,
    @SerializedName("castList")
    val castList: String,
    @SerializedName("releaseDate")
    val releaseDate: String,
    @SerializedName("totalSeasons")
    val totalSeasons: Int,
    @SerializedName("totalEpisodes")
    val totalEpisodes: Int,
    @SerializedName("watchedEpisodes")
    val watchedEpisodes: Int = 0,
    @SerializedName("currentSeason")
    val currentSeason: Int = 1,
    @SerializedName("userStatus")
    val userStatus: String = UserStatus.PLAN_TO_WATCH.name,
    @SerializedName("userRating")
    val userRating: Float = 0f,
    @SerializedName("userNotes")
    val userNotes: String = "",
    @SerializedName("runtimeMinutes")
    val runtimeMinutes: Int = 0,
    @SerializedName("reminderEnabled")
    val reminderEnabled: Boolean = false,
    @SerializedName("seriesStatus")
    val seriesStatus: String = "",
    @SerializedName("nextEpisodeAirDate")
    val nextEpisodeAirDate: String = "",
    @SerializedName("nextEpisodeSeason")
    val nextEpisodeSeason: Int = 0,
    @SerializedName("nextEpisodeNumber")
    val nextEpisodeNumber: Int = 0,
    @SerializedName("nextEpisodeTitle")
    val nextEpisodeTitle: String = "",
    @SerializedName("nextEpisodeStillPath")
    val nextEpisodeStillPath: String? = null,
    @SerializedName("lastUpdated")
    val lastUpdated: Long = System.currentTimeMillis()
) {
    /**
     * Safely upgrades legacy v2 deserialized records where mediaKey or isMovie may be absent/null via Gson.
     */
    @Suppress("SENSELESS_COMPARISON")
    fun normalized(): MediaEntity {
        val safeMediaType = (mediaType as String?)?.takeIf { it.isNotBlank() } ?: MediaType.TV.name
        val safeStatus = (userStatus as String?)?.takeIf { it.isNotBlank() } ?: UserStatus.PLAN_TO_WATCH.name
        val resolvedIsMovie = isMovie || safeMediaType.equals(MediaType.MOVIE.name, ignoreCase = true)
        val safeKey = (mediaKey as String?)?.takeIf { it.isNotBlank() } ?: buildMediaKey(tmdbId, resolvedIsMovie)
        return copy(
            mediaKey = safeKey,
            isMovie = resolvedIsMovie,
            title = (title as String?)?.takeIf { it.isNotBlank() } ?: "Untitled",
            mediaType = safeMediaType,
            overview = (overview as String?) ?: "",
            genres = (genres as String?) ?: "",
            castList = (castList as String?) ?: "",
            releaseDate = (releaseDate as String?) ?: "",
            totalSeasons = totalSeasons.coerceAtLeast(1),
            totalEpisodes = totalEpisodes.coerceAtLeast(1),
            watchedEpisodes = watchedEpisodes.coerceAtLeast(0),
            currentSeason = currentSeason.coerceAtLeast(1),
            userStatus = safeStatus,
            userRating = userRating.coerceIn(0f, 10f),
            userNotes = (userNotes as String?) ?: "",
            runtimeMinutes = runtimeMinutes.coerceAtLeast(0),
            seriesStatus = (seriesStatus as String?) ?: "",
            nextEpisodeAirDate = (nextEpisodeAirDate as String?) ?: "",
            nextEpisodeSeason = nextEpisodeSeason.coerceAtLeast(0),
            nextEpisodeNumber = nextEpisodeNumber.coerceAtLeast(0),
            nextEpisodeTitle = (nextEpisodeTitle as String?) ?: ""
        )
    }

    val parsedMediaType: MediaType
        get() = runCatching { MediaType.valueOf(mediaType) }.getOrDefault(if (isMovie) MediaType.MOVIE else MediaType.TV)

    val parsedUserStatus: UserStatus
        get() = runCatching { UserStatus.valueOf(userStatus) }.getOrDefault(UserStatus.PLAN_TO_WATCH)

    val isReleased: Boolean
        get() = isTmdbDateReleased(releaseDate)

    val isUnreleased: Boolean
        get() = !isReleased

    val progressFraction: Float
        get() = if (isMovie) {
            if (parsedUserStatus == UserStatus.COMPLETED || watchedEpisodes >= 1) 1f else 0f
        } else if (totalEpisodes > 0) {
            (watchedEpisodes.toFloat() / totalEpisodes.toFloat()).coerceIn(0f, 1f)
        } else {
            if (parsedUserStatus == UserStatus.COMPLETED) 1f else 0f
        }

    val effectiveRuntimeMinutes: Int
        get() = when {
            runtimeMinutes > 0 -> runtimeMinutes
            isMovie -> 115
            parsedMediaType == MediaType.ANIME -> 24
            else -> 44
        }

    val totalWatchedMinutes: Int
        get() = if (isMovie) {
            if (parsedUserStatus == UserStatus.COMPLETED || watchedEpisodes >= 1) {
                effectiveRuntimeMinutes
            } else {
                0
            }
        } else {
            watchedEpisodes.coerceAtLeast(0) * effectiveRuntimeMinutes
        }

    val totalPlannedMinutes: Int
        get() = if (isMovie) {
            effectiveRuntimeMinutes
        } else {
            totalEpisodes.coerceAtLeast(1) * effectiveRuntimeMinutes
        }

    val watchedHoursFloat: Float
        get() = totalWatchedMinutes / 60f

    val fullPosterUrl: String?
        get() = posterPath?.takeIf { it.isNotBlank() }?.let {
            if (it.startsWith("http")) it else "https://image.tmdb.org/t/p/w500$it"
        }

    val fullBackdropUrl: String?
        get() = (backdropPath?.takeIf { it.isNotBlank() } ?: posterPath?.takeIf { it.isNotBlank() })?.let {
            if (it.startsWith("http")) it else "https://image.tmdb.org/t/p/w1280$it"
        }

    val fullNextEpisodeStillUrl: String?
        get() = nextEpisodeStillPath?.takeIf { it.isNotBlank() }?.let {
            if (it.startsWith("http")) it else "https://image.tmdb.org/t/p/w780$it"
        }

    val genreList: List<String>
        get() = genres.split(",").map { it.trim() }.filter { it.isNotEmpty() }

    val formattedCastList: List<String>
        get() = castList.split(",").map { it.trim() }.filter { it.isNotEmpty() }

    val hasUpcomingEpisode: Boolean
        get() = !isMovie && nextEpisodeAirDate.isNotBlank() && nextEpisodeSeason > 0 && nextEpisodeNumber > 0
}

@Entity(
    tableName = "watched_episodes",
    primaryKeys = ["mediaKey", "seasonNumber", "episodeNumber"],
    indices = [Index(value = ["mediaKey"])]
)
data class WatchedEpisodeEntity(
    @SerializedName("mediaKey")
    val mediaKey: String,
    @SerializedName("seasonNumber")
    val seasonNumber: Int,
    @SerializedName("episodeNumber")
    val episodeNumber: Int,
    @SerializedName("watchedAt")
    val watchedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "dismissed_recommendations")
data class DismissedRecommendationEntity(
    @PrimaryKey
    @SerializedName("mediaKey")
    val mediaKey: String,
    @SerializedName("tmdbId")
    val tmdbId: Int,
    @SerializedName("isMovie")
    val isMovie: Boolean,
    @SerializedName("title")
    val title: String = "",
    @SerializedName("dismissedAt")
    val dismissedAt: Long = System.currentTimeMillis()
)

class MediaTypeConverters {
    @TypeConverter
    fun fromMediaType(value: MediaType): String = value.name

    @TypeConverter
    fun toMediaType(value: String): MediaType =
        runCatching { MediaType.valueOf(value) }.getOrDefault(MediaType.TV)

    @TypeConverter
    fun fromUserStatus(value: UserStatus): String = value.name

    @TypeConverter
    fun toUserStatus(value: String): UserStatus =
        runCatching { UserStatus.valueOf(value) }.getOrDefault(UserStatus.PLAN_TO_WATCH)
}
