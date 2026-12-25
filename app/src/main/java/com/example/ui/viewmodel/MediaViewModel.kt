package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.AppSettings
import com.example.data.local.DismissedRecommendationEntity
import com.example.data.local.LibrarySortOrder
import com.example.data.local.MediaEntity
import com.example.data.local.MediaType
import com.example.data.local.SettingsRepository
import com.example.data.local.ThemePreference
import com.example.data.local.UserStatus
import com.example.data.local.buildMediaKey
import com.example.data.remote.EpisodeReminderWorker
import com.example.data.remote.GoogleDocRestoreResult
import com.example.data.remote.GoogleDocsSyncService
import com.example.data.remote.TmdbCastMemberDto
import com.example.data.remote.TmdbClient
import com.example.data.remote.TmdbCollectionDetailDto
import com.example.data.remote.TmdbCollectionSummaryDto
import com.example.data.remote.TmdbEpisodeDto
import com.example.data.remote.TmdbMediaSummaryDto
import com.example.data.remote.TmdbMovieDetailDto
import com.example.data.remote.TmdbPersonCreditItemDto
import com.example.data.remote.TmdbPersonDetailDto
import com.example.data.remote.TmdbPersonSearchResultDto
import com.example.data.remote.TmdbSeasonDto
import com.example.data.remote.TmdbTvDetailDto
import com.example.data.remote.TokenResolutionResult
import com.example.data.remote.daysUntilTmdbDate
import com.example.data.remote.formatIsoCountryName
import com.example.data.remote.formatIsoLanguageName
import com.example.data.repository.DiscoverCategory
import com.example.data.repository.DiscoverSearchMode
import com.example.data.repository.DiscoverSortOption
import com.example.data.repository.ForYouFilter
import com.example.data.repository.MediaRepository
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

enum class FilmographySortOrder(val label: String) {
    LATEST_FIRST("Latest → Oldest"),
    OLDEST_FIRST("Oldest → Latest"),
    MOST_POPULAR("Most Popular");

    val displayName: String get() = label
}

data class LibraryFilterState(
    val searchQuery: String = "",
    val selectedStatus: UserStatus? = null,
    val selectedMediaType: MediaType? = null
)

data class DiscoverUiState(
    val query: String = "",
    val searchMode: DiscoverSearchMode = DiscoverSearchMode.ALL,
    val selectedCategory: DiscoverCategory = DiscoverCategory.FOR_YOU,
    val selectedSort: DiscoverSortOption = DiscoverSortOption.MOST_POPULAR,
    val forYouFilter: ForYouFilter = ForYouFilter.ALL,
    val hideTrackedItems: Boolean = true,
    val hideDocsAndTalkShows: Boolean = true,
    val hideKidsAndFamily: Boolean = true,
    val patternSummary: String? = null,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val currentPage: Int = 1,
    val totalPages: Int = 1,
    val shuffleNonce: Int = 0,
    val items: List<TmdbMediaSummaryDto> = emptyList(),
    val matchingPeople: List<TmdbPersonSearchResultDto> = emptyList(),
    val matchingCollections: List<TmdbCollectionSummaryDto> = emptyList(),
    val errorMessage: String? = null,
    val addingKeys: Set<String> = emptySet(),
    val bannerMessage: String? = null
) {
    val canLoadMore: Boolean
        get() = selectedCategory != DiscoverCategory.AI_PICKS && !isLoading && !isLoadingMore && currentPage < totalPages
}

data class AiPicksUiState(
    val moodPrompt: String = "",
    val isLoading: Boolean = false,
    val items: List<TmdbMediaSummaryDto> = emptyList(),
    val tasteSummary: String? = null,
    val errorMessage: String? = null,
    val activeModelUsed: String = AppSettings.DEFAULT_GEMINI_MODEL,
    val cacheKey: String? = null
)

enum class UniversalSearchScope(val displayName: String) {
    ALL("All"),
    NEW_TMDB("TMDB Catalog"),
    LIBRARY("In Library"),
    PEOPLE("People & Crew"),
    FRANCHISES("Franchises")
}

data class UniversalSearchUiState(
    val query: String = "",
    val scope: UniversalSearchScope = UniversalSearchScope.ALL,
    val isLoading: Boolean = false,
    val libraryMatches: List<MediaEntity> = emptyList(),
    val tmdbItems: List<TmdbMediaSummaryDto> = emptyList(),
    val peopleResults: List<TmdbPersonSearchResultDto> = emptyList(),
    val collectionResults: List<TmdbCollectionSummaryDto> = emptyList(),
    val errorMessage: String? = null
)

data class DiscoverMediaDetailState(
    val summary: TmdbMediaSummaryDto,
    val isMovie: Boolean = false,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val tvDetail: TmdbTvDetailDto? = null,
    val movieDetail: TmdbMovieDetailDto? = null,
    val collectionDetail: TmdbCollectionDetailDto? = null,
    val franchiseItems: List<TmdbMediaSummaryDto> = emptyList(),
    val cast: List<TmdbCastMemberDto> = emptyList(),
    val seasons: List<TmdbSeasonDto> = emptyList(),
    val seasonEpisodesMap: Map<Int, List<TmdbEpisodeDto>> = emptyMap(),
    val loadingSeasonNumbers: Set<Int> = emptySet(),
    val selectedSeasonNumber: Int = 1,
    val relatedItems: List<TmdbMediaSummaryDto> = emptyList(),
    val totalSeasons: Int = 1,
    val totalEpisodes: Int = 1,
    val runtimeMinutes: Int? = null,
    val statusText: String? = null,
    val genres: List<String> = emptyList()
) {
    val mediaKey: String
        get() = buildMediaKey(summary.id, isMovie)

    val franchiseName: String
        get() = collectionDetail?.name
            ?: movieDetail?.belongsToCollection?.name
            ?: "${summary.resolvedTitle.substringBefore(":").substringBefore("-").trim()} Franchise"

    val franchiseCollectionId: Int?
        get() = collectionDetail?.id ?: movieDetail?.belongsToCollection?.id

    val tmdbVoteAverage: Double
        get() = movieDetail?.voteAverage?.takeIf { it > 0.0 }
            ?: tvDetail?.voteAverage?.takeIf { it > 0.0 }
            ?: summary.voteAverage?.takeIf { it > 0.0 }
            ?: 0.0

    val tmdbVoteCount: Int
        get() = movieDetail?.voteCount?.takeIf { it > 0 }
            ?: tvDetail?.voteCount?.takeIf { it > 0 }
            ?: summary.voteCount?.takeIf { it > 0 }
            ?: 0

    val originalLanguageName: String?
        get() = movieDetail?.resolvedLanguageName
            ?: tvDetail?.resolvedLanguageName
            ?: formatIsoLanguageName(summary.originalLanguage)

    val spokenLanguages: List<String>
        get() = movieDetail?.resolvedSpokenLanguages
            ?: tvDetail?.resolvedSpokenLanguages
            ?: emptyList()

    val countries: List<String>
        get() = movieDetail?.resolvedCountries
            ?: tvDetail?.resolvedCountries
            ?: summary.originCountry.orEmpty().mapNotNull { formatIsoCountryName(it) }

    val certification: String?
        get() = movieDetail?.resolvedCertification ?: tvDetail?.resolvedCertification

    val tagline: String?
        get() = (movieDetail?.tagline ?: tvDetail?.tagline)?.trim()?.takeIf { it.isNotBlank() }

    val originalTitleDiffers: String?
        get() {
            val orig = (movieDetail?.originalTitle ?: tvDetail?.originalName ?: summary.originalTitle ?: summary.originalName)?.trim()
            val display = (movieDetail?.title ?: tvDetail?.name ?: summary.resolvedTitle).trim()
            return orig?.takeIf { it.isNotBlank() && !it.equals(display, ignoreCase = true) }
        }

    val directorsOrCreators: List<Pair<Int, String>>
        get() = movieDetail?.resolvedDirectors ?: tvDetail?.resolvedCreators ?: emptyList()

    val studios: List<String>
        get() = movieDetail?.resolvedStudios ?: tvDetail?.resolvedStudios ?: emptyList()

    val trailerYoutubeUrl: String?
        get() = movieDetail?.resolvedTrailerYoutubeUrl ?: tvDetail?.resolvedTrailerYoutubeUrl

    val airSpan: String?
        get() = tvDetail?.resolvedAirSpan
}

data class FranchiseDetailUiState(
    val collectionId: Int,
    val collectionName: String,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val detail: TmdbCollectionDetailDto? = null,
    val parts: List<TmdbMediaSummaryDto> = emptyList()
) {
    val backdropUrl: String? get() = detail?.fullBackdropUrl
    val posterUrl: String? get() = detail?.fullPosterUrl
    val overview: String? get() = detail?.overview
}

data class PersonDetailUiState(
    val personId: Int? = null,
    val personName: String,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val sortOrder: FilmographySortOrder = FilmographySortOrder.LATEST_FIRST,
    val detail: TmdbPersonDetailDto? = null,
    val allCredits: List<TmdbPersonCreditItemDto> = emptyList(),
    val movieCredits: List<TmdbPersonCreditItemDto> = emptyList(),
    val tvCredits: List<TmdbPersonCreditItemDto> = emptyList(),
    val crewCredits: List<TmdbPersonCreditItemDto> = emptyList()
)

data class SeriesWatchedPromptState(
    val summary: TmdbMediaSummaryDto,
    val isLoadingDetails: Boolean = false,
    val isMovie: Boolean = false,
    val tvDetail: TmdbTvDetailDto? = null,
    val totalSeasons: Int = 1,
    val totalEpisodes: Int = 12,
    val existingEntity: MediaEntity? = null
)

sealed interface OverlayNavEntry {
    data class LibraryMedia(
        val mediaKey: String,
        val enrichedDetail: DiscoverMediaDetailState?
    ) : OverlayNavEntry

    data class DiscoverMedia(val detailState: DiscoverMediaDetailState) : OverlayNavEntry
    data class Person(val personState: PersonDetailUiState) : OverlayNavEntry
    data class Franchise(val franchiseState: FranchiseDetailUiState) : OverlayNavEntry
}

data class ApiConnectionTestState(
    val isTesting: Boolean = false,
    val isSuccess: Boolean? = null,
    val message: String? = null
)

data class CloudSyncUiState(
    val isSyncing: Boolean = false,
    val isRestoring: Boolean = false,
    val isAuthenticating: Boolean = false,
    val statusMessage: String? = null,
    val isError: Boolean = false,
    val show403Helper: Boolean = false,
    val pendingConsentIntent: Intent? = null
)

data class UndoSnackbarState(
    val id: Long = System.currentTimeMillis(),
    val message: String,
    val onUndo: () -> Unit
)

data class MediaStatsUiState(
    val totalItems: Int = 0,
    val totalEpisodesWatched: Int = 0,
    val totalEpisodesPlanned: Int = 0,
    val totalMinutesWatched: Int = 0,
    val totalHoursWatched: Float = 0f,
    val tvHoursWatched: Float = 0f,
    val animeHoursWatched: Float = 0f,
    val movieHoursWatched: Float = 0f,
    val meanRating: Float = 0f,
    val ratedCount: Int = 0,
    val statusCounts: Map<UserStatus, Int> = emptyMap(),
    val mediaTypeCounts: Map<MediaType, Int> = emptyMap(),
    val genreBreakdown: List<Pair<String, Int>> = emptyList()
)

