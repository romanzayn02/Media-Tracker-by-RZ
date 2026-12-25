package com.example.data.remote

import com.example.data.local.buildMediaKey
import com.google.gson.annotations.SerializedName
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

fun currentIsoDateString(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

fun isTmdbDateReleased(dateStr: String?): Boolean {
    val clean = dateStr?.trim().orEmpty()
    if (clean.length < 4 || clean.equals("TBA", ignoreCase = true)) return false
    val today = currentIsoDateString()
    return if (clean.length >= 10) {
        clean.take(10) <= today
    } else {
        val yearPart = clean.take(4)
        yearPart.all { it.isDigit() } && yearPart < today.take(4)
    }
}

/**
 * Returns number of days from today until [dateStr] ("yyyy-MM-dd").
 * 0 = today, positive = future, negative = past, null = invalid/blank.
 */
fun daysUntilTmdbDate(dateStr: String?): Int? {
    val clean = dateStr?.trim()?.take(10).orEmpty()
    if (clean.length != 10) return null
    return runCatching {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val todayStr = fmt.format(Date())
        val todayDate = fmt.parse(todayStr) ?: return null
        val targetDate = fmt.parse(clean) ?: return null
        val diffMs = targetDate.time - todayDate.time
        TimeUnit.MILLISECONDS.toDays(diffMs).toInt()
    }.getOrNull()
}

fun formatAirDateRelative(dateStr: String?): String? {
    val days = daysUntilTmdbDate(dateStr) ?: return dateStr?.takeIf { it.isNotBlank() }
    return when {
        days == 0 -> "Today"
        days == 1 -> "Tomorrow"
        days in 2..13 -> "In $days days"
        days in 14..45 -> "In ${(days / 7)} weeks"
        days > 45 -> dateStr?.take(10)
        days == -1 -> "Yesterday"
        else -> dateStr?.take(10)
    }
}

fun formatIsoLanguageName(code: String?): String? {
    val clean = code?.trim()?.lowercase(Locale.US).orEmpty()
    if (clean.isBlank()) return null
    val display = Locale(clean).getDisplayLanguage(Locale.ENGLISH)
    return display.takeIf { it.isNotBlank() && !it.equals(clean, ignoreCase = true) }
        ?: clean.uppercase(Locale.US)
}

fun formatIsoCountryName(code: String?): String? {
    val clean = code?.trim()?.uppercase(Locale.US).orEmpty()
    if (clean.isBlank()) return null
    val display = Locale("", clean).getDisplayCountry(Locale.ENGLISH)
    return display.takeIf { it.isNotBlank() && !it.equals(clean, ignoreCase = true) } ?: clean
}

fun formatVoteCountCompact(count: Int): String = when {
    count >= 1_000_000 -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
    count >= 1_000 -> String.format(Locale.US, "%.1fK", count / 1_000.0)
    else -> count.toString()
}

data class TmdbPageResponse(
    @SerializedName("page") val page: Int = 1,
    @SerializedName("results") val results: List<TmdbMediaSummaryDto> = emptyList(),
    @SerializedName("total_pages") val totalPages: Int = 1,
    @SerializedName("total_results") val totalResults: Int = 0
)

data class TmdbMediaSummaryDto(
    @SerializedName("id") val id: Int,
    @SerializedName("media_type") val mediaType: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("original_title") val originalTitle: String? = null,
    @SerializedName("original_name") val originalName: String? = null,
    @SerializedName("overview") val overview: String? = null,
    @SerializedName("poster_path") val posterPath: String? = null,
    @SerializedName("backdrop_path") val backdropPath: String? = null,
    @SerializedName("release_date") val releaseDate: String? = null,
    @SerializedName("first_air_date") val firstAirDate: String? = null,
    @SerializedName("genre_ids") val genreIds: List<Int>? = emptyList(),
    @SerializedName("origin_country") val originCountry: List<String>? = emptyList(),
    @SerializedName("original_language") val originalLanguage: String? = null,
    @SerializedName("vote_average") val voteAverage: Double? = 0.0,
    @SerializedName("vote_count") val voteCount: Int? = 0,
    @SerializedName("popularity") val popularity: Double? = 0.0,
    val recommendationReason: String? = null
) {
    val resolvedTitle: String
        get() = (title ?: name ?: originalTitle ?: originalName ?: "Untitled").trim()

    val resolvedDate: String
        get() = (releaseDate ?: firstAirDate ?: "").trim()

    val resolvedReleaseDateSortable: String
        get() = resolvedDate

    val resolvedYear: String
        get() = resolvedDate.take(4).ifEmpty { "TBA" }

    val isReleased: Boolean
        get() = isTmdbDateReleased(resolvedDate)

    val isUnreleased: Boolean
        get() = !isReleased

    val isAnimeCandidate: Boolean
        get() {
            val hasAnimationGenre = genreIds?.contains(16) == true
            val isJapaneseOrigin = originCountry?.any { it.equals("JP", ignoreCase = true) } == true ||
                originalLanguage.equals("ja", ignoreCase = true)
            return hasAnimationGenre && isJapaneseOrigin
        }

    val isMovieCandidate: Boolean
        get() = mediaType.equals("movie", ignoreCase = true) ||
            (mediaType == null && title != null && name == null)

    val resolvedMediaTypeBadge: String
        get() = when {
            isAnimeCandidate -> "ANIME"
            isMovieCandidate -> "MOVIE"
            else -> "TV"
        }

    val mediaKey: String
        get() = buildMediaKey(id, isMovieCandidate)

    val fullPosterUrl: String?
        get() = posterPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w500$it" }

    val fullBackdropUrl: String?
        get() = backdropPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w1280$it" }

    val resolvedGenreNames: List<String>
        get() {
            val map = mapOf(
                28 to "Action", 12 to "Adventure", 16 to "Animation", 35 to "Comedy",
                80 to "Crime", 99 to "Documentary", 18 to "Drama", 10751 to "Family",
                14 to "Fantasy", 36 to "History", 27 to "Horror", 10402 to "Music",
                9648 to "Mystery", 10749 to "Romance", 878 to "Sci-Fi", 10770 to "TV Movie",
                53 to "Thriller", 10752 to "War", 37 to "Western", 10759 to "Action & Adventure",
                10762 to "Kids", 10763 to "News", 10764 to "Reality", 10765 to "Sci-Fi & Fantasy",
                10766 to "Soap", 10767 to "Talk", 10768 to "War & Politics"
            )
            return genreIds?.mapNotNull { map[it] }.orEmpty()
        }

    val isDocOrTalkOrReality: Boolean
        get() {
            val excludedGenres = setOf(99, 10763, 10764, 10766, 10767)
            val ids = genreIds.orEmpty()
            if (ids.any { excludedGenres.contains(it) }) return true

            val lowerTitle = resolvedTitle.lowercase(Locale.US)
            val talkOrSketchPatterns = listOf(
                "saturday night live", "tonight show", "late show with", "late night with",
                "late late show", "daily show", "last week tonight", "jimmy kimmel live",
                "ellen degeneres show", "graham norton show", "conan", "watch what happens live",
                "the view", "good morning america", "60 minutes", "dateline", "20/20"
            )
            if (talkOrSketchPatterns.any { lowerTitle.contains(it) }) return true

            val lowerOverview = (overview ?: "").lowercase(Locale.US)
            return lowerOverview.contains("late-night talk") ||
                lowerOverview.contains("late night talk") ||
                lowerOverview.contains("live sketch comedy") ||
                lowerOverview.contains("talk show hosted by")
        }

    val isKidsOrFamily: Boolean
        get() {
            val ids = genreIds.orEmpty()
            if (ids.contains(10762)) return true // Kids
            // Pure Family animation/comedy without mature dramatic genres
            if (ids.contains(10751) && !isAnimeCandidate &&
                ids.none { it in setOf(18, 80, 53, 27, 9648, 10768, 10752) }
            ) {
                return true
            }
            val lowerTitle = resolvedTitle.lowercase(Locale.US)
            val kidsPatterns = listOf(
                "bob the builder", "peppa pig", "paw patrol", "dora the explorer",
                "sesame street", "blues clues", "blue's clues", "teletubbies",
                "what a cartoon", "spongebob", "cocomelon", "barney"
            )
            return kidsPatterns.any { lowerTitle.contains(it) }
        }
}

data class TmdbGenreDto(
    @SerializedName("id") val id: Int,
    @SerializedName("name") val name: String
)

data class TmdbCastMemberDto(
    @SerializedName("id") val id: Int,
    @SerializedName("name") val name: String,
    @SerializedName("character") val character: String? = null,
    @SerializedName("profile_path") val profilePath: String? = null,
    @SerializedName("order") val order: Int = 999
) {
    val fullProfileUrl: String?
        get() = profilePath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w342$it" }
}

data class TmdbCrewMemberDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("name") val name: String = "",
    @SerializedName("job") val job: String? = null,
    @SerializedName("department") val department: String? = null
)

