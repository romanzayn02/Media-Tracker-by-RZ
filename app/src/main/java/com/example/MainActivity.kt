package com.example

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.MediaEntity
import com.example.data.local.ThemePreference
import com.example.data.local.UserStatus
import com.example.data.remote.EpisodeReminderWorker
import com.example.ui.screens.DiscoverMediaDetailSheet
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.FranchiseCollectionSheet
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.MediaDetailBottomSheet
import com.example.ui.screens.PersonFilmographySheet
import com.example.ui.screens.SakugaRatingSelector
import com.example.ui.screens.SeriesWatchedOptionsSheet
import com.example.ui.screens.SettingsBottomSheet
import com.example.ui.screens.StatsScreen
import com.example.ui.screens.UiTokens
import com.example.ui.screens.UniversalSearchSheet
import com.example.ui.screens.sakugaEmerald
import com.example.ui.screens.sakugaGold
import com.example.ui.screens.sakugaTintedSurface
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MediaTrackerTheme
import com.example.ui.viewmodel.MediaViewModel
import kotlinx.coroutines.delay
import java.util.Locale

enum class AppDestination(
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    LIBRARY(
        title = "Library",
        selectedIcon = Icons.Filled.VideoLibrary,
        unselectedIcon = Icons.Outlined.VideoLibrary,
        testTag = "nav_tab_library"
    ),
    DISCOVER(
        title = "Discover",
        selectedIcon = Icons.Filled.Explore,
        unselectedIcon = Icons.Outlined.Explore,
        testTag = "nav_tab_discover"
    ),
    STATS(
        title = "Stats",
        selectedIcon = Icons.Filled.BarChart,
        unselectedIcon = Icons.Outlined.BarChart,
        testTag = "nav_tab_stats"
    )
}

class MainActivity : ComponentActivity() {
    private val pendingOpenMediaKey = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingOpenMediaKey.value = intent?.getStringExtra(EpisodeReminderWorker.EXTRA_OPEN_MEDIA_KEY)

        setContent {
            val mediaViewModel: MediaViewModel = viewModel()
            val settings by mediaViewModel.settingsState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val openKey by pendingOpenMediaKey

            LaunchedEffect(openKey) {
                val key = openKey
                if (!key.isNullOrBlank()) {
                    mediaViewModel.openMediaByKey(key)
                    pendingOpenMediaKey.value = null
                }
            }

            val useDarkTheme = when (settings.themePreference) {
                ThemePreference.DARK -> true
                ThemePreference.LIGHT -> false
                ThemePreference.SYSTEM -> systemDark
            }

            DisposableEffect(useDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (useDarkTheme) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                    navigationBarStyle = if (useDarkTheme) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                )
                onDispose {}
            }