@OptIn(FlowPreview::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class MediaViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: MediaRepository
    private val settingsRepository: SettingsRepository = SettingsRepository(application)
    val googleDocsSyncService: GoogleDocsSyncService = GoogleDocsSyncService(application)

    private val connectivityManager =
        application.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    val settingsState: StateFlow<AppSettings> = settingsRepository.settingsFlow

    private val isRestoringFromCloud = AtomicBoolean(false)
    private val cloudSyncMutex = Mutex()
    private var lastSyncedSignature: Int? = null
    private var hadEmptyLibraryAtStartup = false

    init {
        val initialSettings = settingsRepository.settingsFlow.value
        TmdbClient.applyCredentials(initialSettings.customApiKey, initialSettings.customBearerToken)
        val db = AppDatabase.getDatabase(application)
        repository = MediaRepository(
            mediaDao = db.mediaDao(),
            apiService = TmdbClient.apiService
        )
        EpisodeReminderWorker.ensureChannel(application)
        EpisodeReminderWorker.schedule(application, initialSettings.episodeRemindersEnabled)
    }

    val allLibraryItems: StateFlow<List<MediaEntity>> = repository.allTrackedMedia
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allDismissedRecommendations: StateFlow<List<DismissedRecommendationEntity>> =
        repository.allDismissedRecommendations
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _filterState = MutableStateFlow(LibraryFilterState())
    val filterState: StateFlow<LibraryFilterState> = _filterState.asStateFlow()

    /**
     * Freezes the visual card order during quick +1 episode / mark-completed taps so cards
     * never teleport to the top under the user's thumb and cause accidental taps on neighbors.
     */
    private val _pinnedLibraryOrderKeys = MutableStateFlow<List<String>?>(null)
    private val lastQuickActionAtMs = mutableMapOf<String, Long>()

    fun clearPinnedLibraryOrder() {
        _pinnedLibraryOrderKeys.value = null
    }

    val filteredLibraryItems: StateFlow<List<MediaEntity>> = combine(
        allLibraryItems,
        _filterState,
        settingsState.map { it.librarySortOrder },
        _pinnedLibraryOrderKeys
    ) { items, filter, sortOrder, pinnedKeys ->
        val filtered = items.filter { entity ->
            val matchesQuery = if (filter.searchQuery.isBlank()) true else {
                val q = filter.searchQuery.trim()
                entity.title.contains(q, ignoreCase = true) ||
                    entity.genres.contains(q, ignoreCase = true) ||
                    entity.castList.contains(q, ignoreCase = true) ||
                    entity.userNotes.contains(q, ignoreCase = true)
            }
            val matchesStatus = filter.selectedStatus == null || entity.parsedUserStatus == filter.selectedStatus
            val matchesType = filter.selectedMediaType == null || entity.parsedMediaType == filter.selectedMediaType
            matchesQuery && matchesStatus && matchesType
        }
        when (sortOrder) {
            LibrarySortOrder.RECENTLY_UPDATED -> {
                if (pinnedKeys != null) {
                    val indexMap = pinnedKeys.withIndex().associate { it.value to it.index }
                    filtered.sortedWith(
                        compareBy<MediaEntity> { indexMap[it.mediaKey] ?: -1 }
                            .thenByDescending { it.lastUpdated }
                    )
                } else {
                    filtered.sortedByDescending { it.lastUpdated }
                }
            }
            LibrarySortOrder.HIGHEST_RATED -> filtered.sortedWith(
                compareByDescending<MediaEntity> { it.userRating }.thenByDescending { it.lastUpdated }
            )
            LibrarySortOrder.TITLE_AZ -> filtered.sortedBy { it.title.lowercase(Locale.US) }
            LibrarySortOrder.RELEASE_YEAR -> filtered.sortedByDescending { it.releaseDate }
            LibrarySortOrder.PROGRESS_DESC -> filtered.sortedByDescending { it.progressFraction }
            LibrarySortOrder.WATCH_TIME_DESC -> filtered.sortedByDescending { it.totalWatchedMinutes }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeSeriesUpNext: StateFlow<List<MediaEntity>> = combine(
        allLibraryItems,
        _pinnedLibraryOrderKeys
    ) { items, pinnedKeys ->
        val active = items.filter { !it.isMovie && it.parsedUserStatus == UserStatus.WATCHING && it.isReleased }
        if (pinnedKeys != null) {
            val indexMap = pinnedKeys.withIndex().associate { it.value to it.index }
            active.sortedWith(
                compareBy<MediaEntity> { indexMap[it.mediaKey] ?: Int.MAX_VALUE }
                    .thenByDescending { it.lastUpdated }
            ).take(12)
        } else {
            active.sortedByDescending { it.lastUpdated }.take(12)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val upcomingEpisodes: StateFlow<List<MediaEntity>> = allLibraryItems
        .map { items ->
            items.filter { item ->
                item.hasUpcomingEpisode && (daysUntilTmdbDate(item.nextEpisodeAirDate) ?: -1) >= 0
            }.sortedBy { it.nextEpisodeAirDate }
                .take(10)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Unified media key selection
    private val _selectedMediaKey = MutableStateFlow<String?>(null)
    val selectedMediaEntity: StateFlow<MediaEntity?> = combine(
        allLibraryItems,
        _selectedMediaKey
    ) { items, selectedKey ->
        if (selectedKey == null) null else items.find { it.mediaKey == selectedKey }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val selectedMediaWatchedEpisodes: StateFlow<Set<Pair<Int, Int>>> = _selectedMediaKey
        .flatMapLatest { key ->
            if (key == null) flowOf(emptySet())
            else repository.observeWatchedEpisodes(key).map { rows ->
                rows.map { it.seasonNumber to it.episodeNumber }.toSet()
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    private val _libraryMediaEnrichedDetail = MutableStateFlow<DiscoverMediaDetailState?>(null)
    val libraryMediaEnrichedDetail: StateFlow<DiscoverMediaDetailState?> = _libraryMediaEnrichedDetail.asStateFlow()

    private val _discoverMediaDetail = MutableStateFlow<DiscoverMediaDetailState?>(null)
    val discoverMediaDetail: StateFlow<DiscoverMediaDetailState?> = _discoverMediaDetail.asStateFlow()

    val discoverMediaWatchedEpisodes: StateFlow<Set<Pair<Int, Int>>> = _discoverMediaDetail
        .flatMapLatest { state ->
            if (state == null || state.isMovie) flowOf(emptySet())
            else repository.observeWatchedEpisodes(state.mediaKey).map { rows ->
                rows.map { it.seasonNumber to it.episodeNumber }.toSet()
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    private val _overlayBackStack = MutableStateFlow<List<OverlayNavEntry>>(emptyList())
    val overlayBackStack: StateFlow<List<OverlayNavEntry>> = _overlayBackStack.asStateFlow()

    private val _personDetailState = MutableStateFlow<PersonDetailUiState?>(null)
    val personDetailState: StateFlow<PersonDetailUiState?> = _personDetailState.asStateFlow()

    private val _franchiseDetailState = MutableStateFlow<FranchiseDetailUiState?>(null)
    val franchiseDetailState: StateFlow<FranchiseDetailUiState?> = _franchiseDetailState.asStateFlow()

    private val _seriesWatchedPrompt = MutableStateFlow<SeriesWatchedPromptState?>(null)
    val seriesWatchedPrompt: StateFlow<SeriesWatchedPromptState?> = _seriesWatchedPrompt.asStateFlow()

    private val _quickRateMediaKey = MutableStateFlow<String?>(null)
    val quickRateMediaEntity: StateFlow<MediaEntity?> = combine(
        allLibraryItems,
        _quickRateMediaKey
    ) { items, key ->
        if (key == null) null else items.find { it.mediaKey == key }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _undoSnackbarState = MutableStateFlow<UndoSnackbarState?>(null)
    val undoSnackbarState: StateFlow<UndoSnackbarState?> = _undoSnackbarState.asStateFlow()

    private val _isSettingsOpen = MutableStateFlow(false)
    val isSettingsOpen: StateFlow<Boolean> = _isSettingsOpen.asStateFlow()

    private val _isUniversalSearchOpen = MutableStateFlow(false)
    val isUniversalSearchOpen: StateFlow<Boolean> = _isUniversalSearchOpen.asStateFlow()

    private val _universalSearchState = MutableStateFlow(UniversalSearchUiState())
    val universalSearchState: StateFlow<UniversalSearchUiState> = _universalSearchState.asStateFlow()

    private val _apiTestState = MutableStateFlow(ApiConnectionTestState())
    val apiTestState: StateFlow<ApiConnectionTestState> = _apiTestState.asStateFlow()

    private val _geminiTestState = MutableStateFlow(ApiConnectionTestState())
    val geminiTestState: StateFlow<ApiConnectionTestState> = _geminiTestState.asStateFlow()

    private val _cloudSyncState = MutableStateFlow(CloudSyncUiState())
    val cloudSyncState: StateFlow<CloudSyncUiState> = _cloudSyncState.asStateFlow()

    private val _localBackupMessage = MutableStateFlow<String?>(null)
    val localBackupMessage: StateFlow<String?> = _localBackupMessage.asStateFlow()

    private val _aiPicksState = MutableStateFlow(
        AiPicksUiState(activeModelUsed = settingsRepository.settingsFlow.value.geminiModel)
    )
    val aiPicksState: StateFlow<AiPicksUiState> = _aiPicksState.asStateFlow()

    private val _discoverState = MutableStateFlow(
        DiscoverUiState(
            hideDocsAndTalkShows = settingsRepository.settingsFlow.value.hideDocsAndTalkShows,
            hideKidsAndFamily = settingsRepository.settingsFlow.value.hideKidsAndFamily
        )
    )
    val discoverState: StateFlow<DiscoverUiState> = _discoverState.asStateFlow()

    // Fixed: statsState no longer combines unnecessarily with _filterState!
    val statsState: StateFlow<MediaStatsUiState> = allLibraryItems
        .map { items ->
            val totalItems = items.size
            val totalEpisodesWatched = items.sumOf { it.watchedEpisodes }
            val totalEpisodesPlanned = items.sumOf { it.totalEpisodes.coerceAtLeast(it.watchedEpisodes) }
            val totalMinutesWatched = items.sumOf { it.totalWatchedMinutes }
            val tvMinutes = items.filter { it.parsedMediaType == MediaType.TV }.sumOf { it.totalWatchedMinutes }
            val animeMinutes = items.filter { it.parsedMediaType == MediaType.ANIME }.sumOf { it.totalWatchedMinutes }
            val movieMinutes = items.filter { it.isMovie }.sumOf { it.totalWatchedMinutes }
            val ratedItems = items.filter { it.userRating > 0f }
            val meanRating = if (ratedItems.isNotEmpty()) ratedItems.map { it.userRating }.average().toFloat() else 0f
            val statusCounts = UserStatus.entries.associateWith { s -> items.count { it.parsedUserStatus == s } }
            val mediaTypeCounts = MediaType.entries.associateWith { t -> items.count { it.parsedMediaType == t } }
            val genreMap = mutableMapOf<String, Int>()
            items.forEach { m -> m.genreList.forEach { g -> genreMap[g] = (genreMap[g] ?: 0) + 1 } }
            val topGenres = genreMap.entries.sortedByDescending { it.value }.take(8).map { it.key to it.value }
            MediaStatsUiState(
                totalItems = totalItems,
                totalEpisodesWatched = totalEpisodesWatched,
                totalEpisodesPlanned = totalEpisodesPlanned,
                totalMinutesWatched = totalMinutesWatched,
                totalHoursWatched = totalMinutesWatched / 60f,
                tvHoursWatched = tvMinutes / 60f,
                animeHoursWatched = animeMinutes / 60f,
                movieHoursWatched = movieMinutes / 60f,
                meanRating = meanRating,
                ratedCount = ratedItems.size,
                statusCounts = statusCounts,
                mediaTypeCounts = mediaTypeCounts,
                genreBreakdown = topGenres
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MediaStatsUiState())

    private var searchJob: Job? = null
    private var universalSearchJob: Job? = null
    private var detailJob: Job? = null
    private var libraryEnrichJob: Job? = null
    private var personJob: Job? = null
    private var franchiseJob: Job? = null
    private var notesSaveJob: Job? = null
    private var aiJob: Job? = null
    private val seasonDetailCache = mutableMapOf<String, List<TmdbEpisodeDto>>()

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            super.onAvailable(network)
            val s = settingsState.value
            if (s.hasPendingCloudSync && s.autoSyncGoogleDocs && s.isGoogleSignedIn) {
                viewModelScope.launch {
                    delay(800L)
                    executeBackgroundGoogleDocsSync(
                        items = repository.getAllMediaSnapshot(),
                        reason = "Network restored — syncing queued offline changes"
                    )
                }
            }
        }
    }

    init {
        viewModelScope.launch {
            val initialItems = repository.allTrackedMedia.first()
            hadEmptyLibraryAtStartup = initialItems.isEmpty()
            lastSyncedSignature = computeLibrarySignature(initialItems)
            loadDiscoverCategory(category = DiscoverCategory.FOR_YOU, resetPage = true)
        }

        viewModelScope.launch {
            repository.allTrackedMedia
                .drop(1)
                .debounce(2500L)
                .collectLatest { updatedItems ->
                    if (hadEmptyLibraryAtStartup && updatedItems.isNotEmpty()) {
                        hadEmptyLibraryAtStartup = false
                        if (_discoverState.value.selectedCategory == DiscoverCategory.FOR_YOU &&
                            _discoverState.value.query.isBlank()
                        ) {
                            loadDiscoverCategory(DiscoverCategory.FOR_YOU, resetPage = true)
                        }
                    }

                    if (_discoverState.value.hideTrackedItems && _discoverState.value.query.isBlank()) {
                        val trackedKeys = updatedItems.map { it.mediaKey }.toSet()
                        val cur = _discoverState.value.items
                        if (cur.any { trackedKeys.contains(it.mediaKey) }) {
                            _discoverState.value = _discoverState.value.copy(
                                items = cur.filterNot { trackedKeys.contains(it.mediaKey) }
                            )
                        }
                    }

                    val newSignature = computeLibrarySignature(updatedItems)
                    if (isRestoringFromCloud.get()) {
                        lastSyncedSignature = newSignature
                        return@collectLatest
                    }
                    if (lastSyncedSignature != null && newSignature == lastSyncedSignature) {
                        return@collectLatest
                    }
                    lastSyncedSignature = newSignature

                    val s = settingsState.value
                    if (s.autoSyncGoogleDocs && s.isGoogleDocLinked && s.isGoogleSignedIn) {
                        executeBackgroundGoogleDocsSync(updatedItems, "Auto-syncing changes to Google Docs…")
                    } else if (s.autoSyncGoogleDocs && s.isGoogleDocLinked) {
                        settingsRepository.updateSettings { it.copy(hasPendingCloudSync = true) }
                    }
                }
        }

        runCatching {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager?.registerNetworkCallback(request, networkCallback)
        }
    }

    override fun onCleared() {
        super.onCleared()
        runCatching { connectivityManager?.unregisterNetworkCallback(networkCallback) }
    }

    private fun computeLibrarySignature(items: List<MediaEntity>): Int =
        items.fold(17) { acc, item ->
            var h = acc * 31 + item.mediaKey.hashCode()
            h = h * 31 + item.watchedEpisodes
            h = h * 31 + item.currentSeason
            h = h * 31 + item.userStatus.hashCode()
            h = h * 31 + item.userRating.hashCode()
            h = h * 31 + item.userNotes.hashCode()
            h = h * 31 + item.reminderEnabled.hashCode()
            h
        }

    private fun isNetworkConnected(): Boolean {
        val cm = connectivityManager ?: return true
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    // --- Settings Actions ---

    fun openSettings() {
        _apiTestState.value = ApiConnectionTestState()
        _geminiTestState.value = ApiConnectionTestState()
        _localBackupMessage.value = null
        _isSettingsOpen.value = true
    }

    fun closeSettings() {
        _isSettingsOpen.value = false
    }

    fun updateThemePreference(theme: ThemePreference) {
        settingsRepository.updateSettings { it.copy(themePreference = theme) }
    }

    fun updateDynamicColors(enabled: Boolean) {
        settingsRepository.updateSettings { it.copy(useDynamicColors = enabled) }
    }

    fun updateCompactCards(enabled: Boolean) {
        settingsRepository.updateSettings { it.copy(compactCards = enabled) }
    }

    fun updateDiscoverPosterGridMode(enabled: Boolean) {
        settingsRepository.updateSettings { it.copy(discoverPosterGridMode = enabled) }
    }

    fun updateLibrarySortOrder(order: LibrarySortOrder) {
        _pinnedLibraryOrderKeys.value = null
        settingsRepository.updateSettings { it.copy(librarySortOrder = order) }
    }

    fun updateDefaultAddStatus(status: UserStatus) {
        settingsRepository.updateSettings { it.copy(defaultAddStatus = status) }
    }

    fun updateAutoCompleteOnMax(enabled: Boolean) {
        settingsRepository.updateSettings { it.copy(autoCompleteOnMaxEpisodes = enabled) }
    }

    fun updateEpisodeRemindersEnabled(enabled: Boolean) {
        settingsRepository.updateSettings { it.copy(episodeRemindersEnabled = enabled) }
        EpisodeReminderWorker.schedule(getApplication(), enabled)
        if (enabled) {
            EpisodeReminderWorker.runNow(getApplication())
        }
    }

    fun triggerReminderCheckNow() {
        EpisodeReminderWorker.runNow(getApplication())
    }

    fun updateAutoSyncGoogleDocs(enabled: Boolean) {
        settingsRepository.updateSettings { it.copy(autoSyncGoogleDocs = enabled) }
        if (enabled && settingsState.value.isGoogleSignedIn && settingsState.value.isGoogleDocLinked && allLibraryItems.value.isNotEmpty()) {
            pushToGoogleDocsNow()
        }
    }

    fun updateContentLanguage(language: String) {
        settingsRepository.updateSettings { it.copy(contentLanguage = language) }
        refreshActiveDiscoverFeed()
    }

    fun updateIncludeAdult(includeAdult: Boolean) {
        settingsRepository.updateSettings { it.copy(includeAdult = includeAdult) }
        refreshActiveDiscoverFeed()
    }

    fun updateHideDocsAndTalkShows(hide: Boolean) {
        settingsRepository.updateSettings { it.copy(hideDocsAndTalkShows = hide) }
        _discoverState.value = _discoverState.value.copy(hideDocsAndTalkShows = hide, currentPage = 1, errorMessage = null)
        refreshActiveDiscoverFeed()
    }

    fun updateHideKidsAndFamily(hide: Boolean) {
        settingsRepository.updateSettings { it.copy(hideKidsAndFamily = hide) }
        _discoverState.value = _discoverState.value.copy(hideKidsAndFamily = hide, currentPage = 1, errorMessage = null)
        refreshActiveDiscoverFeed()
    }

    fun saveCustomApiCredentials(apiKey: String, bearerToken: String) {
        val updated = settingsRepository.updateSettings {
            it.copy(customApiKey = apiKey.trim(), customBearerToken = bearerToken.trim())
        }
        TmdbClient.applyCredentials(updated.customApiKey, updated.customBearerToken)
        refreshActiveDiscoverFeed()
    }

    fun resetApiCredentialsToDefault() {
        val updated = settingsRepository.resetApiCredentials()
        TmdbClient.applyCredentials(updated.customApiKey, updated.customBearerToken)
        _apiTestState.value = ApiConnectionTestState(false, true, "Restored built-in TMDB credentials.")
        refreshActiveDiscoverFeed()
    }

    fun saveGeminiSettings(customApiKey: String, model: String) {
        settingsRepository.updateSettings {
            it.copy(
                customGeminiApiKey = customApiKey.trim(),
                geminiModel = model.trim().ifBlank { AppSettings.DEFAULT_GEMINI_MODEL }
            )
        }
    }

    fun testGeminiConnection(candidateKey: String, candidateModel: String) {
        viewModelScope.launch {
            val effectiveKey = candidateKey.trim().ifBlank { settingsState.value.effectiveGeminiApiKey }
            val model = candidateModel.trim().ifBlank { AppSettings.DEFAULT_GEMINI_MODEL }
            _geminiTestState.value = ApiConnectionTestState(isTesting = true, message = "Testing $model…")
            val result = repository.testGeminiConnection(effectiveKey, model)
            result.fold(
                onSuccess = { msg ->
                    settingsRepository.updateSettings {
                        it.copy(customGeminiApiKey = candidateKey.trim(), geminiModel = model)
                    }
                    _geminiTestState.value = ApiConnectionTestState(false, true, msg)
                },
                onFailure = { err ->
                    _geminiTestState.value = ApiConnectionTestState(false, false, err.localizedMessage ?: "Connection failed")
                }
            )
        }
    }

    fun testTmdbConnection(candidateApiKey: String, candidateBearerToken: String) {
        viewModelScope.launch {
            _apiTestState.value = ApiConnectionTestState(isTesting = true, message = "Testing TMDB connection…")
            TmdbClient.applyCredentials(candidateApiKey.trim(), candidateBearerToken.trim())
            val startMs = System.currentTimeMillis()
            val result = repository.fetchCategoryPage(
                category = DiscoverCategory.TRENDING_NOW,
                sortOption = DiscoverSortOption.MOST_POPULAR,
                page = 1,
                libraryItems = allLibraryItems.value,
                hideTrackedItems = false,
                language = settingsState.value.contentLanguage
            )
            val elapsedMs = System.currentTimeMillis() - startMs
            result.fold(
                onSuccess = { pageRes ->
                    settingsRepository.updateSettings {
                        it.copy(customApiKey = candidateApiKey.trim(), customBearerToken = candidateBearerToken.trim())
                    }
                    _apiTestState.value = ApiConnectionTestState(
                        false, true, "Connected (${elapsedMs}ms) · ${pageRes.items.size} trending titles loaded."
                    )
                },
                onFailure = { err ->
                    val stored = settingsState.value
                    TmdbClient.applyCredentials(stored.customApiKey, stored.customBearerToken)
                    _apiTestState.value = ApiConnectionTestState(
                        false, false, "Connection failed: ${err.localizedMessage ?: "Unauthorized / Network error"}"
                    )
                }
            )
        }
    }

    fun clearCompletedMediaFromVault() {
        viewModelScope.launch {
            repository.deleteCompletedMedia()
            _discoverState.value = _discoverState.value.copy(bannerMessage = "Cleared all completed titles.")
        }
    }

    fun wipeAllMediaFromVault() {
        viewModelScope.launch {
            _selectedMediaKey.value = null
            repository.deleteAllMedia()
        }
    }

    fun clearDismissedRecommendations() {
        viewModelScope.launch {
            repository.clearAllDismissed()
            if (_discoverState.value.selectedCategory == DiscoverCategory.FOR_YOU) {
                loadDiscoverCategory(DiscoverCategory.FOR_YOU, resetPage = true)
            }
        }
    }

    // --- Offline Local JSON Export / Import ---

    fun exportLibraryJsonToUri(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val items = repository.getAllMediaSnapshot()
                    val eps = repository.getAllWatchedEpisodesSnapshot()
                    val dismissed = repository.getAllDismissedSnapshot()
                    val json = googleDocsSyncService.buildLocalJsonBackup(items, eps, dismissed, settingsState.value)
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { os ->
                        os.write(json.toByteArray(Charsets.UTF_8))
                    } ?: throw IllegalStateException("Could not open file for writing.")
                    items.size
                }
            }
            _localBackupMessage.value = result.fold(
                onSuccess = { count -> "Exported $count titles + episode logs to JSON backup." },
                onFailure = { err -> "Export failed: ${err.localizedMessage ?: "Unknown error"}" }
            )
        }
    }

    fun importLibraryJsonFromUri(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val text = getApplication<Application>().contentResolver.openInputStream(uri)?.use { ins ->
                        ins.bufferedReader(Charsets.UTF_8).readText()
                    } ?: throw IllegalStateException("Could not read selected file.")
                    val payload = googleDocsSyncService.parseLocalJsonBackup(text)
                    val restored = repository.restoreMediaLibrary(
                        items = payload.records,
                        episodes = payload.watchedEpisodes.orEmpty(),
                        dismissed = payload.dismissedRecommendations.orEmpty()
                    )
                    payload.preferences?.let { settingsRepository.applyRestoredPreferences(it) }
                    restored
                }
            }
            _localBackupMessage.value = result.fold(
                onSuccess = { count -> "Imported $count titles from local backup (newer local edits preserved)." },
                onFailure = { err -> "Import failed: ${err.localizedMessage ?: "Invalid JSON file"}" }
            )
        }
    }

    // --- Library Filter Actions ---

    fun updateLibrarySearchQuery(query: String) {
        _pinnedLibraryOrderKeys.value = null
        _filterState.value = _filterState.value.copy(searchQuery = query)
    }

    fun toggleStatusFilter(status: UserStatus?) {
        _pinnedLibraryOrderKeys.value = null
        val current = _filterState.value.selectedStatus
        _filterState.value = _filterState.value.copy(selectedStatus = if (current == status) null else status)
    }

    fun toggleMediaTypeFilter(mediaType: MediaType?) {
        _pinnedLibraryOrderKeys.value = null
        val current = _filterState.value.selectedMediaType
        _filterState.value = _filterState.value.copy(selectedMediaType = if (current == mediaType) null else mediaType)
    }

    fun clearLibraryFilters() {
        _pinnedLibraryOrderKeys.value = null
        _filterState.value = LibraryFilterState()
    }

    // --- Snackbar Undo & Quick Rate ---

    fun dismissUndoSnackbar() {
        _undoSnackbarState.value = null
    }

    fun dismissQuickRate() {
        _quickRateMediaKey.value = null
    }

    fun submitQuickRating(media: MediaEntity, rating: Float) {
        _quickRateMediaKey.value = null
        updateMediaDynamic(media = media, newRating = rating)
    }

    // --- Unified Overlay BackStack Helpers ---

    private fun captureCurrentActiveOverlay(): OverlayNavEntry? {
        _personDetailState.value?.let { return OverlayNavEntry.Person(it) }
        _franchiseDetailState.value?.let { return OverlayNavEntry.Franchise(it) }
        _discoverMediaDetail.value?.let { return OverlayNavEntry.DiscoverMedia(it) }
        _selectedMediaKey.value?.let { key ->
            return OverlayNavEntry.LibraryMedia(key, _libraryMediaEnrichedDetail.value)
        }
        return null
    }

    private fun clearAllActiveOverlaySlots() {
        detailJob?.cancel()
        libraryEnrichJob?.cancel()
        personJob?.cancel()
        franchiseJob?.cancel()
        _selectedMediaKey.value = null
        _libraryMediaEnrichedDetail.value = null
        _discoverMediaDetail.value = null
        _personDetailState.value = null
        _franchiseDetailState.value = null
    }

    private fun pushCurrentOverlayIfAny() {
        val current = captureCurrentActiveOverlay() ?: return
        _overlayBackStack.value = (_overlayBackStack.value + current).takeLast(14)
    }

    fun navigateBackOverlay(): Boolean {
        if (_seriesWatchedPrompt.value != null) {
            dismissSeriesWatchedPrompt()
            return true
        }
        if (_isSettingsOpen.value) {
            closeSettings()
            return true
        }
        val stack = _overlayBackStack.value
        if (stack.isNotEmpty()) {
            val previous = stack.last()
            _overlayBackStack.value = stack.dropLast(1)
            clearAllActiveOverlaySlots()
            when (previous) {
                is OverlayNavEntry.LibraryMedia -> {
                    _selectedMediaKey.value = previous.mediaKey
                    _libraryMediaEnrichedDetail.value = previous.enrichedDetail
                    val media = allLibraryItems.value.find { it.mediaKey == previous.mediaKey }
                    if (media != null && (previous.enrichedDetail == null || previous.enrichedDetail.isLoading)) {
                        fetchEnrichedDetailsForLibraryMedia(media)
                    }
                }
                is OverlayNavEntry.DiscoverMedia -> {
                    _discoverMediaDetail.value = previous.detailState
                    if (previous.detailState.isLoading) {
                        loadDiscoverMediaDetailInternal(previous.detailState.summary)
                    }
                }
                is OverlayNavEntry.Person -> {
                    _personDetailState.value = previous.personState
                    if (previous.personState.isLoading) {
                        if (previous.personState.personId != null) {
                            openPersonFilmography(previous.personState.personId, previous.personState.personName, recordHistory = false)
                        } else {
                            openPersonFilmographyByName(previous.personState.personName, recordHistory = false)
                        }
                    }
                }
                is OverlayNavEntry.Franchise -> {
                    _franchiseDetailState.value = previous.franchiseState
                    if (previous.franchiseState.isLoading) {
                        openFranchiseCollection(previous.franchiseState.collectionId, previous.franchiseState.collectionName, recordHistory = false)
                    }
                }
            }
            return true
        }
        if (captureCurrentActiveOverlay() != null) {
            closeAllMediaOverlays()
            return true
        }
        if (_isUniversalSearchOpen.value) {
            closeUniversalSearch()
            return true
        }
        return false
    }

    fun closeAllMediaOverlays() {
        _overlayBackStack.value = emptyList()
        clearAllActiveOverlaySlots()
    }

    fun openMediaByKey(mediaKey: String) {
        viewModelScope.launch {
            val entity = allLibraryItems.value.find { it.mediaKey == mediaKey }
                ?: repository.getLocalMediaByKey(mediaKey)
            if (entity != null) {
                openMediaDetail(entity, clearBackStack = true)
            }
        }
    }

    // --- Universal Search ---

    fun openUniversalSearch() {
        _isUniversalSearchOpen.value = true
        val currentQ = _universalSearchState.value.query
        if (currentQ.isNotBlank()) refreshLocalUniversalSearchMatches(currentQ)
    }

    fun closeUniversalSearch() {
        _isUniversalSearchOpen.value = false
    }

    fun selectUniversalSearchScope(scope: UniversalSearchScope) {
        if (_universalSearchState.value.scope == scope) return
        _universalSearchState.value = _universalSearchState.value.copy(scope = scope)
        val q = _universalSearchState.value.query
        if (q.isNotBlank()) executeUniversalSearch(q, scope)
    }

    fun onUniversalSearchQueryChange(newQuery: String) {
        val trimmed = newQuery.trim()
        _universalSearchState.value = _universalSearchState.value.copy(
            query = newQuery,
            libraryMatches = computeLocalLibraryMatches(trimmed),
            errorMessage = null
        )
        universalSearchJob?.cancel()
        if (trimmed.isBlank()) {
            _universalSearchState.value = _universalSearchState.value.copy(
                isLoading = false, tmdbItems = emptyList(), peopleResults = emptyList(), collectionResults = emptyList()
            )
            return
        }
        executeUniversalSearch(trimmed, _universalSearchState.value.scope)
    }

    private fun refreshLocalUniversalSearchMatches(query: String) {
        _universalSearchState.value = _universalSearchState.value.copy(
            libraryMatches = computeLocalLibraryMatches(query.trim())
        )
    }

    private fun computeLocalLibraryMatches(trimmedQuery: String): List<MediaEntity> {
        if (trimmedQuery.isBlank()) return emptyList()
        return allLibraryItems.value.filter { item ->
            item.title.contains(trimmedQuery, ignoreCase = true) ||
                item.genres.contains(trimmedQuery, ignoreCase = true) ||
                item.castList.contains(trimmedQuery, ignoreCase = true)
        }
    }

    private fun executeUniversalSearch(query: String, scope: UniversalSearchScope) {
        universalSearchJob?.cancel()
        if (scope == UniversalSearchScope.LIBRARY) {
            _universalSearchState.value = _universalSearchState.value.copy(
                isLoading = false, libraryMatches = computeLocalLibraryMatches(query)
            )
            return
        }
        universalSearchJob = viewModelScope.launch {
            _universalSearchState.value = _universalSearchState.value.copy(isLoading = true, errorMessage = null)
            delay(280)
            val mode = when (scope) {
                UniversalSearchScope.ALL -> DiscoverSearchMode.ALL
                UniversalSearchScope.NEW_TMDB -> DiscoverSearchMode.MEDIA
                UniversalSearchScope.PEOPLE -> DiscoverSearchMode.PEOPLE
                UniversalSearchScope.FRANCHISES -> DiscoverSearchMode.FRANCHISES
                UniversalSearchScope.LIBRARY -> DiscoverSearchMode.ALL
            }
            val s = settingsState.value
            val result = repository.searchMultiMediaPage(
                query = query, searchMode = mode, page = 1,
                hideDocsAndTalkShows = _discoverState.value.hideDocsAndTalkShows,
                language = s.contentLanguage, includeAdult = s.includeAdult
            )
            result.fold(
                onSuccess = { pageRes ->
                    _universalSearchState.value = _universalSearchState.value.copy(
                        isLoading = false,
                        libraryMatches = computeLocalLibraryMatches(query),
                        tmdbItems = pageRes.items.distinctBy { it.mediaKey },
                        peopleResults = pageRes.matchingPeople.distinctBy { it.id },
                        collectionResults = pageRes.matchingCollections.distinctBy { it.id },
                        errorMessage = null
                    )
                },
                onFailure = { err ->
                    _universalSearchState.value = _universalSearchState.value.copy(
                        isLoading = false, errorMessage = err.localizedMessage ?: "Search failed."
                    )
                }
            )
        }
    }

    // --- Library Detail & Season Episodes Loading ---

    fun openMediaDetail(media: MediaEntity, clearBackStack: Boolean = true) {
        if (clearBackStack) {
            _overlayBackStack.value = emptyList()
        } else {
            val current = captureCurrentActiveOverlay()
            if (current != null && !(current is OverlayNavEntry.LibraryMedia && current.mediaKey == media.mediaKey)) {
                pushCurrentOverlayIfAny()
            }
        }
        clearAllActiveOverlaySlots()
        _selectedMediaKey.value = media.mediaKey
        fetchEnrichedDetailsForLibraryMedia(media)
    }

    fun closeMediaDetail() {
        closeAllMediaOverlays()
    }

    fun selectSeasonForActiveDetail(seasonNumber: Int) {
        _libraryMediaEnrichedDetail.value?.let { cur ->
            _libraryMediaEnrichedDetail.value = cur.copy(selectedSeasonNumber = seasonNumber)
            if (!cur.isMovie && !cur.seasonEpisodesMap.containsKey(seasonNumber)) {
                loadSeasonEpisodes(cur.summary.id, seasonNumber, isLibrary = true)
            }
        }
        _discoverMediaDetail.value?.let { cur ->
            _discoverMediaDetail.value = cur.copy(selectedSeasonNumber = seasonNumber)
            if (!cur.isMovie && !cur.seasonEpisodesMap.containsKey(seasonNumber)) {
                loadSeasonEpisodes(cur.summary.id, seasonNumber, isLibrary = false)
            }
        }
    }

    private fun loadSeasonEpisodes(seriesId: Int, seasonNumber: Int, isLibrary: Boolean) {
        val cacheKey = "${seriesId}_s$seasonNumber"
        val cached = seasonDetailCache[cacheKey]
        if (cached != null) {
            applySeasonEpisodes(seriesId, seasonNumber, cached, isLibrary)
            return
        }
        val stateFlow = if (isLibrary) _libraryMediaEnrichedDetail else _discoverMediaDetail
        val cur = stateFlow.value ?: return
        if (cur.summary.id != seriesId) return
        stateFlow.value = cur.copy(loadingSeasonNumbers = cur.loadingSeasonNumbers + seasonNumber)

        viewModelScope.launch {
            val lang = settingsState.value.contentLanguage
            repository.fetchSeasonDetails(seriesId, seasonNumber, lang).onSuccess { detail ->
                val episodes = detail.episodes.orEmpty().sortedBy { it.episodeNumber }
                seasonDetailCache[cacheKey] = episodes
                applySeasonEpisodes(seriesId, seasonNumber, episodes, isLibrary)
            }.onFailure {
                val latest = stateFlow.value
                if (latest != null && latest.summary.id == seriesId) {
                    stateFlow.value = latest.copy(loadingSeasonNumbers = latest.loadingSeasonNumbers - seasonNumber)
                }
            }
        }
    }

    private fun applySeasonEpisodes(seriesId: Int, seasonNumber: Int, episodes: List<TmdbEpisodeDto>, isLibrary: Boolean) {
        val stateFlow = if (isLibrary) _libraryMediaEnrichedDetail else _discoverMediaDetail
        val latest = stateFlow.value ?: return
        if (latest.summary.id != seriesId) return
        stateFlow.value = latest.copy(
            seasonEpisodesMap = latest.seasonEpisodesMap + (seasonNumber to episodes),
            loadingSeasonNumbers = latest.loadingSeasonNumbers - seasonNumber
        )
    }

    private fun fetchEnrichedDetailsForLibraryMedia(media: MediaEntity) {
        libraryEnrichJob?.cancel()
        // CRITICAL FIX: use media.isMovie instead of mediaType == MOVIE so Anime Movies call /movie/{id}!
        val isMovie = media.isMovie
        val placeholderSummary = TmdbMediaSummaryDto(
            id = media.tmdbId,
            mediaType = if (isMovie) "movie" else "tv",
            title = if (isMovie) media.title else null,
            name = if (!isMovie) media.title else null,
            overview = media.overview,
            posterPath = media.posterPath,
            backdropPath = media.backdropPath,
            releaseDate = if (isMovie) media.releaseDate else null,
            firstAirDate = if (!isMovie) media.releaseDate else null
        )
        val initialSeason = media.currentSeason.coerceIn(1, media.totalSeasons.coerceAtLeast(1))
        _libraryMediaEnrichedDetail.value = DiscoverMediaDetailState(
            summary = placeholderSummary,
            isMovie = isMovie,
            isLoading = true,
            selectedSeasonNumber = initialSeason,
            totalSeasons = media.totalSeasons.coerceAtLeast(1),
            totalEpisodes = media.totalEpisodes.coerceAtLeast(1),
            genres = media.genreList
        )

        libraryEnrichJob = viewModelScope.launch {
            val lang = settingsState.value.contentLanguage
            if (isMovie) {
                repository.fetchMovieDetailsOnly(media.tmdbId, lang).onSuccess { detail ->
                    val colDetail = detail.belongsToCollection?.let { col ->
                        repository.fetchCollectionDetails(col.id, lang).getOrNull()
                    }
                    val related = buildRelatedList(detail.recommendations?.results, detail.similar?.results, detail.id, "movie")
                    val movieRuntime = detail.runtime ?: 0
                    if (media.runtimeMinutes <= 0 && movieRuntime > 0) {
                        repository.upsertMedia(media.copy(runtimeMinutes = movieRuntime))
                    }
                    _libraryMediaEnrichedDetail.value = DiscoverMediaDetailState(
                        summary = placeholderSummary.copy(
                            title = detail.title ?: placeholderSummary.title,
                            posterPath = detail.posterPath ?: placeholderSummary.posterPath,
                            backdropPath = detail.backdropPath ?: placeholderSummary.backdropPath,
                            overview = detail.overview?.takeIf { it.isNotBlank() } ?: placeholderSummary.overview,
                            releaseDate = detail.releaseDate ?: placeholderSummary.releaseDate,
                            voteAverage = detail.voteAverage?.takeIf { it > 0.0 } ?: placeholderSummary.voteAverage
                        ),
                        isMovie = true,
                        isLoading = false,
                        movieDetail = detail,
                        collectionDetail = colDetail,
                        franchiseItems = colDetail?.sortedParts.orEmpty(),
                        cast = detail.credits?.cast?.sortedBy { it.order }?.take(20).orEmpty(),
                        relatedItems = related,
                        totalSeasons = 1,
                        totalEpisodes = 1,
                        runtimeMinutes = detail.runtime,
                        statusText = detail.status,
                        genres = detail.genres?.map { it.name }.orEmpty().ifEmpty { media.genreList }
                    )
                }.onFailure {
                    _libraryMediaEnrichedDetail.value = _libraryMediaEnrichedDetail.value?.copy(isLoading = false)
                }
            } else {
                repository.fetchTvDetailsOnly(media.tmdbId, lang).onSuccess { detail ->
                    val validSeasons = detail.seasons
                        ?.filter { it.episodeCount > 0 }
                        ?.sortedWith(compareBy<TmdbSeasonDto> { it.seasonNumber == 0 }.thenBy { it.seasonNumber })
                        .orEmpty()
                    val franchiseSpinOffs = buildSeriesFranchiseList(
                        detail.name ?: media.title, detail.id, detail.recommendations?.results, detail.similar?.results
                    )
                    val related = buildRelatedList(detail.recommendations?.results, detail.similar?.results, detail.id, "tv")
                    val epRuntime = detail.resolvedEpisodeRuntimeMinutes
                    val newTotalSeasons = (detail.numberOfSeasons ?: media.totalSeasons).coerceAtLeast(1)
                    val newTotalEpisodes = (detail.numberOfEpisodes ?: media.totalEpisodes).coerceAtLeast(1)
                    val nextEp = detail.nextEpisodeToAir

                    // Auto-backfill runtime, schedule, AND newly released seasons/episodes!
                    val updatedLocal = media.copy(
                        runtimeMinutes = if (media.runtimeMinutes <= 0 && epRuntime > 0) epRuntime else media.runtimeMinutes,
                        totalSeasons = maxOf(media.totalSeasons, newTotalSeasons),
                        totalEpisodes = maxOf(media.totalEpisodes, newTotalEpisodes),
                        seriesStatus = detail.status.orEmpty(),
                        nextEpisodeAirDate = nextEp?.airDate.orEmpty(),
                        nextEpisodeSeason = nextEp?.seasonNumber ?: 0,
                        nextEpisodeNumber = nextEp?.episodeNumber ?: 0,
                        nextEpisodeTitle = nextEp?.resolvedName.orEmpty(),
                        nextEpisodeStillPath = nextEp?.stillPath
                    )
                    if (updatedLocal != media) {
                        repository.upsertMedia(updatedLocal)
                    }

                    // Seed per-episode checklist once for legacy migrated or Completed series
                    val standardPairs = validSeasons.filter { it.seasonNumber > 0 }.map { it.seasonNumber to it.episodeCount }
                    if (standardPairs.isNotEmpty() && (updatedLocal.watchedEpisodes > 0 || updatedLocal.parsedUserStatus == UserStatus.COMPLETED)) {
                        repository.seedEpisodeChecklistFromLegacyCount(updatedLocal, standardPairs)
                    }

                    val targetSeason = initialSeason.coerceIn(1, validSeasons.filter { it.seasonNumber > 0 }.maxOfOrNull { it.seasonNumber } ?: 1)
                    _libraryMediaEnrichedDetail.value = DiscoverMediaDetailState(
                        summary = placeholderSummary.copy(
                            name = detail.name ?: placeholderSummary.name,
                            posterPath = detail.posterPath ?: placeholderSummary.posterPath,
                            backdropPath = detail.backdropPath ?: placeholderSummary.backdropPath,
                            overview = detail.overview?.takeIf { it.isNotBlank() } ?: placeholderSummary.overview,
                            firstAirDate = detail.firstAirDate ?: placeholderSummary.firstAirDate,
                            voteAverage = detail.voteAverage?.takeIf { it > 0.0 } ?: placeholderSummary.voteAverage
                        ),
                        isMovie = false,
                        isLoading = false,
                        tvDetail = detail,
                        franchiseItems = franchiseSpinOffs,
                        cast = detail.credits?.cast?.sortedBy { it.order }?.take(20).orEmpty(),
                        seasons = validSeasons,
                        selectedSeasonNumber = targetSeason,
                        relatedItems = related,
                        totalSeasons = newTotalSeasons,
                        totalEpisodes = newTotalEpisodes,
                        runtimeMinutes = epRuntime,
                        statusText = detail.status,
                        genres = detail.genres?.map { it.name }.orEmpty().ifEmpty { media.genreList }
                    )
                    loadSeasonEpisodes(media.tmdbId, targetSeason, isLibrary = true)
                }.onFailure {
                    _libraryMediaEnrichedDetail.value = _libraryMediaEnrichedDetail.value?.copy(isLoading = false)
                }
            }
        }
    }

    // --- Discover Full Media Detail ---

    fun openDiscoverMediaDetail(summary: TmdbMediaSummaryDto, clearBackStack: Boolean = false) {
        if (clearBackStack) {
            _overlayBackStack.value = emptyList()
        } else {
            val current = captureCurrentActiveOverlay()
            val isSame = current is OverlayNavEntry.DiscoverMedia && current.detailState.summary.mediaKey == summary.mediaKey
            if (current != null && !isSame) {
                pushCurrentOverlayIfAny()
            }
        }
        clearAllActiveOverlaySlots()
        loadDiscoverMediaDetailInternal(summary)
    }

    private fun loadDiscoverMediaDetailInternal(summary: TmdbMediaSummaryDto) {
        detailJob?.cancel()
        val isMovie = summary.isMovieCandidate
        _discoverMediaDetail.value = DiscoverMediaDetailState(
            summary = summary,
            isMovie = isMovie,
            isLoading = true,
            selectedSeasonNumber = 1,
            genres = summary.resolvedGenreNames
        )

        detailJob = viewModelScope.launch {
            val lang = settingsState.value.contentLanguage
            if (isMovie) {
                repository.fetchMovieDetailsOnly(summary.id, lang).fold(
                    onSuccess = { detail ->
                        val colDetail = detail.belongsToCollection?.let { col ->
                            repository.fetchCollectionDetails(col.id, lang).getOrNull()
                        }
                        val related = buildRelatedList(detail.recommendations?.results, detail.similar?.results, detail.id, "movie")
                        val updatedSummary = summary.copy(
                            mediaType = "movie",
                            title = detail.title ?: summary.title,
                            overview = detail.overview?.takeIf { it.isNotBlank() } ?: summary.overview,
                            posterPath = detail.posterPath ?: summary.posterPath,
                            backdropPath = detail.backdropPath ?: summary.backdropPath,
                            releaseDate = detail.releaseDate ?: summary.releaseDate,
                            voteAverage = detail.voteAverage?.takeIf { it > 0.0 } ?: summary.voteAverage
                        )
                        _discoverMediaDetail.value = DiscoverMediaDetailState(
                            summary = updatedSummary,
                            isMovie = true,
                            isLoading = false,
                            movieDetail = detail,
                            collectionDetail = colDetail,
                            franchiseItems = colDetail?.sortedParts.orEmpty(),
                            cast = detail.credits?.cast?.sortedBy { it.order }?.take(20).orEmpty(),
                            relatedItems = related,
                            totalSeasons = 1,
                            totalEpisodes = 1,
                            runtimeMinutes = detail.runtime,
                            statusText = detail.status,
                            genres = detail.genres?.map { it.name }.orEmpty().ifEmpty { summary.resolvedGenreNames }
                        )
                    },
                    onFailure = { err ->
                        _discoverMediaDetail.value = _discoverMediaDetail.value?.copy(
                            isLoading = false, errorMessage = err.localizedMessage ?: "Failed to load film details"
                        )
                    }
                )
            } else {
                repository.fetchTvDetailsOnly(summary.id, lang).fold(
                    onSuccess = { detail ->
                        val validSeasons = detail.seasons
                            ?.filter { it.episodeCount > 0 }
                            ?.sortedWith(compareBy<TmdbSeasonDto> { it.seasonNumber == 0 }.thenBy { it.seasonNumber })
                            .orEmpty()
                        val franchiseSpinOffs = buildSeriesFranchiseList(
                            detail.name ?: summary.resolvedTitle, detail.id, detail.recommendations?.results, detail.similar?.results
                        )
                        val related = buildRelatedList(detail.recommendations?.results, detail.similar?.results, detail.id, "tv")
                        val updatedSummary = summary.copy(
                            mediaType = "tv",
                            name = detail.name ?: summary.name,
                            overview = detail.overview?.takeIf { it.isNotBlank() } ?: summary.overview,
                            posterPath = detail.posterPath ?: summary.posterPath,
                            backdropPath = detail.backdropPath ?: summary.backdropPath,
                            firstAirDate = detail.firstAirDate ?: summary.firstAirDate,
                            voteAverage = detail.voteAverage?.takeIf { it > 0.0 } ?: summary.voteAverage
                        )
                        val defaultSeason = validSeasons.firstOrNull { it.seasonNumber > 0 }?.seasonNumber ?: 1
                        val existingTracked = allLibraryItems.value.find { it.mediaKey == updatedSummary.mediaKey }
                        if (existingTracked != null) {
                            val standardPairs = validSeasons.filter { it.seasonNumber > 0 }.map { it.seasonNumber to it.episodeCount }
                            if (standardPairs.isNotEmpty() && (existingTracked.watchedEpisodes > 0 || existingTracked.parsedUserStatus == UserStatus.COMPLETED)) {
                                repository.seedEpisodeChecklistFromLegacyCount(existingTracked, standardPairs)
                            }
                        }
                        _discoverMediaDetail.value = DiscoverMediaDetailState(
                            summary = updatedSummary,
                            isMovie = false,
                            isLoading = false,
                            tvDetail = detail,
                            franchiseItems = franchiseSpinOffs,
                            cast = detail.credits?.cast?.sortedBy { it.order }?.take(20).orEmpty(),
                            seasons = validSeasons,
                            selectedSeasonNumber = defaultSeason,
                            relatedItems = related,
                            totalSeasons = (detail.numberOfSeasons ?: 1).coerceAtLeast(1),
                            totalEpisodes = (detail.numberOfEpisodes ?: 12).coerceAtLeast(1),
                            runtimeMinutes = detail.resolvedEpisodeRuntimeMinutes,
                            statusText = detail.status,
                            genres = detail.genres?.map { it.name }.orEmpty().ifEmpty { summary.resolvedGenreNames }
                        )
                        loadSeasonEpisodes(summary.id, defaultSeason, isLibrary = false)
                    },
                    onFailure = { err ->
                        _discoverMediaDetail.value = _discoverMediaDetail.value?.copy(
                            isLoading = false, errorMessage = err.localizedMessage ?: "Failed to load series details"
                        )
                    }
                )
            }
        }
    }

    // --- Episode Checklist Actions ---

    fun toggleEpisodeWatched(media: MediaEntity, seasonNumber: Int, episodeNumber: Int, currentlyWatched: Boolean) {
        viewModelScope.launch {
            val prevStatus = media.parsedUserStatus
            val updated = repository.toggleEpisodeWatched(
                media = media,
                seasonNumber = seasonNumber,
                episodeNumber = episodeNumber,
                isCurrentlyWatched = currentlyWatched,
                autoCompleteOnMax = settingsState.value.autoCompleteOnMaxEpisodes
            )
            if (prevStatus != UserStatus.COMPLETED && updated.parsedUserStatus == UserStatus.COMPLETED && updated.userRating <= 0f) {
                _quickRateMediaKey.value = updated.mediaKey
            }
        }
    }

    fun markEpisodesUpTo(media: MediaEntity, detailState: DiscoverMediaDetailState?, targetSeason: Int, targetEpisode: Int) {
        viewModelScope.launch {
            val seasonPairs = detailState?.seasons
                ?.filter { it.seasonNumber > 0 && it.episodeCount > 0 }
                ?.map { it.seasonNumber to it.episodeCount }
                .orEmpty()
                .ifEmpty { listOf(targetSeason to maxOf(targetEpisode, media.totalEpisodes)) }
            val updated = repository.markEpisodesUpTo(
                media = media,
                seasonCounts = seasonPairs,
                targetSeason = targetSeason,
                targetEpisode = targetEpisode,
                autoCompleteOnMax = settingsState.value.autoCompleteOnMaxEpisodes
            )
            if (updated.parsedUserStatus == UserStatus.COMPLETED && updated.userRating <= 0f) {
                _quickRateMediaKey.value = updated.mediaKey
            }
        }
    }

    fun setSeasonAllWatched(media: MediaEntity, seasonNumber: Int, episodeCount: Int, markWatched: Boolean) {
        viewModelScope.launch {
            val updated = repository.setSeasonAllWatched(
                media = media,
                seasonNumber = seasonNumber,
                episodeCount = episodeCount,
                markWatched = markWatched,
                autoCompleteOnMax = settingsState.value.autoCompleteOnMaxEpisodes
            )
            if (updated.parsedUserStatus == UserStatus.COMPLETED && updated.userRating <= 0f) {
                _quickRateMediaKey.value = updated.mediaKey
            }
        }
    }

    fun toggleSeriesReminder(media: MediaEntity) {
        viewModelScope.launch {
            val updated = media.copy(reminderEnabled = !media.reminderEnabled, lastUpdated = System.currentTimeMillis())
            repository.upsertMedia(updated)
            val msg = if (updated.reminderEnabled) {
                "Reminders enabled for ${media.title}"
            } else {
                "Reminders muted for ${media.title}"
            }
            _discoverState.value = _discoverState.value.copy(bannerMessage = msg)
        }
    }

    // Track episode from Discover detail sheet (auto-saves series to library first if needed)
    fun toggleEpisodeFromDiscoverDetail(
        detailState: DiscoverMediaDetailState,
        seasonNumber: Int,
        episodeNumber: Int,
        currentlyWatched: Boolean
    ) {
        val existing = allLibraryItems.value.find { it.mediaKey == detailState.mediaKey }
        if (existing != null) {
            toggleEpisodeWatched(existing, seasonNumber, episodeNumber, currentlyWatched)
            return
        }
        viewModelScope.launch {
            val saved = repository.fetchAndSaveMediaFromTmdb(
                summary = detailState.summary,
                targetStatus = UserStatus.WATCHING,
                customCurrentSeason = seasonNumber,
                customWatchedEpisodes = 0,
                prefetchedTvDetail = detailState.tvDetail,
                language = settingsState.value.contentLanguage
            ).getOrNull() ?: return@launch
            repository.toggleEpisodeWatched(saved, seasonNumber, episodeNumber, isCurrentlyWatched = false)
            removeFromDiscoverIfHidden(saved.mediaKey)
        }
    }

    fun markEpisodesUpToFromDiscover(
        detailState: DiscoverMediaDetailState,
        targetSeason: Int,
        targetEpisode: Int
    ) {
        val existing = allLibraryItems.value.find { it.mediaKey == detailState.mediaKey }
        if (existing != null) {
            markEpisodesUpTo(existing, detailState, targetSeason, targetEpisode)
            return
        }
        viewModelScope.launch {
            val seasonPairs = detailState.seasons
                .filter { it.seasonNumber > 0 && it.episodeCount > 0 }
                .map { it.seasonNumber to it.episodeCount }
            val saved = repository.fetchAndSaveMediaFromTmdb(
                summary = detailState.summary,
                targetStatus = UserStatus.WATCHING,
                customCurrentSeason = targetSeason,
                customWatchedEpisodes = 0,
                prefetchedTvDetail = detailState.tvDetail,
                language = settingsState.value.contentLanguage
            ).getOrNull() ?: return@launch
            repository.markEpisodesUpTo(saved, seasonPairs, targetSeason, targetEpisode, settingsState.value.autoCompleteOnMaxEpisodes)
            removeFromDiscoverIfHidden(saved.mediaKey)
        }
    }

    private fun buildSeriesFranchiseList(
        selfTitle: String,
        selfId: Int,
        recommendations: List<TmdbMediaSummaryDto>?,
        similar: List<TmdbMediaSummaryDto>?
    ): List<TmdbMediaSummaryDto> {
        val rootKey = selfTitle.substringBefore(":").substringBefore("-").substringBefore("(").trim().lowercase(Locale.US)
        val words = rootKey.split(" ").filter { it.length >= 3 && it !in setOf("the", "and", "for", "with") }
        val prefixKey = words.take(2).joinToString(" ")
        if (prefixKey.length < 4) return emptyList()
        val hideDocs = _discoverState.value.hideDocsAndTalkShows
        return (recommendations.orEmpty() + similar.orEmpty())
            .filter { it.id != selfId && !it.posterPath.isNullOrBlank() }
            .filter { !hideDocs || !it.isDocOrTalkOrReality }
            .distinctBy { it.mediaKey }
            .filter { dto ->
                val c = dto.resolvedTitle.lowercase(Locale.US)
                c.contains(prefixKey) || (rootKey.length >= 4 && c.contains(rootKey))
            }
            .map { dto -> dto.copy(mediaType = dto.mediaType ?: "tv") }
            .sortedWith(compareBy<TmdbMediaSummaryDto> { it.resolvedDate.isBlank() }.thenBy { it.resolvedDate })
    }

    private fun buildRelatedList(
        recommendations: List<TmdbMediaSummaryDto>?,
        similar: List<TmdbMediaSummaryDto>?,
        selfId: Int,
        defaultMediaType: String
    ): List<TmdbMediaSummaryDto> {
        val trackedKeys = if (_discoverState.value.hideTrackedItems) {
            allLibraryItems.value.map { it.mediaKey }.toSet()
        } else emptySet()
        val hideDocs = _discoverState.value.hideDocsAndTalkShows
        val hideKids = _discoverState.value.hideKidsAndFamily
        val combined = (recommendations.orEmpty() + similar.orEmpty())
            .filter { it.id != selfId && !it.posterPath.isNullOrBlank() }
            .filter { !hideDocs || !it.isDocOrTalkOrReality }
            .filter { !hideKids || !it.isKidsOrFamily }
            .map { it.copy(mediaType = it.mediaType ?: defaultMediaType) }
            .distinctBy { it.mediaKey }
        val untrackedFirst = combined.filterNot { trackedKeys.contains(it.mediaKey) }
        return (untrackedFirst + combined.filter { trackedKeys.contains(it.mediaKey) }).take(18)
    }

    // --- Franchise Collection ---

    fun openFranchiseCollection(collectionId: Int, collectionName: String, recordHistory: Boolean = true) {
        if (recordHistory) {
            val current = captureCurrentActiveOverlay()
            val isSame = current is OverlayNavEntry.Franchise && current.franchiseState.collectionId == collectionId
            if (current != null && !isSame) pushCurrentOverlayIfAny()
        }
        clearAllActiveOverlaySlots()
        _franchiseDetailState.value = FranchiseDetailUiState(collectionId, collectionName, isLoading = true)
        franchiseJob = viewModelScope.launch {
            repository.fetchCollectionDetails(collectionId, settingsState.value.contentLanguage).fold(
                onSuccess = { detail ->
                    _franchiseDetailState.value = FranchiseDetailUiState(
                        collectionId = detail.id,
                        collectionName = detail.name ?: collectionName,
                        isLoading = false,
                        detail = detail,
                        parts = detail.sortedParts
                    )
                },
                onFailure = { err ->
                    _franchiseDetailState.value = _franchiseDetailState.value?.copy(
                        isLoading = false, errorMessage = err.localizedMessage ?: "Could not load franchise collection"
                    )
                }
            )
        }
    }

    // --- Person / Director / Crew Filmography ---

    fun openPersonFilmography(personId: Int, personName: String, recordHistory: Boolean = true) {
        val currentSort = _personDetailState.value?.sortOrder ?: FilmographySortOrder.LATEST_FIRST
        if (recordHistory) {
            val current = captureCurrentActiveOverlay()
            val isSame = current is OverlayNavEntry.Person && current.personState.personId == personId
            if (current != null && !isSame) pushCurrentOverlayIfAny()
        }
        clearAllActiveOverlaySlots()
        _personDetailState.value = PersonDetailUiState(personId, personName, isLoading = true, sortOrder = currentSort)
        personJob = viewModelScope.launch {
            repository.fetchPersonDetails(personId, settingsState.value.contentLanguage).fold(
                onSuccess = { populatePersonDetailState(it, personName, currentSort) },
                onFailure = { err ->
                    _personDetailState.value = _personDetailState.value?.copy(
                        isLoading = false, errorMessage = err.localizedMessage ?: "Could not load filmography"
                    )
                }
            )
        }
    }

    fun openPersonFilmographyByName(personName: String, recordHistory: Boolean = true) {
        val cleanName = personName.substringBefore("(").trim()
        val currentSort = _personDetailState.value?.sortOrder ?: FilmographySortOrder.LATEST_FIRST
        if (recordHistory) {
            val current = captureCurrentActiveOverlay()
            val isSame = current is OverlayNavEntry.Person && current.personState.personName.equals(cleanName, ignoreCase = true)
            if (current != null && !isSame) pushCurrentOverlayIfAny()
        }
        clearAllActiveOverlaySlots()
        _personDetailState.value = PersonDetailUiState(null, cleanName, isLoading = true, sortOrder = currentSort)
        personJob = viewModelScope.launch {
            repository.fetchPersonDetailsByName(cleanName, settingsState.value.contentLanguage).fold(
                onSuccess = { populatePersonDetailState(it, cleanName, currentSort) },
                onFailure = { err ->
                    _personDetailState.value = _personDetailState.value?.copy(
                        isLoading = false, errorMessage = err.localizedMessage ?: "Could not find filmography for $cleanName"
                    )
                }
            )
        }
    }

    fun updatePersonFilmographySort(sortOrder: FilmographySortOrder) {
        val current = _personDetailState.value ?: return
        val detail = current.detail
        if (detail != null) populatePersonDetailState(detail, current.personName, sortOrder)
        else _personDetailState.value = current.copy(sortOrder = sortOrder)
    }

    private fun populatePersonDetailState(
        detail: TmdbPersonDetailDto,
        fallbackName: String,
        sortOrder: FilmographySortOrder = FilmographySortOrder.LATEST_FIRST
    ) {
        val hideDocs = _discoverState.value.hideDocsAndTalkShows
        val castCredits = detail.combinedCredits?.cast.orEmpty()
            .filter { dto ->
                val type = dto.mediaType?.lowercase(Locale.US)
                (type == "movie" || type == "tv" || type == null) &&
                    dto.resolvedTitle.isNotBlank() &&
                    (!hideDocs || !dto.toMediaSummaryDto().isDocOrTalkOrReality)
            }
            .distinctBy { it.mediaKey }

        // FIXED: Also parse crew credits (Directing / Writing / Creator) so directors like Christopher Nolan show their full filmography!
        val crewCredits = detail.combinedCredits?.crew.orEmpty()
            .filter { dto ->
                val type = dto.mediaType?.lowercase(Locale.US)
                val isKeyRole = dto.department.equals("Directing", true) ||
                    dto.department.equals("Writing", true) ||
                    dto.job.equals("Director", true) ||
                    dto.job.equals("Creator", true) ||
                    dto.job.equals("Screenplay", true) ||
                    dto.job.equals("Executive Producer", true)
                (type == "movie" || type == "tv" || type == null) && isKeyRole
            }
            .map { it.toCreditItemDto() }
            .filter { dto -> dto.resolvedTitle.isNotBlank() && (!hideDocs || !dto.toMediaSummaryDto().isDocOrTalkOrReality) }
            .distinctBy { it.mediaKey }

        val combined = sortFilmographyCredits((crewCredits + castCredits).distinctBy { it.mediaKey }, sortOrder)
        val movies = combined.filter { it.toMediaSummaryDto().isMovieCandidate }
        val tvShows = combined.filter { !it.toMediaSummaryDto().isMovieCandidate }

        _personDetailState.value = PersonDetailUiState(
            personId = detail.id,
            personName = detail.name ?: fallbackName,
            isLoading = false,
            sortOrder = sortOrder,
            detail = detail,
            allCredits = combined,
            movieCredits = movies,
            tvCredits = tvShows,
            crewCredits = sortFilmographyCredits(crewCredits, sortOrder)
        )
    }

    private fun sortFilmographyCredits(credits: List<TmdbPersonCreditItemDto>, sortOrder: FilmographySortOrder) =
        when (sortOrder) {
            FilmographySortOrder.LATEST_FIRST -> credits.sortedWith(
                compareByDescending<TmdbPersonCreditItemDto> { it.resolvedDate.isNotBlank() }
                    .thenByDescending { it.resolvedDate }.thenByDescending { it.popularity ?: 0.0 }
            )
            FilmographySortOrder.OLDEST_FIRST -> credits.sortedWith(
                compareBy<TmdbPersonCreditItemDto> { it.resolvedDate.isBlank() }
                    .thenBy { it.resolvedDate }.thenByDescending { it.popularity ?: 0.0 }
            )
            FilmographySortOrder.MOST_POPULAR -> credits.sortedWith(
                compareByDescending<TmdbPersonCreditItemDto> { !it.posterPath.isNullOrBlank() }
                    .thenByDescending { it.popularity ?: 0.0 }.thenByDescending { it.voteAverage ?: 0.0 }
            )
        }

    // --- Quick Logging with Undo & Quick Rate ---

    fun incrementWatchedEpisode(media: MediaEntity) {
        if (media.isUnreleased) {
            _discoverState.value = _discoverState.value.copy(bannerMessage = "\"${media.title}\" has not been released yet.")
            return
        }
        val now = System.currentTimeMillis()
        val lastAt = lastQuickActionAtMs[media.mediaKey] ?: 0L
        if (now - lastAt < 350L) return
        lastQuickActionAtMs[media.mediaKey] = now

        if (_pinnedLibraryOrderKeys.value == null) {
            _pinnedLibraryOrderKeys.value = filteredLibraryItems.value.map { it.mediaKey }
        }
        viewModelScope.launch {
            val seasonPairs = _libraryMediaEnrichedDetail.value
                ?.takeIf { it.mediaKey == media.mediaKey }
                ?.seasons?.filter { it.seasonNumber > 0 && it.episodeCount > 0 }
                ?.map { it.seasonNumber to it.episodeCount }
            val snapshot = repository.incrementEpisode(media, settingsState.value.autoCompleteOnMaxEpisodes, seasonPairs)
            _undoSnackbarState.value = UndoSnackbarState(
                message = snapshot.description,
                onUndo = {
                    viewModelScope.launch {
                        repository.restoreSnapshot(snapshot.previousEntity, snapshot.addedEpisode)
                    }
                }
            )
            val updated = repository.getLocalMediaByKey(media.mediaKey)
            if (updated != null && media.parsedUserStatus != UserStatus.COMPLETED &&
                updated.parsedUserStatus == UserStatus.COMPLETED && updated.userRating <= 0f
            ) {
                _quickRateMediaKey.value = updated.mediaKey
            }
        }
    }

    fun markLocalMovieWatched(media: MediaEntity) {
        if (media.isUnreleased) {
            _discoverState.value = _discoverState.value.copy(bannerMessage = "\"${media.title}\" has not been released yet.")
            return
        }
        val now = System.currentTimeMillis()
        val lastAt = lastQuickActionAtMs[media.mediaKey] ?: 0L
        if (now - lastAt < 350L) return
        lastQuickActionAtMs[media.mediaKey] = now

        if (_pinnedLibraryOrderKeys.value == null) {
            _pinnedLibraryOrderKeys.value = filteredLibraryItems.value.map { it.mediaKey }
        }
        viewModelScope.launch {
            val prev = media
            val updated = repository.markMovieWatchedLocal(media)
            _undoSnackbarState.value = UndoSnackbarState(
                message = "Marked \"${media.title}\" as Completed",
                onUndo = {
                    viewModelScope.launch { repository.restoreSnapshot(prev, null) }
                }
            )
            if (updated.userRating <= 0f) {
                _quickRateMediaKey.value = updated.mediaKey
            }
        }
    }

    fun updateMediaNotesDebounced(media: MediaEntity, newNotes: String) {
        notesSaveJob?.cancel()
        notesSaveJob = viewModelScope.launch {
            delay(500L)
            val latest = repository.getLocalMediaByKey(media.mediaKey) ?: media
            repository.upsertMedia(latest.copy(userNotes = newNotes, lastUpdated = System.currentTimeMillis()))
        }
    }

    fun updateMediaDynamic(
        media: MediaEntity,
        newStatus: UserStatus = media.parsedUserStatus,
        newRating: Float = media.userRating,
        newCurrentSeason: Int = media.currentSeason,
        newWatchedEpisodes: Int = media.watchedEpisodes,
        newNotes: String = media.userNotes
    ) {
        viewModelScope.launch {
            val enriched = _libraryMediaEnrichedDetail.value?.takeIf { it.mediaKey == media.mediaKey }
            val isUnreleasedMedia = media.isUnreleased ||
                enriched?.movieDetail?.isUnreleased == true ||
                enriched?.tvDetail?.isUnreleased == true

            val safeStatus = if (isUnreleasedMedia && (newStatus == UserStatus.COMPLETED || newStatus == UserStatus.WATCHING)) {
                UserStatus.PLAN_TO_WATCH
            } else newStatus

            val maxReleasedSeasons = if (isUnreleasedMedia) 1 else {
                (enriched?.tvDetail?.maxReleasedSeasonNumber?.takeIf { it > 0 } ?: media.totalSeasons).coerceAtLeast(1)
            }
            val clampedSeasons = newCurrentSeason.coerceIn(1, maxReleasedSeasons)
            val maxAllowedEp = when {
                isUnreleasedMedia -> 0
                media.isMovie -> 1
                enriched?.tvDetail != null && enriched.tvDetail.maxReleasedEpisodes > 0 -> enriched.tvDetail.maxReleasedEpisodes
                media.totalEpisodes > 0 -> media.totalEpisodes
                else -> Int.MAX_VALUE
            }
            val clampedEpisodes = newWatchedEpisodes.coerceIn(0, maxAllowedEp)
            val roundedRating = ((newRating * 2f).roundToInt() / 2f).coerceIn(0f, 10f)
            val seasonPairs = enriched?.seasons?.filter { it.seasonNumber > 0 && it.episodeCount > 0 }
                ?.map { it.seasonNumber to it.episodeCount }

            val latest = repository.getLocalMediaByKey(media.mediaKey) ?: media
            val prevStatus = latest.parsedUserStatus
            repository.syncEpisodeCountFromLegacyUpdate(
                media = latest,
                newStatus = safeStatus,
                newSeason = clampedSeasons,
                newWatchedEpisodes = clampedEpisodes,
                newRating = roundedRating,
                newNotes = newNotes,
                seasonCounts = if (clampedEpisodes != latest.watchedEpisodes) seasonPairs else null
            )
            if (prevStatus != UserStatus.COMPLETED && safeStatus == UserStatus.COMPLETED && roundedRating <= 0f) {
                _quickRateMediaKey.value = latest.mediaKey
            }
        }
    }

    fun deleteMedia(media: MediaEntity) {
        viewModelScope.launch {
            if (_selectedMediaKey.value == media.mediaKey) closeMediaDetail()
            repository.deleteMedia(media)
        }
    }

    // --- Discover, For You Filters, Not Interested & Gemini AI Picks ---

    fun selectDiscoverCategory(category: DiscoverCategory) {
        if (_discoverState.value.selectedCategory == category &&
            _discoverState.value.query.isBlank() &&
            (_discoverState.value.items.isNotEmpty() || category == DiscoverCategory.AI_PICKS)
        ) {
            return
        }
        _discoverState.value = _discoverState.value.copy(
            query = "", selectedCategory = category, currentPage = 1, errorMessage = null
        )
        if (category == DiscoverCategory.AI_PICKS) {
            val s = settingsState.value
            if (_aiPicksState.value.items.isEmpty() && s.hasGeminiKey && !_aiPicksState.value.isLoading) {
                generateGeminiPicks(_aiPicksState.value.moodPrompt, forceRefresh = false)
            }
        } else {
            loadDiscoverCategory(category, resetPage = true)
        }
    }

    fun selectForYouFilter(filter: ForYouFilter) {
        if (_discoverState.value.forYouFilter == filter) return
        _discoverState.value = _discoverState.value.copy(forYouFilter = filter, currentPage = 1, errorMessage = null)
        if (_discoverState.value.selectedCategory == DiscoverCategory.FOR_YOU) {
            loadDiscoverCategory(DiscoverCategory.FOR_YOU, resetPage = true)
        }
    }

    fun selectDiscoverSort(sortOption: DiscoverSortOption) {
        if (_discoverState.value.selectedSort == sortOption) return
        _discoverState.value = _discoverState.value.copy(selectedSort = sortOption, currentPage = 1, errorMessage = null)
        loadDiscoverCategory(_discoverState.value.selectedCategory, resetPage = true)
    }

    fun toggleHideTrackedInDiscover() {
        val next = !_discoverState.value.hideTrackedItems
        _discoverState.value = _discoverState.value.copy(hideTrackedItems = next, currentPage = 1, errorMessage = null)
        if (_discoverState.value.query.isBlank() && _discoverState.value.selectedCategory != DiscoverCategory.AI_PICKS) {
            loadDiscoverCategory(_discoverState.value.selectedCategory, resetPage = true)
        }
    }

    fun toggleHideDocsAndTalkShows() = updateHideDocsAndTalkShows(!_discoverState.value.hideDocsAndTalkShows)
    fun toggleHideKidsAndFamily() = updateHideKidsAndFamily(!_discoverState.value.hideKidsAndFamily)

    fun dismissRecommendation(summary: TmdbMediaSummaryDto) {
        viewModelScope.launch {
            repository.dismissRecommendation(summary)
            _discoverState.value = _discoverState.value.copy(
                items = _discoverState.value.items.filterNot { it.mediaKey == summary.mediaKey }
            )
            _aiPicksState.value = _aiPicksState.value.copy(
                items = _aiPicksState.value.items.filterNot { it.mediaKey == summary.mediaKey }
            )
            _undoSnackbarState.value = UndoSnackbarState(
                message = "Hidden \"${summary.resolvedTitle}\" from recommendations",
                onUndo = {
                    viewModelScope.launch {
                        repository.restoreDismissedRecommendation(summary.mediaKey)
                        if (_discoverState.value.selectedCategory == DiscoverCategory.FOR_YOU) {
                            loadDiscoverCategory(DiscoverCategory.FOR_YOU, resetPage = true)
                        }
                    }
                }
            )
        }
    }

    fun updateAiMoodPrompt(prompt: String) {
        _aiPicksState.value = _aiPicksState.value.copy(moodPrompt = prompt)
    }

    fun generateGeminiPicks(moodPrompt: String = _aiPicksState.value.moodPrompt, forceRefresh: Boolean = true) {
        val s = settingsState.value
        if (!s.hasGeminiKey) {
            _aiPicksState.value = _aiPicksState.value.copy(
                moodPrompt = moodPrompt,
                isLoading = false,
                errorMessage = "Add your Google AI Studio Gemini API Key in Settings to unlock AI Picks."
            )
            return
        }
        val itemsSnapshot = allLibraryItems.value
        val cacheKey = "${computeLibrarySignature(itemsSnapshot)}|${moodPrompt.trim().lowercase(Locale.US)}|${s.geminiModel}"
        if (!forceRefresh && _aiPicksState.value.cacheKey == cacheKey && _aiPicksState.value.items.isNotEmpty()) {
            return
        }

        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            _aiPicksState.value = _aiPicksState.value.copy(
                moodPrompt = moodPrompt,
                isLoading = true,
                errorMessage = null,
                activeModelUsed = s.geminiModel
            )
            val dismissed = repository.getAllDismissedSnapshot()
            val result = repository.fetchGeminiRecommendations(
                apiKey = s.effectiveGeminiApiKey,
                model = s.geminiModel,
                moodPrompt = moodPrompt,
                libraryItems = itemsSnapshot,
                dismissedItems = dismissed,
                language = s.contentLanguage
            )
            result.fold(
                onSuccess = { res ->
                    _aiPicksState.value = _aiPicksState.value.copy(
                        isLoading = false,
                        items = res.items,
                        tasteSummary = res.patternSummary,
                        errorMessage = if (res.items.isEmpty()) "No new matching titles found — try another mood." else null,
                        activeModelUsed = s.geminiModel,
                        cacheKey = cacheKey
                    )
                },
                onFailure = { err ->
                    _aiPicksState.value = _aiPicksState.value.copy(
                        isLoading = false,
                        errorMessage = err.localizedMessage ?: "Gemini request failed."
                    )
                }
            )
        }
    }

    fun shuffleForYouRecommendations() {
        val nextNonce = _discoverState.value.shuffleNonce + 1
        _discoverState.value = _discoverState.value.copy(
            selectedCategory = DiscoverCategory.FOR_YOU, query = "",
            shuffleNonce = nextNonce, currentPage = 1, errorMessage = null
        )
        loadDiscoverCategory(DiscoverCategory.FOR_YOU, resetPage = true, shuffleNonce = nextNonce)
    }

    fun refreshActiveDiscoverFeed() {
        val cur = _discoverState.value
        if (cur.selectedCategory == DiscoverCategory.AI_PICKS) {
            generateGeminiPicks(_aiPicksState.value.moodPrompt, forceRefresh = true)
        } else {
            loadDiscoverCategory(cur.selectedCategory, resetPage = true)
        }
    }

    fun loadNextDiscoverPage() {
        val state = _discoverState.value
        if (!state.canLoadMore) return
        loadDiscoverCategory(state.selectedCategory, resetPage = false, targetPage = state.currentPage + 1, shuffleNonce = state.shuffleNonce)
    }

    private fun loadDiscoverCategory(
        category: DiscoverCategory,
        resetPage: Boolean,
        targetPage: Int = 1,
        shuffleNonce: Int = _discoverState.value.shuffleNonce
    ) {
        if (category == DiscoverCategory.AI_PICKS) return
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _discoverState.value = if (resetPage) {
                _discoverState.value.copy(
                    selectedCategory = category, isLoading = true, isLoadingMore = false,
                    currentPage = 1, errorMessage = null
                )
            } else {
                _discoverState.value.copy(isLoadingMore = true, errorMessage = null)
            }
            val s = settingsState.value
            val currentLibrary = repository.allTrackedMedia.first()
            val dismissedKeys = repository.getAllDismissedSnapshot().map { it.mediaKey }.toSet()
            val result = repository.fetchCategoryPage(
                category = category,
                sortOption = _discoverState.value.selectedSort,
                page = targetPage,
                libraryItems = currentLibrary,
                dismissedKeys = dismissedKeys,
                forYouFilter = _discoverState.value.forYouFilter,
                hideTrackedItems = _discoverState.value.hideTrackedItems,
                hideDocsAndTalkShows = _discoverState.value.hideDocsAndTalkShows,
                hideKidsAndFamily = _discoverState.value.hideKidsAndFamily,
                shuffleNonce = shuffleNonce,
                language = s.contentLanguage,
                includeAdult = s.includeAdult
            )
            result.fold(
                onSuccess = { pageRes ->
                    val merged = if (resetPage) pageRes.items.distinctBy { it.mediaKey }
                    else (_discoverState.value.items + pageRes.items).distinctBy { it.mediaKey }
                    _discoverState.value = _discoverState.value.copy(
                        isLoading = false, isLoadingMore = false, items = merged,
                        patternSummary = pageRes.patternSummary ?: _discoverState.value.patternSummary,
                        currentPage = pageRes.page, totalPages = pageRes.totalPages, errorMessage = null
                    )
                },
                onFailure = { err ->
                    _discoverState.value = _discoverState.value.copy(
                        isLoading = false, isLoadingMore = false,
                        errorMessage = err.localizedMessage ?: "Unable to reach TMDB."
                    )
                }
            )
        }
    }

    // --- 1-Click Mark Watched & Series Options ---

    fun markMovieWatchedOneClick(summary: TmdbMediaSummaryDto) {
        if (summary.isUnreleased) {
            addMediaFromTmdb(summary, UserStatus.PLAN_TO_WATCH)
            return
        }
        val key = summary.mediaKey
        if (_discoverState.value.addingKeys.contains(key)) return
        viewModelScope.launch {
            _discoverState.value = _discoverState.value.copy(addingKeys = _discoverState.value.addingKeys + key)
            val result = repository.fetchAndSaveMediaFromTmdb(
                summary = summary, targetStatus = UserStatus.COMPLETED,
                customCurrentSeason = 1, customWatchedEpisodes = 1,
                language = settingsState.value.contentLanguage
            )
            result.fold(
                onSuccess = { entity ->
                    _discoverState.value = _discoverState.value.copy(
                        addingKeys = _discoverState.value.addingKeys - key,
                        bannerMessage = if (entity.isUnreleased) "\"${entity.title}\" is unreleased — added to Watchlist."
                        else "Marked \"${entity.title}\" Completed."
                    )
                    removeFromDiscoverIfHidden(key)
                    if (!entity.isUnreleased && entity.userRating <= 0f) _quickRateMediaKey.value = entity.mediaKey
                },
                onFailure = { err ->
                    _discoverState.value = _discoverState.value.copy(
                        addingKeys = _discoverState.value.addingKeys - key,
                        errorMessage = err.localizedMessage ?: "Could not save title."
                    )
                }
            )
        }
    }

    fun openSeriesWatchedPrompt(summary: TmdbMediaSummaryDto, prefetchedTvDetail: TmdbTvDetailDto? = null) {
        if (summary.isUnreleased || prefetchedTvDetail?.isUnreleased == true) {
            addMediaFromTmdb(summary, UserStatus.PLAN_TO_WATCH)
            return
        }
        val existing = allLibraryItems.value.find { it.mediaKey == summary.mediaKey }
        val isMovie = summary.isMovieCandidate
        _seriesWatchedPrompt.value = SeriesWatchedPromptState(
            summary = summary, isLoadingDetails = !isMovie && prefetchedTvDetail == null,
            isMovie = isMovie, tvDetail = prefetchedTvDetail,
            totalSeasons = if (isMovie) 1 else (prefetchedTvDetail?.numberOfSeasons ?: existing?.totalSeasons ?: 1).coerceAtLeast(1),
            totalEpisodes = if (isMovie) 1 else (prefetchedTvDetail?.numberOfEpisodes ?: existing?.totalEpisodes ?: 12).coerceAtLeast(1),
            existingEntity = existing
        )
        if (!isMovie && prefetchedTvDetail == null) {
            viewModelScope.launch {
                repository.fetchTvDetailsOnly(summary.id, settingsState.value.contentLanguage).fold(
                    onSuccess = { detail ->
                        val cur = _seriesWatchedPrompt.value
                        if (cur != null && cur.summary.mediaKey == summary.mediaKey) {
                            _seriesWatchedPrompt.value = cur.copy(
                                isLoadingDetails = false, tvDetail = detail,
                                totalSeasons = (detail.numberOfSeasons ?: 1).coerceAtLeast(1),
                                totalEpisodes = (detail.numberOfEpisodes ?: 12).coerceAtLeast(1)
                            )
                        }
                    },
                    onFailure = {
                        val cur = _seriesWatchedPrompt.value
                        if (cur != null && cur.summary.mediaKey == summary.mediaKey) {
                            _seriesWatchedPrompt.value = cur.copy(isLoadingDetails = false)
                        }
                    }
                )
            }
        }
    }

    fun dismissSeriesWatchedPrompt() {
        _seriesWatchedPrompt.value = null
    }

    fun confirmSeriesWatchedSelection(
        promptState: SeriesWatchedPromptState,
        chosenStatus: UserStatus,
        chosenSeason: Int,
        chosenEpisodes: Int,
        chosenRating: Float
    ) {
        val summary = promptState.summary
        val key = summary.mediaKey
        _seriesWatchedPrompt.value = null
        if (_discoverState.value.addingKeys.contains(key)) return
        val isUnreleased = summary.isUnreleased || promptState.tvDetail?.isUnreleased == true
        val safeStatus = if (isUnreleased) UserStatus.PLAN_TO_WATCH else chosenStatus
        val maxReleasedEp = promptState.tvDetail?.maxReleasedEpisodes?.takeIf { it > 0 } ?: promptState.totalEpisodes
        val safeEpisodes = if (isUnreleased) 0 else chosenEpisodes.coerceIn(0, maxReleasedEp)
        val maxReleasedSeasons = promptState.tvDetail?.maxReleasedSeasonNumber?.takeIf { it > 0 } ?: promptState.totalSeasons
        val safeSeason = if (isUnreleased) 1 else chosenSeason.coerceIn(1, maxReleasedSeasons.coerceAtLeast(1))
        viewModelScope.launch {
            _discoverState.value = _discoverState.value.copy(addingKeys = _discoverState.value.addingKeys + key)
            repository.fetchAndSaveMediaFromTmdb(
                summary = summary, targetStatus = safeStatus,
                customCurrentSeason = safeSeason, customWatchedEpisodes = safeEpisodes,
                customRating = if (chosenRating > 0f) chosenRating else null,
                prefetchedTvDetail = promptState.tvDetail, language = settingsState.value.contentLanguage
            ).fold(
                onSuccess = { entity ->
                    _discoverState.value = _discoverState.value.copy(
                        addingKeys = _discoverState.value.addingKeys - key,
                        bannerMessage = "Saved \"${entity.title}\" (${entity.watchedEpisodes}/${entity.totalEpisodes} Ep)"
                    )
                    removeFromDiscoverIfHidden(key)
                    if (entity.parsedUserStatus == UserStatus.COMPLETED && entity.userRating <= 0f) {
                        _quickRateMediaKey.value = entity.mediaKey
                    }
                },
                onFailure = { err ->
                    _discoverState.value = _discoverState.value.copy(
                        addingKeys = _discoverState.value.addingKeys - key,
                        errorMessage = err.localizedMessage ?: "Failed to save title."
                    )
                }
            )
        }
    }

    fun addMediaFromTmdb(summary: TmdbMediaSummaryDto, initialStatus: UserStatus? = null, openDetailsAfterAdd: Boolean = false) {
        val key = summary.mediaKey
        if (_discoverState.value.addingKeys.contains(key)) return
        val resolvedStatus = initialStatus ?: settingsState.value.defaultAddStatus
        viewModelScope.launch {
            _discoverState.value = _discoverState.value.copy(addingKeys = _discoverState.value.addingKeys + key)
            repository.fetchAndSaveMediaFromTmdb(
                summary = summary, targetStatus = resolvedStatus, language = settingsState.value.contentLanguage
            ).fold(
                onSuccess = { entity ->
                    _discoverState.value = _discoverState.value.copy(
                        addingKeys = _discoverState.value.addingKeys - key,
                        bannerMessage = "Added \"${entity.title}\" to ${entity.parsedUserStatus.displayName}"
                    )
                    removeFromDiscoverIfHidden(key)
                    if (openDetailsAfterAdd) openMediaDetail(entity)
                },
                onFailure = { err ->
                    _discoverState.value = _discoverState.value.copy(
                        addingKeys = _discoverState.value.addingKeys - key,
                        errorMessage = err.localizedMessage ?: "Could not add title."
                    )
                }
            )
        }
    }

    private fun removeFromDiscoverIfHidden(mediaKey: String) {
        val state = _discoverState.value
        if (state.hideTrackedItems && state.query.isBlank()) {
            _discoverState.value = state.copy(items = state.items.filterNot { it.mediaKey == mediaKey })
        }
        _aiPicksState.value = _aiPicksState.value.copy(items = _aiPicksState.value.items.filterNot { it.mediaKey == mediaKey })
    }

    fun dismissBannerMessage() {
        _discoverState.value = _discoverState.value.copy(bannerMessage = null)
    }

    // =========================================================================
    // Google Docs Live Sync (Mutex-Guarded)
    // =========================================================================

    fun onGoogleIdentityAuthorized(accessToken: String, fallbackEmail: String = "", fallbackName: String = "", fallbackPhotoUrl: String = "") {
        viewModelScope.launch {
            _cloudSyncState.value = _cloudSyncState.value.copy(
                isAuthenticating = true, isError = false, pendingConsentIntent = null,
                statusMessage = "Linking Google account…"
            )
            val profile = googleDocsSyncService.fetchDriveUserProfile(accessToken).getOrNull()
            val resolvedEmail = profile?.emailAddress?.ifBlank { fallbackEmail } ?: fallbackEmail.ifBlank { "Google Account Connected" }
            val resolvedName = profile?.displayName?.ifBlank { fallbackName } ?: fallbackName.ifBlank { resolvedEmail.substringBefore("@") }
            val resolvedPhoto = profile?.photoLink?.ifBlank { fallbackPhotoUrl } ?: fallbackPhotoUrl
            settingsRepository.updateSettings {
                it.copy(googleUserEmail = resolvedEmail, googleUserName = resolvedName, googleUserPhotoUrl = resolvedPhoto, googleAccessToken = accessToken)
            }
            _cloudSyncState.value = _cloudSyncState.value.copy(
                isAuthenticating = false, isError = false, show403Helper = false,
                statusMessage = "Signed in as $resolvedEmail"
            )
            val local = repository.getAllMediaSnapshot()
            val s = settingsState.value
            if (local.isEmpty()) {
                if (s.syncedGoogleDocId.isNotBlank()) pullRestoreFromLinkedGoogleDoc()
                else autoDiscoverAndRestoreFromGoogleDocs()
            } else if (s.autoSyncGoogleDocs && s.isGoogleDocLinked) {
                pushToGoogleDocsNow()
            }
        }
    }

    fun onGoogleSignInAccountResult(account: GoogleSignInAccount) {
        viewModelScope.launch {
            _cloudSyncState.value = _cloudSyncState.value.copy(isAuthenticating = true, isError = false, pendingConsentIntent = null, statusMessage = "Requesting OAuth2 token…")
            when (val res = googleDocsSyncService.fetchTokenFromSignedInAccount(account)) {
                is TokenResolutionResult.Success -> onGoogleIdentityAuthorized(res.accessToken, res.email, res.displayName, res.photoUrl)
                is TokenResolutionResult.NeedsConsentIntent -> _cloudSyncState.value = _cloudSyncState.value.copy(isAuthenticating = false, pendingConsentIntent = res.consentIntent, statusMessage = "Permission required for ${res.accountEmail}")
                is TokenResolutionResult.Error -> _cloudSyncState.value = _cloudSyncState.value.copy(isAuthenticating = false, isError = true, show403Helper = res.is403TestingMode, statusMessage = res.message)
            }
        }
    }

    fun onConsentIntentCompleted(accountEmail: String?) {
        _cloudSyncState.value = _cloudSyncState.value.copy(pendingConsentIntent = null)
        viewModelScope.launch {
            _cloudSyncState.value = _cloudSyncState.value.copy(isAuthenticating = true, isError = false, statusMessage = "Verifying Google Docs token…")
            when (val res = googleDocsSyncService.fetchTokenWithGoogleAuthUtil(null, accountEmail ?: settingsState.value.googleUserEmail)) {
                is TokenResolutionResult.Success -> onGoogleIdentityAuthorized(res.accessToken, res.email, res.displayName, res.photoUrl)
                is TokenResolutionResult.NeedsConsentIntent -> _cloudSyncState.value = _cloudSyncState.value.copy(isAuthenticating = false, pendingConsentIntent = res.consentIntent)
                is TokenResolutionResult.Error -> _cloudSyncState.value = _cloudSyncState.value.copy(isAuthenticating = false, isError = true, show403Helper = res.is403TestingMode, statusMessage = res.message)
            }
        }
    }

    fun onGoogleAuthError(errorMessage: String, is403TestingMode: Boolean = false) {
        _cloudSyncState.value = _cloudSyncState.value.copy(
            isSyncing = false, isRestoring = false, isAuthenticating = false, isError = true,
            show403Helper = is403TestingMode || _cloudSyncState.value.show403Helper, statusMessage = errorMessage
        )
    }

    fun toggle403Helper() {
        _cloudSyncState.value = _cloudSyncState.value.copy(show403Helper = !_cloudSyncState.value.show403Helper)
    }

    fun disconnectGoogleAccount() {
        runCatching { googleDocsSyncService.getGoogleSignInClient().signOut() }
        settingsRepository.updateSettings {
            it.copy(googleUserEmail = "", googleUserName = "", googleUserPhotoUrl = "", googleAccessToken = "", syncedGoogleDocId = "", syncedGoogleDocTitle = "", hasPendingCloudSync = false)
        }
        _cloudSyncState.value = CloudSyncUiState(statusMessage = "Disconnected Google Account & unlinked Google Doc.")
    }

    private suspend fun resolveValidAccessToken(forceRefresh: Boolean = false): String? {
        val current = settingsState.value
        if (!forceRefresh && current.googleAccessToken.isNotBlank()) return current.googleAccessToken
        val refreshed = if (forceRefresh) {
            googleDocsSyncService.invalidateAndRefreshToken(current.googleAccessToken, current.googleUserEmail, current.googleUserName, current.googleUserPhotoUrl)
        } else {
            googleDocsSyncService.fetchTokenWithGoogleAuthUtil(null, current.googleUserEmail, current.googleUserName, current.googleUserPhotoUrl)
        }
        return when (refreshed) {
            is TokenResolutionResult.Success -> {
                settingsRepository.updateSettings {
                    it.copy(
                        googleAccessToken = refreshed.accessToken,
                        googleUserEmail = refreshed.email.ifBlank { it.googleUserEmail },
                        googleUserName = refreshed.displayName.ifBlank { it.googleUserName },
                        googleUserPhotoUrl = refreshed.photoUrl.ifBlank { it.googleUserPhotoUrl }
                    )
                }
                refreshed.accessToken
            }
            is TokenResolutionResult.NeedsConsentIntent -> {
                _cloudSyncState.value = _cloudSyncState.value.copy(pendingConsentIntent = refreshed.consentIntent)
                null
            }
            is TokenResolutionResult.Error -> {
                if (forceRefresh) settingsRepository.updateSettings { it.copy(googleAccessToken = "") }
                null
            }
        }
    }

    fun triggerOneTapSyncOrRefresh() {
        val s = settingsState.value
        if (!s.isGoogleSignedIn) {
            openSettings()
            return
        }
        viewModelScope.launch {
            val local = repository.getAllMediaSnapshot()
            if (local.isEmpty() && s.isGoogleDocLinked) {
                pullRestoreFromLinkedGoogleDoc()
            } else {
                executePushToGoogleDocsLocked(
                    forceTokenRefresh = _cloudSyncState.value.isError || s.hasPendingCloudSync,
                    reason = null
                )
            }
        }
    }

    fun pushToGoogleDocsNow(forceTokenRefresh: Boolean = false, allowEmptyOverwrite: Boolean = false) {
        viewModelScope.launch {
            executePushToGoogleDocsLocked(
                forceTokenRefresh = forceTokenRefresh,
                reason = null,
                allowEmptyOverwrite = allowEmptyOverwrite
            )
        }
    }

    private suspend fun executeBackgroundGoogleDocsSync(items: List<MediaEntity>, reason: String) {
        executePushToGoogleDocsLocked(
            forceTokenRefresh = false,
            reason = reason,
            overrideItems = items,
            allowEmptyOverwrite = false
        )
    }

    private suspend fun executePushToGoogleDocsLocked(
        forceTokenRefresh: Boolean,
        reason: String?,
        overrideItems: List<MediaEntity>? = null,
        allowEmptyOverwrite: Boolean = false
    ) {
        cloudSyncMutex.withLock {
            val items = overrideItems ?: repository.getAllMediaSnapshot()
            if (items.isEmpty() && !allowEmptyOverwrite) {
                settingsRepository.updateSettings { it.copy(hasPendingCloudSync = false) }
                _cloudSyncState.value = _cloudSyncState.value.copy(
                    isSyncing = false,
                    isError = true,
                    statusMessage = "Safety guard: Blocked pushing 0 titles to protect your Google Doc. Tap 'Auto Restore' or 'Pull / Restore' instead."
                )
                return
            }

            if (!isNetworkConnected()) {
                settingsRepository.updateSettings { it.copy(hasPendingCloudSync = true) }
                _cloudSyncState.value = _cloudSyncState.value.copy(
                    isSyncing = false, isError = true,
                    statusMessage = "Offline — queued changes for automatic sync."
                )
                return
            }
            _cloudSyncState.value = _cloudSyncState.value.copy(
                isSyncing = true, isRestoring = false, isError = false,
                statusMessage = reason ?: "Syncing library to Google Docs…"
            )
            var token = resolveValidAccessToken(forceRefresh = forceTokenRefresh)
            if (token.isNullOrBlank() && !forceTokenRefresh) token = resolveValidAccessToken(forceRefresh = true)
            if (token.isNullOrBlank()) {
                settingsRepository.updateSettings { it.copy(hasPendingCloudSync = true) }
                _cloudSyncState.value = _cloudSyncState.value.copy(
                    isSyncing = false, isError = true,
                    statusMessage = "Could not refresh Google token. Tap 'Sign In' in Settings."
                )
                return
            }

            val episodes = repository.getAllWatchedEpisodesSnapshot()
            val dismissed = repository.getAllDismissedSnapshot()
            val s = settingsState.value

            var result = googleDocsSyncService.syncToGoogleDoc(token, items, s, s.syncedGoogleDocId, episodes, dismissed)
            val firstErr = result.exceptionOrNull()
            if (firstErr != null && googleDocsSyncService.isAuthOrTokenExpiredError(firstErr)) {
                val refreshed = resolveValidAccessToken(forceRefresh = true)
                if (!refreshed.isNullOrBlank()) {
                    result = googleDocsSyncService.syncToGoogleDoc(refreshed, items, settingsState.value, settingsState.value.syncedGoogleDocId, episodes, dismissed)
                }
            }

            result.fold(
                onSuccess = { syncRes ->
                    lastSyncedSignature = computeLibrarySignature(items)
                    settingsRepository.updateSettings {
                        it.copy(
                            syncedGoogleDocId = syncRes.documentId,
                            syncedGoogleDocTitle = syncRes.title,
                            hasPendingCloudSync = false,
                            lastCloudSyncTime = syncRes.syncedAtEpochMs
                        )
                    }
                    _cloudSyncState.value = _cloudSyncState.value.copy(
                        isSyncing = false, isError = false,
                        statusMessage = "Synced ${syncRes.syncedRecordCount} titles to \"${syncRes.title}\"."
                    )
                },
                onFailure = { err ->
                    val errMsg = err.localizedMessage ?: "Network error"
                    settingsRepository.updateSettings { it.copy(hasPendingCloudSync = true) }
                    _cloudSyncState.value = _cloudSyncState.value.copy(
                        isSyncing = false, isError = true,
                        show403Helper = errMsg.contains("403") || _cloudSyncState.value.show403Helper,
                        statusMessage = "Google Docs sync failed: $errMsg"
                    )
                }
            )
        }
    }

    fun pullRestoreFromLinkedGoogleDoc() {
        val docId = settingsState.value.syncedGoogleDocId
        if (docId.isBlank()) {
            autoDiscoverAndRestoreFromGoogleDocs()
            return
        }
        viewModelScope.launch {
            cloudSyncMutex.withLock {
                _cloudSyncState.value = _cloudSyncState.value.copy(isRestoring = true, isSyncing = false, isError = false, statusMessage = "Pulling backup from Google Doc…")
                var token = resolveValidAccessToken(false)
                if (token.isNullOrBlank()) token = resolveValidAccessToken(true)
                if (token.isNullOrBlank()) {
                    _cloudSyncState.value = _cloudSyncState.value.copy(isRestoring = false, isError = true, statusMessage = "Sign in with Google first.")
                    return@withLock
                }
                var result = googleDocsSyncService.restoreFromGoogleDoc(token, docId)
                val firstErr = result.exceptionOrNull()
                if (firstErr != null && googleDocsSyncService.isAuthOrTokenExpiredError(firstErr)) {
                    resolveValidAccessToken(true)?.let { result = googleDocsSyncService.restoreFromGoogleDoc(it, docId) }
                }
                result.fold(
                    onSuccess = { applyRestoreResultAtomically(it) },
                    onFailure = { err ->
                        val msg = err.localizedMessage ?: "Failed to read Google Doc"
                        _cloudSyncState.value = _cloudSyncState.value.copy(isRestoring = false, isError = true, show403Helper = msg.contains("403"), statusMessage = "Restore failed: $msg")
                    }
                )
            }
        }
    }

    fun autoDiscoverAndRestoreFromGoogleDocs() {
        viewModelScope.launch {
            cloudSyncMutex.withLock {
                _cloudSyncState.value = _cloudSyncState.value.copy(isRestoring = true, isSyncing = false, isError = false, statusMessage = "Scanning Google Drive for backup…")
                var token = resolveValidAccessToken(false)
                if (token.isNullOrBlank()) token = resolveValidAccessToken(true)
                if (token.isNullOrBlank()) {
                    _cloudSyncState.value = _cloudSyncState.value.copy(isRestoring = false, isError = true, statusMessage = "Sign in with Google first.")
                    return@withLock
                }
                var result = googleDocsSyncService.autoDiscoverAndRestoreFromDrive(token)
                val firstErr = result.exceptionOrNull()
                if (firstErr != null && googleDocsSyncService.isAuthOrTokenExpiredError(firstErr)) {
                    resolveValidAccessToken(true)?.let { result = googleDocsSyncService.autoDiscoverAndRestoreFromDrive(it) }
                }
                result.fold(
                    onSuccess = { applyRestoreResultAtomically(it) },
                    onFailure = { err ->
                        val msg = err.localizedMessage ?: "Backup Doc not found."
                        _cloudSyncState.value = _cloudSyncState.value.copy(isRestoring = false, isError = true, show403Helper = msg.contains("403"), statusMessage = msg)
                    }
                )
            }
        }
    }

    fun linkExistingGoogleDoc(rawUrlOrId: String) {
        val extractedId = GoogleDocsSyncService.extractDocIdFromInput(rawUrlOrId)
        if (extractedId.isBlank()) {
            _cloudSyncState.value = _cloudSyncState.value.copy(isError = true, statusMessage = "Enter a valid Google Docs URL or ID.")
            return
        }
        settingsRepository.updateSettings { it.copy(syncedGoogleDocId = extractedId) }
        viewModelScope.launch {
            val token = resolveValidAccessToken()
            if (token.isNullOrBlank()) {
                _cloudSyncState.value = _cloudSyncState.value.copy(isError = false, statusMessage = "Linked Google Doc ID. Sign in to sync.")
                return@launch
            }
            _cloudSyncState.value = _cloudSyncState.value.copy(isRestoring = true, isError = false, statusMessage = "Inspecting linked Google Doc…")
            var result = googleDocsSyncService.restoreFromGoogleDoc(token, extractedId)
            val firstErr = result.exceptionOrNull()
            if (firstErr != null && googleDocsSyncService.isAuthOrTokenExpiredError(firstErr)) {
                val refreshed = resolveValidAccessToken(forceRefresh = true)
                if (!refreshed.isNullOrBlank()) {
                    result = googleDocsSyncService.restoreFromGoogleDoc(refreshed, extractedId)
                }
            }
            result.fold(
                onSuccess = { applyRestoreResultAtomically(it) },
                onFailure = { err ->
                    val localCount = repository.getAllMediaSnapshot().size
                    val msg = err.localizedMessage ?: "Could not read backup data from this Google Doc."
                    _cloudSyncState.value = _cloudSyncState.value.copy(
                        isRestoring = false,
                        isError = true,
                        show403Helper = msg.contains("403"),
                        statusMessage = if (localCount == 0) {
                            "Linked Doc could not be restored ($msg). Did NOT overwrite your Doc."
                        } else {
                            "Linked Doc read failed ($msg). Tap 'Push' only if you intend to overwrite it."
                        }
                    )
                }
            )
        }
    }

    private suspend fun applyRestoreResultAtomically(restoreRes: GoogleDocRestoreResult) {
        isRestoringFromCloud.set(true)
        try {
            val restoredCount = repository.restoreMediaLibrary(
                items = restoreRes.payload.records,
                episodes = restoreRes.payload.watchedEpisodes.orEmpty(),
                dismissed = restoreRes.payload.dismissedRecommendations.orEmpty()
            )
            restoreRes.payload.preferences?.let { settingsRepository.applyRestoredPreferences(it) }
            val now = System.currentTimeMillis()
            settingsRepository.updateSettings {
                it.copy(
                    syncedGoogleDocId = restoreRes.documentId,
                    syncedGoogleDocTitle = restoreRes.title,
                    hasPendingCloudSync = false,
                    lastCloudSyncTime = now
                )
            }
            lastSyncedSignature = computeLibrarySignature(repository.getAllMediaSnapshot())
            _cloudSyncState.value = _cloudSyncState.value.copy(
                isRestoring = false, isSyncing = false, isError = false,
                statusMessage = "Restored $restoredCount titles from \"${restoreRes.title}\"."
            )
            if (_discoverState.value.selectedCategory == DiscoverCategory.FOR_YOU && _discoverState.value.query.isBlank()) {
                loadDiscoverCategory(DiscoverCategory.FOR_YOU, resetPage = true)
            }
        } finally {
            isRestoringFromCloud.set(false)
        }
    }
}