data class TmdbCreditsDto(
    @SerializedName("cast") val cast: List<TmdbCastMemberDto>? = emptyList(),
    @SerializedName("crew") val crew: List<TmdbCrewMemberDto>? = emptyList()
)

data class TmdbVideoDto(
    @SerializedName("key") val key: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("site") val site: String? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("official") val official: Boolean? = false
)

data class TmdbVideosResponse(
    @SerializedName("results") val results: List<TmdbVideoDto>? = emptyList()
) {
    val bestYoutubeTrailerUrl: String?
        get() {
            val yt = results.orEmpty().filter {
                it.site.equals("YouTube", ignoreCase = true) && !it.key.isNullOrBlank()
            }
            val chosen = yt.firstOrNull { it.type.equals("Trailer", true) && it.official == true }
                ?: yt.firstOrNull { it.type.equals("Trailer", true) }
                ?: yt.firstOrNull { it.type.equals("Teaser", true) }
                ?: yt.firstOrNull()
            return chosen?.key?.let { "https://www.youtube.com/watch?v=$it" }
        }
}

data class TmdbSpokenLanguageDto(
    @SerializedName("iso_639_1") val iso6391: String? = null,
    @SerializedName("english_name") val englishName: String? = null,
    @SerializedName("name") val name: String? = null
) {
    val displayName: String?
        get() = englishName?.takeIf { it.isNotBlank() }
            ?: name?.takeIf { it.isNotBlank() }
            ?: formatIsoLanguageName(iso6391)
}