            MediaTrackerTheme(
                darkTheme = useDarkTheme,
                dynamicColor = settings.useDynamicColors
            ) {
                MediaTrackerApp(viewModel = mediaViewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingOpenMediaKey.value = intent.getStringExtra(EpisodeReminderWorker.EXTRA_OPEN_MEDIA_KEY)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaTrackerApp(
    viewModel: MediaViewModel = viewModel()
) {
    var currentDestination by rememberSaveable { mutableStateOf(AppDestination.LIBRARY) }
    var libraryScrollTopTrigger by remember { mutableStateOf(0) }
    var discoverScrollTopTrigger by remember { mutableStateOf(0) }

    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val allLibraryItems by viewModel.allLibraryItems.collectAsStateWithLifecycle()
    val filteredLibraryItems by viewModel.filteredLibraryItems.collectAsStateWithLifecycle()
    val activeSeriesUpNext by viewModel.activeSeriesUpNext.collectAsStateWithLifecycle()
    val upcomingEpisodes by viewModel.upcomingEpisodes.collectAsStateWithLifecycle()
    val filterState by viewModel.filterState.collectAsStateWithLifecycle()
    val discoverState by viewModel.discoverState.collectAsStateWithLifecycle()
    val aiPicksState by viewModel.aiPicksState.collectAsStateWithLifecycle()
    val statsState by viewModel.statsState.collectAsStateWithLifecycle()
    val selectedMedia by viewModel.selectedMediaEntity.collectAsStateWithLifecycle()
    val selectedMediaWatchedEpisodes by viewModel.selectedMediaWatchedEpisodes.collectAsStateWithLifecycle()
    val libraryMediaEnrichedDetail by viewModel.libraryMediaEnrichedDetail.collectAsStateWithLifecycle()
    val discoverMediaDetail by viewModel.discoverMediaDetail.collectAsStateWithLifecycle()
    val discoverMediaWatchedEpisodes by viewModel.discoverMediaWatchedEpisodes.collectAsStateWithLifecycle()
    val personDetailState by viewModel.personDetailState.collectAsStateWithLifecycle()
    val franchiseDetailState by viewModel.franchiseDetailState.collectAsStateWithLifecycle()
    val seriesWatchedPrompt by viewModel.seriesWatchedPrompt.collectAsStateWithLifecycle()
    val quickRateMedia by viewModel.quickRateMediaEntity.collectAsStateWithLifecycle()
    val undoSnackbar by viewModel.undoSnackbarState.collectAsStateWithLifecycle()
    val isSettingsOpen by viewModel.isSettingsOpen.collectAsStateWithLifecycle()
    val isUniversalSearchOpen by viewModel.isUniversalSearchOpen.collectAsStateWithLifecycle()
    val universalSearchState by viewModel.universalSearchState.collectAsStateWithLifecycle()
    val apiTestState by viewModel.apiTestState.collectAsStateWithLifecycle()
    val geminiTestState by viewModel.geminiTestState.collectAsStateWithLifecycle()
    val cloudSyncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()
    val localBackupMessage by viewModel.localBackupMessage.collectAsStateWithLifecycle()
    val allDismissed by viewModel.allDismissedRecommendations.collectAsStateWithLifecycle()

    val trackedMediaMap = remember(allLibraryItems) {
        allLibraryItems.associateBy { it.mediaKey }
    }

    LaunchedEffect(undoSnackbar?.id) {
        if (undoSnackbar != null) {
            delay(4200L)
            viewModel.dismissUndoSnackbar()
        }
    }

    BackHandler(
        enabled = isSettingsOpen ||
            personDetailState != null ||
            franchiseDetailState != null ||
            seriesWatchedPrompt != null ||
            discoverMediaDetail != null ||
            selectedMedia != null ||
            isUniversalSearchOpen ||
            currentDestination != AppDestination.LIBRARY
    ) {
        if (!viewModel.navigateBackOverlay()) {
            currentDestination = AppDestination.LIBRARY
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.fillMaxSize()
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpandedScreen = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                        tonalElevation = 0.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .statusBarsPadding()
                                    .padding(horizontal = UiTokens.PagePadding, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.MovieFilter,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    AnimatedContent(
                                        targetState = currentDestination.title,
                                        transitionSpec = {
                                            (fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 4 }) togetherWith
                                                (fadeOut(tween(140)) + slideOutVertically(tween(140)) { -it / 4 })
                                        },
                                        label = "top_bar_title"
                                    ) { titleText ->
                                        Text(
                                            text = titleText,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (settings.isGoogleSignedIn) {
                                        val isBusy = cloudSyncState.isSyncing || cloudSyncState.isRestoring
                                        val hasSyncIssue = cloudSyncState.isError || settings.hasPendingCloudSync
                                        val pillColor = if (hasSyncIssue) sakugaGold() else sakugaEmerald()
                                        Surface(
                                            color = sakugaTintedSurface(pillColor, 0.14f),
                                            shape = CircleShape,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .clickable(enabled = !isBusy) { viewModel.triggerOneTapSyncOrRefresh() }
                                                .testTag("top_bar_sync_button")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            ) {
                                                if (isBusy) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(13.dp),
                                                        strokeWidth = 2.dp,
                                                        color = pillColor
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = if (hasSyncIssue) Icons.Default.Sync else Icons.Default.CloudDone,
                                                        contentDescription = "Cloud Sync",
                                                        tint = pillColor,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(5.dp))
                                                Text(
                                                    text = when {
                                                        isBusy -> "Syncing"
                                                        hasSyncIssue -> "Retry"
                                                        else -> "Synced"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = pillColor,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }

                                    IconButton(
                                        onClick = viewModel::openSettings,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                            .testTag("open_settings_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Settings,
                                            contentDescription = "Settings & Sync",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                        }
                    }
                },
                bottomBar = {}
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (isExpandedScreen) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                AppDestination.entries.forEach { destination ->
                                    val selected = currentDestination == destination
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { currentDestination = destination },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                                contentDescription = destination.title
                                            )
                                        },
                                        label = { Text(destination.title) },
                                        modifier = Modifier.testTag(destination.testTag)
                                    )
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                NavigationRailItem(
                                    selected = isUniversalSearchOpen,
                                    onClick = viewModel::openUniversalSearch,
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Filled.Search,
                                            contentDescription = "Universal Search",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    label = { Text("Search") },
                                    modifier = Modifier.testTag("rail_search_button")
                                )
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            AnimatedContent(
                                targetState = currentDestination,
                                transitionSpec = {
                                    (fadeIn(tween(200)) + scaleIn(
                                        initialScale = 0.985f,
                                        animationSpec = spring(
                                            dampingRatio = 0.78f,
                                            stiffness = 420f
                                        )
                                    )) togetherWith (fadeOut(tween(150)) + scaleOut(
                                        targetScale = 0.99f,
                                        animationSpec = tween(150)
                                    ))
                                },
                                label = "main_tab_expressive_transition"
                            ) { destination ->
                                when (destination) {
                                    AppDestination.LIBRARY -> {
                                        LibraryScreen(
                                            allItemsCount = allLibraryItems.size,
                                            filteredItems = filteredLibraryItems,
                                            activeSeriesUpNext = activeSeriesUpNext,
                                            upcomingEpisodes = upcomingEpisodes,
                                            filterState = filterState,
                                            sortOrder = settings.librarySortOrder,
                                            totalHoursWatched = statsState.totalHoursWatched,
                                            topContentPadding = 12.dp,
                                            compactCards = settings.compactCards,
                                            scrollToTopTrigger = libraryScrollTopTrigger,
                                            onResetPinnedOrder = viewModel::clearPinnedLibraryOrder,
                                            onSearchQueryChange = viewModel::updateLibrarySearchQuery,
                                            onSortOrderChange = viewModel::updateLibrarySortOrder,
                                            onStatusFilterSelect = viewModel::toggleStatusFilter,
                                            onMediaTypeFilterSelect = viewModel::toggleMediaTypeFilter,
                                            onClearFilters = viewModel::clearLibraryFilters,
                                            onMediaClick = viewModel::openMediaDetail,
                                            onIncrementEpisode = viewModel::incrementWatchedEpisode,
                                            onMarkMovieWatched = viewModel::markLocalMovieWatched,
                                            onNavigateToDiscover = { currentDestination = AppDestination.DISCOVER }
                                        )
                                    }

                                    AppDestination.DISCOVER -> {
                                        DiscoverScreen(
                                            discoverState = discoverState,
                                            aiPicksState = aiPicksState,
                                            hasGeminiKey = settings.hasGeminiKey,
                                            trackedMediaMap = trackedMediaMap,
                                            topContentPadding = 12.dp,
                                            posterGridMode = settings.discoverPosterGridMode,
                                            scrollToTopTrigger = discoverScrollTopTrigger,
                                            onTogglePosterGridMode = viewModel::updateDiscoverPosterGridMode,
                                            onSelectCategory = viewModel::selectDiscoverCategory,
                                            onSelectForYouFilter = viewModel::selectForYouFilter,
                                            onSelectSort = viewModel::selectDiscoverSort,
                                            onToggleHideTracked = viewModel::toggleHideTrackedInDiscover,
                                            onToggleHideDocsAndTalk = viewModel::toggleHideDocsAndTalkShows,
                                            onToggleHideKidsAndFamily = viewModel::toggleHideKidsAndFamily,
                                            onDismissRecommendation = viewModel::dismissRecommendation,
                                            onShuffleForYou = viewModel::shuffleForYouRecommendations,
                                            onRefreshFeed = viewModel::refreshActiveDiscoverFeed,
                                            onLoadNextPage = viewModel::loadNextDiscoverPage,
                                            onAiMoodPromptChange = viewModel::updateAiMoodPrompt,
                                            onGenerateAiPicks = { prompt -> viewModel.generateGeminiPicks(prompt, forceRefresh = true) },
                                            onOpenSettings = viewModel::openSettings,
                                            onOpenMediaDetails = { dto -> viewModel.openDiscoverMediaDetail(dto, clearBackStack = true) },
                                            onMovieOneClickWatched = viewModel::markMovieWatchedOneClick,
                                            onSeriesWatchedClick = viewModel::openSeriesWatchedPrompt,
                                            onAddWatchlist = { dto -> viewModel.addMediaFromTmdb(dto) },
                                            onOpenTrackedMedia = viewModel::openMediaDetail,
                                            onDismissBanner = viewModel::dismissBannerMessage
                                        )
                                    }

                                    AppDestination.STATS -> {
                                        StatsScreen(
                                            stats = statsState,
                                            topContentPadding = 12.dp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Undo Snackbar pinned cleanly above the floating pill dock
                    AnimatedVisibility(
                        visible = undoSnackbar != null,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(
                                start = UiTokens.PagePadding,
                                end = UiTokens.PagePadding,
                                bottom = if (!isExpandedScreen) 88.dp else 16.dp
                            )
                    ) {
                        undoSnackbar?.let { snack ->
                            Surface(
                                color = MaterialTheme.colorScheme.inverseSurface,
                                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                                shape = UiTokens.CardShape,
                                shadowElevation = 4.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = snack.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = {
                                            snack.onUndo()
                                            viewModel.dismissUndoSnackbar()
                                        }
                                    ) {
                                        Text(
                                            text = "UNDO",
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.inversePrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Steady M3 Expressive Floating Pill Navigation Bar + Detached Circular Search FAB
                    if (!isExpandedScreen) {
                        FloatingPillNavigationBar(
                            destinations = AppDestination.entries,
                            currentDestination = currentDestination,
                            onSelectDestination = { destination ->
                                if (currentDestination == destination) {
                                    when (destination) {
                                        AppDestination.LIBRARY -> libraryScrollTopTrigger++
                                        AppDestination.DISCOVER -> discoverScrollTopTrigger++
                                        AppDestination.STATS -> {}
                                    }
                                } else {
                                    viewModel.clearPinnedLibraryOrder()
                                    currentDestination = destination
                                }
                            },
                            onOpenUniversalSearch = viewModel::openUniversalSearch,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 14.dp)
                        )
                    }
                }
            }

            // =========================================================================
            // IN-WINDOW FULL-SCREEN OVERLAYS (Zero Dialog jank, native edge-to-edge)
            // =========================================================================

            AnimatedVisibility(
                visible = isUniversalSearchOpen,
                enter = slideInVertically(
                    initialOffsetY = { it / 8 },
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f)
                ) + fadeIn(tween(180)),
                exit = slideOutVertically(
                    targetOffsetY = { it / 10 },
                    animationSpec = tween(160)
                ) + fadeOut(tween(150))
            ) {
                UniversalSearchSheet(
                    searchState = universalSearchState,
                    trackedMediaMap = trackedMediaMap,
                    addingKeys = discoverState.addingKeys,
                    onDismiss = viewModel::closeUniversalSearch,
                    onQueryChange = viewModel::onUniversalSearchQueryChange,
                    onSelectScope = viewModel::selectUniversalSearchScope,
                    onOpenLibraryMedia = viewModel::openMediaDetail,
                    onIncrementLibraryEpisode = viewModel::incrementWatchedEpisode,
                    onMarkLibraryMovieWatched = viewModel::markLocalMovieWatched,
                    onOpenTmdbMediaDetails = { dto -> viewModel.openDiscoverMediaDetail(dto, clearBackStack = true) },
                    onMovieOneClickWatched = viewModel::markMovieWatchedOneClick,
                    onSeriesWatchedClick = viewModel::openSeriesWatchedPrompt,
                    onAddWatchlist = { dto -> viewModel.addMediaFromTmdb(dto) },
                    onOpenPersonFilmography = viewModel::openPersonFilmography,
                    onOpenFranchiseCollection = viewModel::openFranchiseCollection
                )
            }

            selectedMedia?.let { mediaEntity ->
                MediaDetailBottomSheet(
                    media = mediaEntity,
                    enrichedDetail = libraryMediaEnrichedDetail,
                    watchedEpisodesSet = selectedMediaWatchedEpisodes,
                    trackedMediaMap = trackedMediaMap,
                    onBackOrDismiss = { viewModel.navigateBackOverlay() },
                    onDismiss = viewModel::closeAllMediaOverlays,
                    onDynamicUpdate = { newStatus, newRating, newSeason, newWatchedEp, newNotes ->
                        viewModel.updateMediaDynamic(
                            media = mediaEntity,
                            newStatus = newStatus,
                            newRating = newRating,
                            newCurrentSeason = newSeason,
                            newWatchedEpisodes = newWatchedEp,
                            newNotes = newNotes
                        )
                    },
                    onNotesChangeDebounced = { notes -> viewModel.updateMediaNotesDebounced(mediaEntity, notes) },
                    onToggleReminder = viewModel::toggleSeriesReminder,
                    onSelectSeason = viewModel::selectSeasonForActiveDetail,
                    onToggleEpisode = { seasonNum, epNum, currentlyWatched ->
                        viewModel.toggleEpisodeWatched(mediaEntity, seasonNum, epNum, currentlyWatched)
                    },
                    onMarkEpisodesUpTo = { seasonNum, epNum ->
                        viewModel.markEpisodesUpTo(mediaEntity, libraryMediaEnrichedDetail, seasonNum, epNum)
                    },
                    onMarkSeasonAll = { seasonNum, epCount, markWatched ->
                        viewModel.setSeasonAllWatched(mediaEntity, seasonNum, epCount, markWatched)
                    },
                    onPrimaryMarkCompleted = {
                        if (mediaEntity.isMovie) {
                            viewModel.markLocalMovieWatched(mediaEntity)
                        } else {
                            viewModel.updateMediaDynamic(
                                media = mediaEntity,
                                newStatus = UserStatus.COMPLETED,
                                newCurrentSeason = mediaEntity.totalSeasons.coerceAtLeast(1),
                                newWatchedEpisodes = mediaEntity.totalEpisodes.coerceAtLeast(1)
                            )
                        }
                    },
                    onCastMemberClick = viewModel::openPersonFilmography,
                    onCastNameClick = viewModel::openPersonFilmographyByName,
                    onOpenFranchiseCollection = viewModel::openFranchiseCollection,
                    onRelatedMediaClick = { relatedDto -> viewModel.openDiscoverMediaDetail(relatedDto, clearBackStack = false) },
                    onDelete = { viewModel.deleteMedia(mediaEntity) }
                )
            }

            discoverMediaDetail?.let { detailState ->
                val trackedForDetail = trackedMediaMap[detailState.mediaKey]
                val isAddingDetail = discoverState.addingKeys.contains(detailState.mediaKey)

                DiscoverMediaDetailSheet(
                    detailState = detailState,
                    trackedEntity = trackedForDetail,
                    watchedEpisodesSet = discoverMediaWatchedEpisodes,
                    trackedMediaMap = trackedMediaMap,
                    isAdding = isAddingDetail,
                    onBackOrDismiss = { viewModel.navigateBackOverlay() },
                    onDismissAll = viewModel::closeAllMediaOverlays,
                    onOpenWatchedOptions = { dto -> viewModel.openSeriesWatchedPrompt(dto, detailState.tvDetail) },
                    onMovieOneClickWatched = viewModel::markMovieWatchedOneClick,
                    onAddWatchlist = { dto -> viewModel.addMediaFromTmdb(dto) },
                    onDynamicUpdate = if (trackedForDetail != null) {
                        { newStatus, newRating, newSeason, newWatchedEp, newNotes ->
                            viewModel.updateMediaDynamic(
                                media = trackedForDetail,
                                newStatus = newStatus,
                                newRating = newRating,
                                newCurrentSeason = newSeason,
                                newWatchedEpisodes = newWatchedEp,
                                newNotes = newNotes
                            )
                        }
                    } else null,
                    onNotesChangeDebounced = if (trackedForDetail != null) {
                        { notes -> viewModel.updateMediaNotesDebounced(trackedForDetail, notes) }
                    } else null,
                    onToggleReminder = viewModel::toggleSeriesReminder,
                    onSelectSeason = viewModel::selectSeasonForActiveDetail,
                    onToggleEpisode = { seasonNum, epNum, currentlyWatched ->
                        viewModel.toggleEpisodeFromDiscoverDetail(detailState, seasonNum, epNum, currentlyWatched)
                    },
                    onMarkEpisodesUpTo = { seasonNum, epNum ->
                        viewModel.markEpisodesUpToFromDiscover(detailState, seasonNum, epNum)
                    },
                    onMarkSeasonAll = { seasonNum, epCount, markWatched ->
                        if (trackedForDetail != null) {
                            viewModel.setSeasonAllWatched(trackedForDetail, seasonNum, epCount, markWatched)
                        } else if (markWatched) {
                            viewModel.markEpisodesUpToFromDiscover(detailState, seasonNum, epCount)
                        }
                    },
                    onDelete = if (trackedForDetail != null) {
                        { viewModel.deleteMedia(trackedForDetail) }
                    } else null,
                    onCastMemberClick = viewModel::openPersonFilmography,
                    onOpenFranchiseCollection = viewModel::openFranchiseCollection,
                    onRelatedMediaClick = { relatedDto -> viewModel.openDiscoverMediaDetail(relatedDto, clearBackStack = false) }
                )
            }

            franchiseDetailState?.let { franchiseState ->
                FranchiseCollectionSheet(
                    franchiseState = franchiseState,
                    trackedMediaMap = trackedMediaMap,
                    onBackOrDismiss = { viewModel.navigateBackOverlay() },
                    onDismiss = viewModel::closeAllMediaOverlays,
                    onInstallmentClick = { partDto -> viewModel.openDiscoverMediaDetail(partDto, clearBackStack = false) },
                    onQuickTrackInstallment = { partDto ->
                        if (partDto.isMovieCandidate) {
                            viewModel.markMovieWatchedOneClick(partDto)
                        } else {
                            viewModel.openSeriesWatchedPrompt(partDto)
                        }
                    }
                )
            }

            personDetailState?.let { personState ->
                PersonFilmographySheet(
                    personState = personState,
                    trackedMediaMap = trackedMediaMap,
                    onBackOrDismiss = { viewModel.navigateBackOverlay() },
                    onDismiss = viewModel::closeAllMediaOverlays,
                    onSortOrderChange = viewModel::updatePersonFilmographySort,
                    onCreditClick = { creditSummary -> viewModel.openDiscoverMediaDetail(creditSummary, clearBackStack = false) },
                    onQuickTrackCredit = { creditSummary ->
                        if (creditSummary.isMovieCandidate) {
                            viewModel.markMovieWatchedOneClick(creditSummary)
                        } else {
                            viewModel.openSeriesWatchedPrompt(creditSummary)
                        }
                    }
                )
            }

            seriesWatchedPrompt?.let { promptState ->
                SeriesWatchedOptionsSheet(
                    promptState = promptState,
                    onDismiss = viewModel::dismissSeriesWatchedPrompt,
                    onConfirmSelection = { status, season, watchedEpisodes, rating ->
                        viewModel.confirmSeriesWatchedSelection(
                            promptState = promptState,
                            chosenStatus = status,
                            chosenSeason = season,
                            chosenEpisodes = watchedEpisodes,
                            chosenRating = rating
                        )
                    }
                )
            }

            AnimatedVisibility(
                visible = isSettingsOpen,
                enter = slideInVertically(
                    initialOffsetY = { it / 8 },
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f)
                ) + fadeIn(tween(180)),
                exit = slideOutVertically(
                    targetOffsetY = { it / 10 },
                    animationSpec = tween(160)
                ) + fadeOut(tween(150))
            ) {
                SettingsBottomSheet(
                    settings = settings,
                    apiTestState = apiTestState,
                    geminiTestState = geminiTestState,
                    cloudSyncState = cloudSyncState,
                    allLibraryItems = allLibraryItems,
                    dismissedCount = allDismissed.size,
                    localBackupMessage = localBackupMessage,
                    googleDocsSyncService = viewModel.googleDocsSyncService,
                    onDismiss = viewModel::closeSettings,
                    onThemeChange = viewModel::updateThemePreference,
                    onDynamicColorsChange = viewModel::updateDynamicColors,
                    onCompactCardsChange = viewModel::updateCompactCards,
                    onDefaultStatusChange = viewModel::updateDefaultAddStatus,
                    onAutoCompleteChange = viewModel::updateAutoCompleteOnMax,
                    onEpisodeRemindersChange = viewModel::updateEpisodeRemindersEnabled,
                    onTriggerReminderCheckNow = viewModel::triggerReminderCheckNow,
                    onLanguageChange = viewModel::updateContentLanguage,
                    onIncludeAdultChange = viewModel::updateIncludeAdult,
                    onHideDocsAndTalkShowsChange = viewModel::updateHideDocsAndTalkShows,
                    onHideKidsAndFamilyChange = viewModel::updateHideKidsAndFamily,
                    onClearDismissedRecommendations = viewModel::clearDismissedRecommendations,
                    onSaveApiCredentials = viewModel::saveCustomApiCredentials,
                    onResetApiCredentials = viewModel::resetApiCredentialsToDefault,
                    onTestApiConnection = viewModel::testTmdbConnection,
                    onSaveGeminiSettings = viewModel::saveGeminiSettings,
                    onTestGeminiConnection = viewModel::testGeminiConnection,
                    onExportJsonBackup = viewModel::exportLibraryJsonToUri,
                    onImportJsonBackup = viewModel::importLibraryJsonFromUri,
                    onClearCompleted = viewModel::clearCompletedMediaFromVault,
                    onWipeAll = viewModel::wipeAllMediaFromVault,
                    onGoogleIdentityAuthorized = viewModel::onGoogleIdentityAuthorized,
                    onGoogleSignInAccountResult = viewModel::onGoogleSignInAccountResult,
                    onConsentIntentCompleted = viewModel::onConsentIntentCompleted,
                    onGoogleAuthError = viewModel::onGoogleAuthError,
                    onToggle403Helper = viewModel::toggle403Helper,
                    onDisconnectGoogleAccount = viewModel::disconnectGoogleAccount,
                    onToggleAutoSyncGoogleDocs = viewModel::updateAutoSyncGoogleDocs,
                    onPushToGoogleDocs = viewModel::triggerOneTapSyncOrRefresh,
                    onPullFromGoogleDocs = viewModel::pullRestoreFromLinkedGoogleDoc,
                    onAutoRestoreFromGoogleDocs = viewModel::autoDiscoverAndRestoreFromGoogleDocs,
                    onLinkExistingGoogleDoc = viewModel::linkExistingGoogleDoc
                )
            }

            quickRateMedia?.let { mediaToRate ->
                QuickRateDialog(
                    media = mediaToRate,
                    onSkip = viewModel::dismissQuickRate,
                    onSubmitRating = { chosenRating ->
                        viewModel.submitQuickRating(mediaToRate, chosenRating)
                    }
                )
            }
        }
    }
}

@Composable
private fun QuickRateDialog(
    media: MediaEntity,
    onSkip: () -> Unit,
    onSubmitRating: (Float) -> Unit
) {
    var selectedRating by remember(media.mediaKey) { mutableFloatStateOf(0f) }
    val gold = sakugaGold()

    AlertDialog(
        onDismissRequest = onSkip,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "MARKED COMPLETED",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Rate ${media.title}?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Star, null, tint = gold, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (selectedRating > 0f) {
                            String.format(Locale.US, "%.1f / 10", selectedRating)
                        } else {
                            "Optional — improves your recommendations"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (selectedRating > 0f) gold else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SakugaRatingSelector(
                    rating = selectedRating,
                    onRatingChange = { selectedRating = it },
                    testTagPrefix = "quick_rate_dialog_slider"
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmitRating(selectedRating) },
                enabled = selectedRating > 0f
            ) {
                Text("Save Rating")
            }
        },
        dismissButton = {
            TextButton(onClick = onSkip) { Text("Skip") }
        }
    )
}

@Composable
fun FloatingPillNavigationBar(
    destinations: List<AppDestination>,
    currentDestination: AppDestination,
    onSelectDestination: (AppDestination) -> Unit,
    onOpenUniversalSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tabWidth = 88.dp
    val pillPadding = 5.dp
    val selectedIndex = destinations.indexOf(currentDestination).coerceAtLeast(0)
    // True Material 3 Expressive spatial spring for the sliding capsule
    val indicatorOffset by animateDpAsState(
        targetValue = tabWidth * selectedIndex,
        animationSpec = spring(
            dampingRatio = 0.66f,
            stiffness = 380f
        ),
        label = "m3_expressive_pill_offset"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Crisp Obsidian M3 Expressive Floating Pill (tonalElevation = 0.dp eliminates milky white cast)
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 0.dp,
            shadowElevation = 4.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            modifier = Modifier.height(62.dp)
        ) {
            Box(
                modifier = Modifier.padding(pillPadding),
                contentAlignment = Alignment.CenterStart
            ) {
                // Expressive spring sliding capsule indicator
                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(tabWidth)
                        .height(52.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    destinations.forEach { destination ->
                        val isSelected = currentDestination == destination
                        val interactionSource = remember { MutableInteractionSource() }
                        val isPressed by interactionSource.collectIsPressedAsState()
                        val pressScale by animateFloatAsState(
                            targetValue = if (isPressed) 0.88f else 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "tab_press_spring"
                        )
                        val iconPopScale by animateFloatAsState(
                            targetValue = if (isSelected) 1.12f else 1f,
                            animationSpec = spring(
                                dampingRatio = 0.55f,
                                stiffness = 420f
                            ),
                            label = "tab_icon_pop"
                        )
                        val contentColor by animateColorAsState(
                            targetValue = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = tween(durationMillis = 180),
                            label = "tab_content_color"
                        )

                        Column(
                            modifier = Modifier
                                .width(tabWidth)
                                .height(52.dp)
                                .graphicsLayer {
                                    scaleX = pressScale
                                    scaleY = pressScale
                                }
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    onClick = { onSelectDestination(destination) }
                                )
                                .testTag(destination.testTag),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (isSelected) destination.selectedIcon else destination.unselectedIcon,
                                contentDescription = destination.title,
                                tint = contentColor,
                                modifier = Modifier
                                    .size(21.dp)
                                    .graphicsLayer {
                                        scaleX = iconPopScale
                                        scaleY = iconPopScale
                                    }
                            )
                            Spacer(modifier = Modifier.height(1.dp))
                            Text(
                                text = destination.title,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = contentColor,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        val searchInteraction = remember { MutableInteractionSource() }
        val isSearchPressed by searchInteraction.collectIsPressedAsState()
        val searchScale by animateFloatAsState(
            targetValue = if (isSearchPressed) 0.86f else 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "search_fab_spring"
        )

        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            tonalElevation = 0.dp,
            shadowElevation = 4.dp,
            modifier = Modifier
                .size(62.dp)
                .graphicsLayer {
                    scaleX = searchScale
                    scaleY = searchScale
                }
                .clip(CircleShape)
                .clickable(
                    interactionSource = searchInteraction,
                    indication = null,
                    onClick = onOpenUniversalSearch
                )
                .testTag("bottom_nav_search_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = "Universal Search",
                    modifier = Modifier.size(25.dp)
                )
            }
        }
    }
}