data class TmdbProductionCountryDto(
    @SerializedName("iso_3166_1") val iso31661: String? = null,
    @SerializedName("name") val name: String? = null
) {
    val displayName: String?
        get() = name?.takeIf { it.isNotBlank() } ?: formatIsoCountryName(iso31661)
}

data class TmdbProductionCompanyDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("name") val name: String? = null,
    @SerializedName("origin_country") val originCountry: String? = null
)

data class TmdbCreatorDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("name") val name: String? = null
)

data class TmdbReleaseDateEntryDto(
    @SerializedName("certification") val certification: String? = null,
    @SerializedName("type") val type: Int? = null
)

data class TmdbReleaseDateCountryDto(
    @SerializedName("iso_3166_1") val iso31661: String? = null,
    @SerializedName("release_dates") val releaseDates: List<TmdbReleaseDateEntryDto>? = emptyList()
)

data class TmdbMovieReleaseDatesResponse(
    @SerializedName("results") val results: List<TmdbReleaseDateCountryDto>? = emptyList()
)

data class TmdbContentRatingItemDto(
    @SerializedName("iso_3166_1") val iso31661: String? = null,
    @SerializedName("rating") val rating: String? = null
)

data class TmdbTvContentRatingsResponse(
    @SerializedName("results") val results: List<TmdbContentRatingItemDto>? = emptyList()
)

data class TmdbEpisodeDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("name") val name: String? = null,
    @SerializedName("overview") val overview: String? = null,
    @SerializedName("season_number") val seasonNumber: Int = 1,
    @SerializedName("episode_number") val episodeNumber: Int = 1,
    @SerializedName("air_date") val airDate: String? = null,
    @SerializedName("runtime") val runtime: Int? = null,
    @SerializedName("still_path") val stillPath: String? = null,
    @SerializedName("vote_average") val voteAverage: Double? = 0.0
) {
    val resolvedName: String
        get() = name?.takeIf { it.isNotBlank() } ?: "Episode $episodeNumber"

    val formattedCode: String
        get() = String.format(Locale.US, "E%02d", episodeNumber)

    val fullCode: String
        get() = String.format(Locale.US, "S%02d · E%02d", seasonNumber, episodeNumber)

    val fullStillUrl: String?
        get() = stillPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w500$it" }

    val isReleased: Boolean
        get() = isTmdbDateReleased(airDate)

    val isUnreleased: Boolean
        get() = !isReleased
}

data class TmdbSeasonDetailDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("name") val name: String? = null,
    @SerializedName("season_number") val seasonNumber: Int = 1,
    @SerializedName("overview") val overview: String? = null,
    @SerializedName("air_date") val airDate: String? = null,
    @SerializedName("poster_path") val posterPath: String? = null,
    @SerializedName("episodes") val episodes: List<TmdbEpisodeDto>? = emptyList()
)

data class TmdbSeasonDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("name") val name: String? = null,
    @SerializedName("season_number") val seasonNumber: Int = 1,
    @SerializedName("episode_count") val episodeCount: Int = 0,
    @SerializedName("air_date") val airDate: String? = null,
    @SerializedName("overview") val overview: String? = null,
    @SerializedName("poster_path") val posterPath: String? = null,
    @SerializedName("vote_average") val voteAverage: Double? = 0.0
) {
    val fullPosterUrl: String?
        get() = posterPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w342$it" }

    val airYear: String
        get() = airDate?.take(4)?.takeIf { it.isNotBlank() } ?: "TBA"

    val isReleased: Boolean
        get() = episodeCount > 0 && isTmdbDateReleased(airDate)

    val isUnreleased: Boolean
        get() = !isReleased
}

data class TmdbTvDetailDto(
    @SerializedName("id") val id: Int,
    @SerializedName("name") val name: String? = null,
    @SerializedName("original_name") val originalName: String? = null,
    @SerializedName("overview") val overview: String? = null,
    @SerializedName("poster_path") val posterPath: String? = null,
    @SerializedName("backdrop_path") val backdropPath: String? = null,
    @SerializedName("first_air_date") val firstAirDate: String? = null,
    @SerializedName("last_air_date") val lastAirDate: String? = null,
    @SerializedName("tagline") val tagline: String? = null,
    @SerializedName("number_of_seasons") val numberOfSeasons: Int? = 1,
    @SerializedName("number_of_episodes") val numberOfEpisodes: Int? = 1,
    @SerializedName("episode_run_time") val episodeRunTime: List<Int>? = emptyList(),
    @SerializedName("type") val type: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("vote_average") val voteAverage: Double? = 0.0,
    @SerializedName("vote_count") val voteCount: Int? = 0,
    @SerializedName("popularity") val popularity: Double? = 0.0,
    @SerializedName("genres") val genres: List<TmdbGenreDto>? = emptyList(),
    @SerializedName("origin_country") val originCountry: List<String>? = emptyList(),
    @SerializedName("production_countries") val productionCountries: List<TmdbProductionCountryDto>? = emptyList(),
    @SerializedName("original_language") val originalLanguage: String? = null,
    @SerializedName("spoken_languages") val spokenLanguages: List<TmdbSpokenLanguageDto>? = emptyList(),
    @SerializedName("production_companies") val productionCompanies: List<TmdbProductionCompanyDto>? = emptyList(),
    @SerializedName("created_by") val createdBy: List<TmdbCreatorDto>? = emptyList(),
    @SerializedName("seasons") val seasons: List<TmdbSeasonDto>? = emptyList(),
    @SerializedName("next_episode_to_air") val nextEpisodeToAir: TmdbEpisodeDto? = null,
    @SerializedName("last_episode_to_air") val lastEpisodeToAir: TmdbEpisodeDto? = null,
    @SerializedName("credits") val credits: TmdbCreditsDto? = null,
    @SerializedName("content_ratings") val contentRatings: TmdbTvContentRatingsResponse? = null,
    @SerializedName("videos") val videos: TmdbVideosResponse? = null,
    @SerializedName("recommendations") val recommendations: TmdbPageResponse? = null,
    @SerializedName("similar") val similar: TmdbPageResponse? = null
) {
    val resolvedLanguageName: String?
        get() = spokenLanguages.orEmpty()
            .firstOrNull { it.iso6391.equals(originalLanguage, ignoreCase = true) }
            ?.displayName
            ?: formatIsoLanguageName(originalLanguage)

    val resolvedSpokenLanguages: List<String>
        get() = spokenLanguages.orEmpty().mapNotNull { it.displayName }.distinct()

    val resolvedCountries: List<String>
        get() {
            val fromProd = productionCountries.orEmpty().mapNotNull { it.displayName }
            if (fromProd.isNotEmpty()) return fromProd.distinct()
            return originCountry.orEmpty().mapNotNull { formatIsoCountryName(it) }.distinct()
        }

    val resolvedCreators: List<Pair<Int, String>>
        get() = createdBy.orEmpty()
            .mapNotNull { c -> c.name?.takeIf { it.isNotBlank() }?.let { c.id to it } }
            .distinctBy { it.second }

    val resolvedStudios: List<String>
        get() = productionCompanies.orEmpty().mapNotNull { it.name?.takeIf { n -> n.isNotBlank() } }.distinct()

    val resolvedTrailerYoutubeUrl: String?
        get() = videos?.bestYoutubeTrailerUrl

    val resolvedCertification: String?
        get() {
            val items = contentRatings?.results.orEmpty().filter { !it.rating.isNullOrBlank() }
            if (items.isEmpty()) return null
            val preferred = listOf("US", "GB", "CA", "AU") + originCountry.orEmpty()
            for (country in preferred) {
                items.firstOrNull { it.iso31661.equals(country, ignoreCase = true) }?.rating?.let { return it.trim() }
            }
            return items.firstOrNull()?.rating?.trim()
        }

    val resolvedAirSpan: String?
        get() {
            val start = firstAirDate?.take(4)?.takeIf { it.length == 4 } ?: return null
            val end = lastAirDate?.take(4)?.takeIf { it.length == 4 }
            val isEnded = status?.contains("Ended", ignoreCase = true) == true ||
                status?.contains("Canceled", ignoreCase = true) == true
            return when {
                isEnded && end != null && end != start -> "$start–$end"
                !isEnded -> "$start–Present"
                else -> start
            }
        }

    val isReleased: Boolean
        get() = isTmdbDateReleased(firstAirDate) &&
            status?.trim()?.lowercase(Locale.US) !in setOf("rumored", "planned", "in production", "pilot")

    val isUnreleased: Boolean
        get() = !isReleased

    val releasedStandardSeasons: List<TmdbSeasonDto>
        get() = seasons
            ?.filter { it.seasonNumber > 0 && it.episodeCount > 0 && it.isReleased }
            ?.sortedBy { it.seasonNumber }
            .orEmpty()

    val maxReleasedSeasonNumber: Int
        get() = releasedStandardSeasons.maxOfOrNull { it.seasonNumber }
            ?: if (isReleased) (numberOfSeasons ?: 1).coerceAtLeast(1) else 0

    val maxReleasedEpisodes: Int
        get() {
            if (isUnreleased) return 0
            val standardSeasons = seasons?.filter { it.seasonNumber > 0 && it.episodeCount > 0 }.orEmpty()
            if (standardSeasons.isNotEmpty()) {
                val releasedSum = standardSeasons.filter { it.isReleased }.sumOf { it.episodeCount }
                return releasedSum.coerceAtMost((numberOfEpisodes ?: releasedSum).coerceAtLeast(releasedSum))
            }
            return (numberOfEpisodes ?: 1).coerceAtLeast(1)
        }

    val resolvedEpisodeRuntimeMinutes: Int
        get() {
            val valid = episodeRunTime?.filter { it in 5..240 }.orEmpty()
            if (valid.isNotEmpty()) {
                return valid.average().toInt().coerceAtLeast(10)
            }
            val isAnime = genres?.any { it.id == 16 } == true &&
                (originCountry?.any { it.equals("JP", ignoreCase = true) } == true ||
                    originalLanguage.equals("ja", ignoreCase = true))
            return if (isAnime) 24 else 44
        }
}

data class TmdbBelongsToCollectionDto(
    @SerializedName("id") val id: Int,
    @SerializedName("name") val name: String? = null,
    @SerializedName("poster_path") val posterPath: String? = null,
    @SerializedName("backdrop_path") val backdropPath: String? = null
)

data class TmdbCollectionDetailDto(
    @SerializedName("id") val id: Int,
    @SerializedName("name") val name: String? = null,
    @SerializedName("overview") val overview: String? = null,
    @SerializedName("poster_path") val posterPath: String? = null,
    @SerializedName("backdrop_path") val backdropPath: String? = null,
    @SerializedName("parts") val parts: List<TmdbMediaSummaryDto>? = emptyList()
) {
    val fullPosterUrl: String?
        get() = posterPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w500$it" }

    val fullBackdropUrl: String?
        get() = backdropPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w1280$it" }

    val sortedParts: List<TmdbMediaSummaryDto>
        get() = parts.orEmpty()
            .map { it.copy(mediaType = it.mediaType ?: "movie") }
            .sortedWith(
                compareBy<TmdbMediaSummaryDto> { it.resolvedDate.isBlank() }
                    .thenBy { it.resolvedDate }
            )
}

data class TmdbCollectionSummaryDto(
    @SerializedName("id") val id: Int,
    @SerializedName("name") val name: String? = null,
    @SerializedName("overview") val overview: String? = null,
    @SerializedName("poster_path") val posterPath: String? = null,
    @SerializedName("backdrop_path") val backdropPath: String? = null
) {
    val resolvedName: String
        get() = (name ?: "Franchise Collection").trim()

    val fullPosterUrl: String?
        get() = posterPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w500$it" }

    val fullBackdropUrl: String?
        get() = backdropPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w1280$it" }
}

data class TmdbCollectionSearchResponse(
    @SerializedName("page") val page: Int = 1,
    @SerializedName("results") val results: List<TmdbCollectionSummaryDto>? = emptyList(),
    @SerializedName("total_pages") val totalPages: Int = 1,
    @SerializedName("total_results") val totalResults: Int = 0
)

data class TmdbMovieDetailDto(
    @SerializedName("id") val id: Int,
    @SerializedName("title") val title: String? = null,
    @SerializedName("original_title") val originalTitle: String? = null,
    @SerializedName("overview") val overview: String? = null,
    @SerializedName("poster_path") val posterPath: String? = null,
    @SerializedName("backdrop_path") val backdropPath: String? = null,
    @SerializedName("release_date") val releaseDate: String? = null,
    @SerializedName("tagline") val tagline: String? = null,
    @SerializedName("runtime") val runtime: Int? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("vote_average") val voteAverage: Double? = 0.0,
    @SerializedName("vote_count") val voteCount: Int? = 0,
    @SerializedName("popularity") val popularity: Double? = 0.0,
    @SerializedName("genres") val genres: List<TmdbGenreDto>? = emptyList(),
    @SerializedName("origin_country") val originCountry: List<String>? = emptyList(),
    @SerializedName("production_countries") val productionCountries: List<TmdbProductionCountryDto>? = emptyList(),
    @SerializedName("original_language") val originalLanguage: String? = null,
    @SerializedName("spoken_languages") val spokenLanguages: List<TmdbSpokenLanguageDto>? = emptyList(),
    @SerializedName("production_companies") val productionCompanies: List<TmdbProductionCompanyDto>? = emptyList(),
    @SerializedName("belongs_to_collection") val belongsToCollection: TmdbBelongsToCollectionDto? = null,
    @SerializedName("credits") val credits: TmdbCreditsDto? = null,
    @SerializedName("release_dates") val releaseDates: TmdbMovieReleaseDatesResponse? = null,
    @SerializedName("videos") val videos: TmdbVideosResponse? = null,
    @SerializedName("recommendations") val recommendations: TmdbPageResponse? = null,
    @SerializedName("similar") val similar: TmdbPageResponse? = null
) {
    val resolvedLanguageName: String?
        get() = spokenLanguages.orEmpty()
            .firstOrNull { it.iso6391.equals(originalLanguage, ignoreCase = true) }
            ?.displayName
            ?: formatIsoLanguageName(originalLanguage)

    val resolvedSpokenLanguages: List<String>
        get() = spokenLanguages.orEmpty().mapNotNull { it.displayName }.distinct()

    val resolvedCountries: List<String>
        get() {
            val fromProd = productionCountries.orEmpty().mapNotNull { it.displayName }
            if (fromProd.isNotEmpty()) return fromProd.distinct()
            return originCountry.orEmpty().mapNotNull { formatIsoCountryName(it) }.distinct()
        }

    val resolvedDirectors: List<Pair<Int, String>>
        get() = credits?.crew.orEmpty()
            .filter { it.job.equals("Director", ignoreCase = true) && it.name.isNotBlank() }
            .map { it.id to it.name }
            .distinctBy { it.second }

    val resolvedStudios: List<String>
        get() = productionCompanies.orEmpty().mapNotNull { it.name?.takeIf { n -> n.isNotBlank() } }.distinct()

    val resolvedTrailerYoutubeUrl: String?
        get() = videos?.bestYoutubeTrailerUrl

    val resolvedCertification: String?
        get() {
            val countries = releaseDates?.results.orEmpty()
            val preferred = listOf("US", "GB", "CA", "AU") + originCountry.orEmpty()
            for (country in preferred) {
                val cert = countries.firstOrNull { it.iso31661.equals(country, ignoreCase = true) }
                    ?.releaseDates.orEmpty()
                    .firstOrNull { !it.certification.isNullOrBlank() }
                    ?.certification?.trim()
                if (!cert.isNullOrBlank()) return cert
            }
            return countries.firstNotNullOfOrNull { c ->
                c.releaseDates.orEmpty().firstOrNull { !it.certification.isNullOrBlank() }?.certification?.trim()
            }
        }

    val isReleased: Boolean
        get() = isTmdbDateReleased(releaseDate) &&
            status?.trim()?.lowercase(Locale.US) !in setOf("rumored", "planned", "in production", "post production")

    val isUnreleased: Boolean
        get() = !isReleased
}

data class TmdbPersonCreditItemDto(
    @SerializedName("id") val id: Int,
    @SerializedName("media_type") val mediaType: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("original_title") val originalTitle: String? = null,
    @SerializedName("original_name") val originalName: String? = null,
    @SerializedName("character") val character: String? = null,
    @SerializedName("job") val job: String? = null,
    @SerializedName("overview") val overview: String? = null,
    @SerializedName("poster_path") val posterPath: String? = null,
    @SerializedName("backdrop_path") val backdropPath: String? = null,
    @SerializedName("release_date") val releaseDate: String? = null,
    @SerializedName("first_air_date") val firstAirDate: String? = null,
    @SerializedName("genre_ids") val genreIds: List<Int>? = emptyList(),
    @SerializedName("origin_country") val originCountry: List<String>? = emptyList(),
    @SerializedName("original_language") val originalLanguage: String? = null,
    @SerializedName("vote_average") val voteAverage: Double? = 0.0,
    @SerializedName("popularity") val popularity: Double? = 0.0,
    @SerializedName("episode_count") val episodeCount: Int? = null
) {
    val resolvedTitle: String
        get() = (title ?: name ?: originalTitle ?: originalName ?: "Untitled").trim()

    val resolvedDate: String
        get() = (releaseDate ?: firstAirDate ?: "").trim()

    val resolvedYear: String
        get() = resolvedDate.take(4).ifEmpty { "TBA" }

    val isReleased: Boolean
        get() = isTmdbDateReleased(resolvedDate)

    val isUnreleased: Boolean
        get() = !isReleased

    val fullPosterUrl: String?
        get() = posterPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w500$it" }

    val mediaKey: String
        get() = toMediaSummaryDto().mediaKey

    fun toMediaSummaryDto(): TmdbMediaSummaryDto {
        val resolvedType = mediaType ?: if (title != null && name == null) "movie" else "tv"
        return TmdbMediaSummaryDto(
            id = id,
            mediaType = resolvedType,
            title = title,
            name = name,
            originalTitle = originalTitle,
            originalName = originalName,
            overview = overview,
            posterPath = posterPath,
            backdropPath = backdropPath,
            releaseDate = releaseDate,
            firstAirDate = firstAirDate,
            genreIds = genreIds,
            originCountry = originCountry,
            originalLanguage = originalLanguage,
            voteAverage = voteAverage,
            popularity = popularity
        )
    }
}

data class TmdbPersonCrewItemDto(
    @SerializedName("id") val id: Int,
    @SerializedName("media_type") val mediaType: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("original_title") val originalTitle: String? = null,
    @SerializedName("original_name") val originalName: String? = null,
    @SerializedName("job") val job: String? = null,
    @SerializedName("department") val department: String? = null,
    @SerializedName("overview") val overview: String? = null,
    @SerializedName("poster_path") val posterPath: String? = null,
    @SerializedName("backdrop_path") val backdropPath: String? = null,
    @SerializedName("release_date") val releaseDate: String? = null,
    @SerializedName("first_air_date") val firstAirDate: String? = null,
    @SerializedName("genre_ids") val genreIds: List<Int>? = emptyList(),
    @SerializedName("origin_country") val originCountry: List<String>? = emptyList(),
    @SerializedName("original_language") val originalLanguage: String? = null,
    @SerializedName("vote_average") val voteAverage: Double? = 0.0,
    @SerializedName("popularity") val popularity: Double? = 0.0,
    @SerializedName("episode_count") val episodeCount: Int? = null
) {
    fun toCreditItemDto(): TmdbPersonCreditItemDto = TmdbPersonCreditItemDto(
        id = id,
        mediaType = mediaType,
        title = title,
        name = name,
        originalTitle = originalTitle,
        originalName = originalName,
        character = null,
        job = job ?: department,
        overview = overview,
        posterPath = posterPath,
        backdropPath = backdropPath,
        releaseDate = releaseDate,
        firstAirDate = firstAirDate,
        genreIds = genreIds,
        originCountry = originCountry,
        originalLanguage = originalLanguage,
        voteAverage = voteAverage,
        popularity = popularity,
        episodeCount = episodeCount
    )
}

data class TmdbPersonCombinedCreditsDto(
    @SerializedName("cast") val cast: List<TmdbPersonCreditItemDto>? = emptyList(),
    @SerializedName("crew") val crew: List<TmdbPersonCrewItemDto>? = emptyList()
)

data class TmdbPersonDetailDto(
    @SerializedName("id") val id: Int,
    @SerializedName("name") val name: String? = null,
    @SerializedName("biography") val biography: String? = null,
    @SerializedName("birthday") val birthday: String? = null,
    @SerializedName("place_of_birth") val placeOfBirth: String? = null,
    @SerializedName("profile_path") val profilePath: String? = null,
    @SerializedName("known_for_department") val knownForDepartment: String? = null,
    @SerializedName("combined_credits") val combinedCredits: TmdbPersonCombinedCreditsDto? = null
) {
    val fullProfileUrl: String?
        get() = profilePath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w500$it" }
}

data class TmdbPersonSearchResultDto(
    @SerializedName("id") val id: Int,
    @SerializedName("name") val name: String? = null,
    @SerializedName("profile_path") val profilePath: String? = null,
    @SerializedName("known_for_department") val knownForDepartment: String? = null,
    @SerializedName("popularity") val popularity: Double? = 0.0,
    @SerializedName("known_for") val knownFor: List<TmdbMediaSummaryDto>? = emptyList()
) {
    val resolvedName: String
        get() = (name ?: "Unknown Artist").trim()

    val fullProfileUrl: String?
        get() = profilePath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w342$it" }

    val knownForSummary: String
        get() {
            val titles = knownFor.orEmpty()
                .map { it.resolvedTitle }
                .filter { it.isNotBlank() && it != "Untitled" }
                .distinct()
                .take(3)
            return if (titles.isNotEmpty()) {
                titles.joinToString(", ")
            } else {
                knownForDepartment ?: "Cast & Crew"
            }
        }
}

data class TmdbPersonSearchResponse(
    @SerializedName("page") val page: Int = 1,
    @SerializedName("results") val results: List<TmdbPersonSearchResultDto>? = emptyList(),
    @SerializedName("total_pages") val totalPages: Int = 1,
    @SerializedName("total_results") val totalResults: Int = 0
)
