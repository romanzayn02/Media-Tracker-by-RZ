package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.local.MediaEntity
import com.example.data.local.MediaType
import com.example.data.local.UserStatus
import com.example.data.remote.TmdbCastMemberDto
import com.example.data.remote.TmdbEpisodeDto
import com.example.data.remote.TmdbMediaSummaryDto
import com.example.data.remote.TmdbSeasonDto
import com.example.data.remote.formatAirDateRelative
import com.example.data.remote.formatVoteCountCompact
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.DiscoverMediaDetailState
import java.util.Locale

private enum class DetailTab(val label: String) {
    EPISODES("Episodes"),
    TRACKING("Tracking"),
    CAST_INFO("Cast & Info"),
    MORE("More Like This")
}

/**
 * Unified Netflix-Style Pure-Tracker Detail View used by BOTH Library and Discover items.
 * Zero streaming/player wording — strictly built for episode logging, status tracking, and metadata browsing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnifiedMediaDetailSheet(
    summary: TmdbMediaSummaryDto,
    detailState: DiscoverMediaDetailState?,
    trackedEntity: MediaEntity?,
    watchedEpisodesSet: Set<Pair<Int, Int>>,
    trackedMediaMap: Map<String, MediaEntity>,
    isAdding: Boolean,
    onBackOrDismiss: () -> Unit,
    onDismissAll: () -> Unit,
    onToggleReminder: ((MediaEntity) -> Unit)? = null,
    onSelectSeason: (Int) -> Unit,
    onToggleEpisode: (seasonNumber: Int, episodeNumber: Int, currentlyWatched: Boolean) -> Unit,
    onMarkEpisodesUpTo: (seasonNumber: Int, episodeNumber: Int) -> Unit,
    onMarkSeasonAll: (seasonNumber: Int, episodeCount: Int, markWatched: Boolean) -> Unit,
    onPrimaryTrackClick: () -> Unit,
    onAddWatchlist: () -> Unit,
    onDynamicUpdate: ((UserStatus, Float, Int, Int, String) -> Unit)? = null,
    onNotesChangeDebounced: ((String) -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onCastMemberClick: (personId: Int, personName: String) -> Unit,
    onCastNameClick: (personName: String) -> Unit = {},
    onOpenFranchiseCollection: (collectionId: Int, collectionName: String) -> Unit,
    onRelatedMediaClick: (TmdbMediaSummaryDto) -> Unit,
    testTag: String = "unified_media_detail_sheet"
) {
    val isMovie = trackedEntity?.isMovie ?: detailState?.isMovie ?: summary.isMovieCandidate
    val resolvedType = trackedEntity?.parsedMediaType
        ?: runCatching { MediaType.valueOf(summary.resolvedMediaTypeBadge) }.getOrDefault(if (isMovie) MediaType.MOVIE else MediaType.TV)
    val title = trackedEntity?.title ?: summary.resolvedTitle
    val overview = (detailState?.summary?.overview?.takeIf { it.isNotBlank() }
        ?: trackedEntity?.overview?.takeIf { it.isNotBlank() }
        ?: summary.overview.orEmpty())
    val releaseDate = trackedEntity?.releaseDate?.takeIf { it.isNotBlank() } ?: summary.resolvedDate
    val backdropUrl = trackedEntity?.fullBackdropUrl ?: summary.fullBackdropUrl ?: summary.fullPosterUrl
    val posterUrl = trackedEntity?.fullPosterUrl ?: summary.fullPosterUrl
    val isUnreleased = (trackedEntity?.isUnreleased == true) ||
        (detailState?.movieDetail?.isUnreleased == true) ||
        (detailState?.tvDetail?.isUnreleased == true) ||
        summary.isUnreleased

    val tabs = remember(isMovie) {
        if (isMovie) listOf(DetailTab.TRACKING, DetailTab.CAST_INFO, DetailTab.MORE)
        else listOf(DetailTab.EPISODES, DetailTab.TRACKING, DetailTab.CAST_INFO, DetailTab.MORE)
    }
    var selectedTabIndex by remember(summary.mediaKey, isMovie) { mutableIntStateOf(0) }
    val activeTab = tabs.getOrElse(selectedTabIndex) { tabs.first() }
    var overviewExpanded by remember(summary.mediaKey) { mutableStateOf(false) }
    var showSeasonPicker by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val standardSeasons = remember(detailState?.seasons) {
        detailState?.seasons.orEmpty()
            .filter { it.seasonNumber > 0 && it.episodeCount > 0 }
            .sortedBy { it.seasonNumber }
    }
    val activeSeasonNum = (detailState?.selectedSeasonNumber ?: trackedEntity?.currentSeason ?: 1)
        .let { num ->
            if (standardSeasons.isNotEmpty() && standardSeasons.none { it.seasonNumber == num }) {
                standardSeasons.first().seasonNumber
            } else num.coerceAtLeast(1)
        }
    val activeSeasonDto = standardSeasons.find { it.seasonNumber == activeSeasonNum }
    val activeSeasonEpisodes = detailState?.seasonEpisodesMap?.get(activeSeasonNum).orEmpty()
    val isSeasonLoading = detailState?.loadingSeasonNumbers?.contains(activeSeasonNum) == true

    val isSeriesCompleted = trackedEntity != null && (
        trackedEntity.parsedUserStatus == UserStatus.COMPLETED ||
            (!isMovie && trackedEntity.totalEpisodes > 0 && trackedEntity.watchedEpisodes >= trackedEntity.totalEpisodes)
        )
    val isEndedOrCanceled = detailState?.statusText.equals("Ended", ignoreCase = true) ||
        detailState?.statusText.equals("Canceled", ignoreCase = true)

    // Determine next unlogged episode for primary CTA (NEVER show for Completed series!)
    val nextUnloggedLabel = remember(activeSeasonNum, activeSeasonEpisodes, watchedEpisodesSet, trackedEntity, isSeriesCompleted) {
        if (isMovie || isUnreleased || isSeriesCompleted) null
        else {
            activeSeasonEpisodes.firstOrNull { ep ->
                ep.isReleased && !watchedEpisodesSet.contains(ep.seasonNumber to ep.episodeNumber)
            }
        }
    }

    val gold = sakugaGold()
    val emerald = sakugaEmerald()
    val teal = sakugaTeal()
    val coral = sakugaCoral()
    val bg = MaterialTheme.colorScheme.background

    NonSwipeableModalSheet(
        onDismissRequest = onBackOrDismiss,
        containerColor = bg,
        modifier = Modifier.testTag(testTag)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 72.dp)
        ) {
            // 1. Full-bleed Backdrop Hero Header
            item(key = "hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(272.dp)
                ) {
                    if (backdropUrl != null) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current).data(backdropUrl).crossfade(true).build(),
                            contentDescription = "$title Backdrop",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        PosterFallbackGraphic(title = title, mediaType = resolvedType)
                    }

                    // Theme-adaptive atmospheric scrim (crisp in BOTH dark and light themes)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.0f to Color.Black.copy(alpha = 0.55f),
                                        0.42f to Color.Transparent,
                                        0.78f to bg.copy(alpha = 0.85f),
                                        1.0f to bg
                                    )
                                )
                            )
                    )

                    // Top Floating Navigation Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.58f),
                            shape = CircleShape,
                            onClick = onBackOrDismiss
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Back", style = MaterialTheme.typography.labelLarge, color = Color.White)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (!isMovie && trackedEntity != null && onToggleReminder != null && !isEndedOrCanceled) {
                                val remOn = trackedEntity.reminderEnabled
                                Surface(
                                    color = if (remOn) MaterialTheme.colorScheme.primary.copy(alpha = 0.88f) else Color.Black.copy(alpha = 0.58f),
                                    shape = CircleShape,
                                    onClick = { onToggleReminder(trackedEntity) },
                                    modifier = Modifier.size(38.dp).testTag("detail_reminder_toggle")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (remOn) Icons.Default.NotificationsActive else Icons.Default.NotificationsNone,
                                            contentDescription = if (remOn) "Mute episode reminders" else "Enable episode reminders",
                                            tint = if (remOn) MaterialTheme.colorScheme.onPrimary else Color.White,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            }
                            Surface(
                                color = Color.Black.copy(alpha = 0.58f),
                                shape = CircleShape,
                                onClick = onDismissAll,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Close, "Close", tint = Color.White, modifier = Modifier.size(19.dp))
                                }
                            }
                        }
                    }

                    // Bottom Poster + Title + Metadata
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Box(
                            modifier = Modifier
                                .width(84.dp)
                                .height(126.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        ) {
                            if (posterUrl != null) {
                                AsyncImage(
                                    model = posterUrl,
                                    contentDescription = "$title Poster",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                PosterFallbackGraphic(title = title, mediaType = resolvedType)
                            }
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                MediaTypeBadge(mediaType = resolvedType)
                                detailState?.certification?.let { cert ->
                                    Surface(color = MaterialTheme.colorScheme.surfaceContainerHighest, shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            text = cert,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            Text(
                                text = title,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            val metaLine = buildString {
                                val span = if (!isMovie) detailState?.airSpan ?: releaseDate.take(4) else releaseDate.take(4)
                                if (span.isNotBlank()) append(span)
                                if (isMovie) {
                                    val rt = detailState?.runtimeMinutes?.takeIf { it > 0 } ?: trackedEntity?.effectiveRuntimeMinutes ?: 0
                                    if (rt > 0) append(" · ${rt}m")
                                } else {
                                    val s = detailState?.totalSeasons ?: trackedEntity?.totalSeasons ?: 1
                                    val e = detailState?.totalEpisodes ?: trackedEntity?.totalEpisodes ?: 1
                                    append(" · $s ${if (s == 1) "Season" else "Seasons"} · $e Eps")
                                }
                                detailState?.statusText?.takeIf { it.isNotBlank() }?.let { append(" · $it") }
                            }
                            Text(
                                text = metaLine,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 2. Ratings Strip + Primary Pure-Tracker Actions + Expandable Synopsis
            item(key = "overview_actions") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .padding(top = 8.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MediaRatingsComparisonCard(
                        userRating = trackedEntity?.userRating,
                        isInLibrary = trackedEntity != null,
                        tmdbVoteAverage = detailState?.tmdbVoteAverage ?: (summary.voteAverage ?: 0.0),
                        tmdbVoteCount = detailState?.tmdbVoteCount ?: (summary.voteCount ?: 0),
                        onMyRatingClick = if (trackedEntity != null) {
                            { selectedTabIndex = tabs.indexOf(DetailTab.TRACKING).coerceAtLeast(0) }
                        } else null
                    )

                    // Primary Tracker Action Bar (Zero duplicate buttons!)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isUnreleased) {
                            UnreleasedBadge(year = releaseDate.take(4), modifier = Modifier.weight(1f).height(44.dp))
                            if (trackedEntity == null) {
                                SakugaImpactButton(
                                    text = "Watchlist",
                                    icon = Icons.Default.BookmarkAdd,
                                    enabled = !isAdding,
                                    onClick = onAddWatchlist,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    height = 44.dp,
                                    cornerRadius = UiTokens.ButtonCorner,
                                    modifier = Modifier.weight(1f).testTag("detail_sheet_watchlist_button")
                                )
                            }
                        } else if (isSeriesCompleted && trackedEntity != null) {
                            // Completed state: ONE clean full-width emerald pill (no duplicate +S01E01 button!)
                            val completedLabel = if (isMovie) {
                                "Completed"
                            } else {
                                "Completed · ${trackedEntity.watchedEpisodes}/${trackedEntity.totalEpisodes.coerceAtLeast(1)} Ep"
                            }
                            SakugaImpactButton(
                                text = completedLabel,
                                icon = Icons.Default.CheckCircle,
                                onClick = { selectedTabIndex = tabs.indexOf(DetailTab.TRACKING).coerceAtLeast(0) },
                                containerColor = sakugaTintedSurface(emerald, 0.2f),
                                contentColor = emerald,
                                height = 44.dp,
                                cornerRadius = UiTokens.ButtonCorner,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            if (nextUnloggedLabel != null) {
                                SakugaImpactButton(
                                    text = nextUnloggedLabel.fullCode,
                                    icon = Icons.Default.Add,
                                    isLoading = isAdding,
                                    onClick = {
                                        onToggleEpisode(nextUnloggedLabel.seasonNumber, nextUnloggedLabel.episodeNumber, false)
                                    },
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    height = 44.dp,
                                    cornerRadius = UiTokens.ButtonCorner,
                                    modifier = Modifier.weight(1.25f).testTag("detail_primary_log_btn")
                                )
                            } else {
                                SakugaImpactButton(
                                    text = if (isMovie) "Done" else "Track",
                                    icon = Icons.Default.Add,
                                    isLoading = isAdding,
                                    onClick = onPrimaryTrackClick,
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    height = 44.dp,
                                    cornerRadius = UiTokens.ButtonCorner,
                                    modifier = Modifier.weight(1.25f).testTag("detail_sheet_watched_button")
                                )
                            }

                            if (trackedEntity == null) {
                                SakugaImpactButton(
                                    text = "Watchlist",
                                    icon = Icons.Default.BookmarkAdd,
                                    enabled = !isAdding,
                                    onClick = onAddWatchlist,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    height = 44.dp,
                                    cornerRadius = UiTokens.ButtonCorner,
                                    modifier = Modifier.weight(1f).testTag("detail_sheet_watchlist_button")
                                )
                            } else {
                                Surface(
                                    color = sakugaTintedSurface(statusColor(trackedEntity.parsedUserStatus), 0.16f),
                                    shape = UiTokens.ButtonShape,
                                    onClick = { selectedTabIndex = tabs.indexOf(DetailTab.TRACKING).coerceAtLeast(0) },
                                    modifier = Modifier.weight(1f).height(44.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier.padding(horizontal = 10.dp)
                                    ) {
                                        Text(
                                            text = if (isMovie) trackedEntity.parsedUserStatus.displayName
                                            else "${trackedEntity.watchedEpisodes}/${trackedEntity.totalEpisodes} Ep",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontFamily = if (isMovie) null else JetBrainsMonoFontFamily,
                                            color = statusColor(trackedEntity.parsedUserStatus),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Expandable 3-line synopsis
                    if (overview.isNotBlank()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { overviewExpanded = !overviewExpanded }
                                .padding(vertical = 2.dp)
                        ) {
                            Text(
                                text = overview,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = if (overviewExpanded) 20 else 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (overview.length > 140) {
                                Text(
                                    text = if (overviewExpanded) "Show less" else "Read more",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 3. Netflix-Style Segmented Sub-Tab Bar
            item(key = "subtabs") {
                PrimaryTabRow(
                    selectedTabIndex = selectedTabIndex,
                    containerColor = bg,
                    contentColor = MaterialTheme.colorScheme.primary,
                    divider = { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)) }
                ) {
                    tabs.forEachIndexed { idx, tab ->
                        Tab(
                            selected = selectedTabIndex == idx,
                            onClick = { selectedTabIndex = idx },
                            text = {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selectedTabIndex == idx) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            selectedContentColor = MaterialTheme.colorScheme.primary,
                            unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            // 4. Tab Content
            when (activeTab) {
                DetailTab.EPISODES -> {
                    // Upcoming Next Episode Banner
                    val nextAir = detailState?.tvDetail?.nextEpisodeToAir
                    if (nextAir != null && !nextAir.airDate.isNullOrBlank()) {
                        item(key = "next_ep_banner") {
                            Surface(
                                color = sakugaTintedSurface(teal, 0.14f),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp)
                                    .padding(bottom = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.CalendarMonth, null, tint = teal, modifier = Modifier.size(20.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Upcoming: ${nextAir.fullCode} — ${nextAir.resolvedName}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Airs ${formatAirDateRelative(nextAir.airDate) ?: nextAir.airDate} (${nextAir.airDate})",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            color = teal
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Netflix-style Season Selector Dropdown + Progress + Mark Season All
                    item(key = "season_header") {
                        val seasonEpCount = activeSeasonDto?.episodeCount ?: activeSeasonEpisodes.size
                        val loggedInSeason = watchedEpisodesSet.count { it.first == activeSeasonNum }
                        val allSeasonLogged = seasonEpCount > 0 && loggedInSeason >= seasonEpCount
                        val seasonReleased = activeSeasonDto?.isReleased ?: true

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp)
                                .padding(bottom = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(12.dp),
                                onClick = { if (standardSeasons.isNotEmpty()) showSeasonPicker = true },
                                modifier = Modifier.testTag("season_dropdown_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = activeSeasonDto?.name?.takeIf { it.isNotBlank() } ?: "Season $activeSeasonNum",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (standardSeasons.size > 1) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(Icons.Default.KeyboardArrowDown, "Select Season", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (seasonEpCount > 0) {
                                    Text(
                                        text = "$loggedInSeason/$seasonEpCount",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = if (allSeasonLogged) emerald else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (seasonEpCount > 0 && seasonReleased && !isUnreleased) {
                                    Surface(
                                        color = if (allSeasonLogged) sakugaTintedSurface(emerald, 0.18f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = RoundedCornerShape(10.dp),
                                        onClick = { onMarkSeasonAll(activeSeasonNum, seasonEpCount, !allSeasonLogged) }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (allSeasonLogged) Icons.Default.CheckCircle else Icons.Default.DoneAll,
                                                contentDescription = null,
                                                tint = if (allSeasonLogged) emerald else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = if (allSeasonLogged) "Season Done" else "Mark Season",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (allSeasonLogged) emerald else MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (isSeasonLoading && activeSeasonEpisodes.isEmpty()) {
                        item(key = "episodes_loading") {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    } else if (activeSeasonEpisodes.isEmpty()) {
                        item(key = "episodes_empty") {
                            Text(
                                text = if (detailState?.isLoading == true) "Loading season details…"
                                else "Episode list unavailable offline. Switch to the Tracking tab to log progress.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 24.dp)
                            )
                        }
                    } else {
                        items(
                            items = activeSeasonEpisodes,
                            key = { "ep_${it.seasonNumber}_${it.episodeNumber}" }
                        ) { ep ->
                            val isLogged = watchedEpisodesSet.contains(ep.seasonNumber to ep.episodeNumber)
                            val isNextUp = nextUnloggedLabel?.episodeNumber == ep.episodeNumber &&
                                nextUnloggedLabel.seasonNumber == ep.seasonNumber
                            EpisodeChecklistCard(
                                episode = ep,
                                isLogged = isLogged,
                                isNextUp = isNextUp,
                                onToggleLogged = {
                                    if (ep.isReleased && !isUnreleased) {
                                        onToggleEpisode(ep.seasonNumber, ep.episodeNumber, isLogged)
                                    }
                                },
                                onMarkUpToHere = {
                                    if (ep.isReleased && !isUnreleased) {
                                        onMarkEpisodesUpTo(ep.seasonNumber, ep.episodeNumber)
                                    }
                                },
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                DetailTab.TRACKING -> {
                    item(key = "tracking_tab_content") {
                        TrackingTabContent(
                            trackedEntity = trackedEntity,
                            isMovie = isMovie,
                            isUnreleased = isUnreleased,
                            detailState = detailState,
                            onAddToLibrary = onPrimaryTrackClick,
                            onDynamicUpdate = onDynamicUpdate,
                            onNotesChangeDebounced = onNotesChangeDebounced,
                            onRequestDelete = { confirmDelete = true }
                        )
                    }
                }

                DetailTab.CAST_INFO -> {
                    item(key = "cast_info_tab_content") {
                        CastAndInfoTabContent(
                            detailState = detailState,
                            trackedEntity = trackedEntity,
                            trackedMediaMap = trackedMediaMap,
                            isMovie = isMovie,
                            releaseDate = releaseDate,
                            onCastMemberClick = onCastMemberClick,
                            onCastNameClick = onCastNameClick,
                            onOpenFranchiseCollection = onOpenFranchiseCollection,
                            onRelatedMediaClick = onRelatedMediaClick
                        )
                    }
                }

                DetailTab.MORE -> {
                    item(key = "more_like_this_tab") {
                        val related = detailState?.relatedItems.orEmpty()
                        if (related.isEmpty()) {
                            Text(
                                text = "No related titles available yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 28.dp)
                            )
                        } else {
                            MoreLikeThisPosterGrid(
                                items = related,
                                onItemClick = onRelatedMediaClick,
                                modifier = Modifier.padding(horizontal = 18.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // Netflix-style Modal Season Picker
    if (showSeasonPicker && standardSeasons.isNotEmpty()) {
        ModalBottomSheet(
            onDismissRequest = { showSeasonPicker = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Select Season", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(standardSeasons, key = { it.seasonNumber }) { s ->
                        val isSel = s.seasonNumber == activeSeasonNum
                        val logged = watchedEpisodesSet.count { it.first == s.seasonNumber }
                        val allDone = s.episodeCount > 0 && logged >= s.episodeCount
                        Surface(
                            color = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(14.dp),
                            onClick = {
                                showSeasonPicker = false
                                onSelectSeason(s.seasonNumber)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(42.dp)
                                        .height(60.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (s.fullPosterUrl != null) {
                                        AsyncImage(s.fullPosterUrl, s.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                    } else {
                                        Text("S${s.seasonNumber}", style = MaterialTheme.typography.labelLarge, fontFamily = JetBrainsMonoFontFamily)
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = s.name?.takeIf { it.isNotBlank() } ?: "Season ${s.seasonNumber}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${s.airYear} · ${s.episodeCount} Episodes",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (s.isReleased && s.episodeCount > 0) {
                                        SakugaProgressBar(
                                            progress = (logged.toFloat() / s.episodeCount.toFloat()).coerceIn(0f, 1f),
                                            fillColor = if (allDone) emerald else MaterialTheme.colorScheme.primary,
                                            height = 4.dp
                                        )
                                    }
                                }
                                Text(
                                    text = if (s.isUnreleased) "TBA" else if (allDone) "✓" else "$logged/${s.episodeCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = if (allDone) emerald else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Remove from Library?") },
            text = { Text("\"$title\" and its logged episode history will be removed from your local library.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete()
                }) {
                    Text("Remove", color = coral, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EpisodeChecklistCard(
    episode: TmdbEpisodeDto,
    isLogged: Boolean,
    isNextUp: Boolean,
    onToggleLogged: () -> Unit,
    onMarkUpToHere: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember(episode.id, episode.episodeNumber) { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    val emerald = sakugaEmerald()
    val amber = sakugaAmber()
    val gold = sakugaGold()

    val containerColor = when {
        isNextUp -> sakugaTintedSurface(MaterialTheme.colorScheme.primary, 0.12f)
        isLogged -> MaterialTheme.colorScheme.surfaceContainerLow
        else -> MaterialTheme.colorScheme.surfaceContainer
    }

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = { expanded = !expanded },
                onLongClick = { if (episode.isReleased) showMenu = true }
            )
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // 16:9 Still Thumbnail
                Box(
                    modifier = Modifier
                        .width(106.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    contentAlignment = Alignment.Center
                ) {
                    if (episode.fullStillUrl != null) {
                        AsyncImage(
                            model = episode.fullStillUrl,
                            contentDescription = episode.resolvedName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = episode.formattedCode,
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (episode.runtime != null && episode.runtime > 0) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(5.dp),
                            modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp)
                        ) {
                            Text(
                                text = "${episode.runtime}m",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }

                // Title & metadata
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "${episode.formattedCode} · ${episode.resolvedName}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (isNextUp) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (isLogged) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (episode.isUnreleased) {
                            Text(
                                text = "Airs ${formatAirDateRelative(episode.airDate) ?: "TBA"}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = amber
                            )
                        } else {
                            episode.airDate?.takeIf { it.isNotBlank() }?.let { d ->
                                Text(d, style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            val score = episode.voteAverage ?: 0.0
                            if (score > 0.0) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Star, null, tint = gold, modifier = Modifier.size(11.dp))
                                    Text(
                                        text = String.format(Locale.US, "%.1f", score),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = gold
                                    )
                                }
                            }
                        }
                    }
                }

                // 1-tap Log Circle + Overflow menu
                Box {
                    if (episode.isUnreleased) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Unreleased episode",
                            tint = amber,
                            modifier = Modifier.padding(8.dp).size(18.dp)
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onToggleLogged,
                                modifier = Modifier.size(38.dp).testTag("ep_check_${episode.seasonNumber}_${episode.episodeNumber}")
                            ) {
                                Icon(
                                    imageVector = if (isLogged) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                    contentDescription = if (isLogged) "Unmark logged" else "Log episode",
                                    tint = if (isLogged) emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            IconButton(onClick = { showMenu = true }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.MoreVert, "Episode actions", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(
                            text = { Text(if (isLogged) "Unmark ${episode.formattedCode}" else "Log ${episode.formattedCode}") },
                            onClick = {
                                showMenu = false
                                onToggleLogged()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Mark all logged up to ${episode.formattedCode}") },
                            onClick = {
                                showMenu = false
                                onMarkUpToHere()
                            }
                        )
                    }
                }
            }

            AnimatedVisibility(visible = expanded && !episode.overview.isNullOrBlank()) {
                Text(
                    text = episode.overview.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun TrackingTabContent(
    trackedEntity: MediaEntity?,
    isMovie: Boolean,
    isUnreleased: Boolean,
    detailState: DiscoverMediaDetailState?,
    onAddToLibrary: () -> Unit,
    onDynamicUpdate: ((UserStatus, Float, Int, Int, String) -> Unit)?,
    onNotesChangeDebounced: ((String) -> Unit)?,
    onRequestDelete: () -> Unit
) {
    if (trackedEntity == null || onDynamicUpdate == null) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Not in your library yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Add this title to log progress, save personal ratings, and write notes.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SakugaImpactButton(
                    text = if (isMovie) "Track Film" else "Start Tracking",
                    icon = Icons.Default.BookmarkAdd,
                    onClick = onAddToLibrary,
                    height = 44.dp,
                    cornerRadius = 22.dp,
                    modifier = Modifier.width(200.dp)
                )
            }
        }
        return
    }

    var selectedStatus by remember(trackedEntity.mediaKey, trackedEntity.userStatus) { mutableStateOf(trackedEntity.parsedUserStatus) }
    var rating by remember(trackedEntity.mediaKey, trackedEntity.userRating) { mutableFloatStateOf(trackedEntity.userRating) }
    var notes by remember(trackedEntity.mediaKey) { mutableStateOf(trackedEntity.userNotes) }
    val gold = sakugaGold()
    val emerald = sakugaEmerald()
    val coral = sakugaCoral()

    val maxEp = (detailState?.totalEpisodes ?: trackedEntity.totalEpisodes).coerceAtLeast(1)
    val maxSeasons = (detailState?.totalSeasons ?: trackedEntity.totalSeasons).coerceAtLeast(1)
    val unitMins = detailState?.runtimeMinutes?.takeIf { it > 0 } ?: trackedEntity.effectiveRuntimeMinutes
    val loggedMins = if (isMovie) {
        if (selectedStatus == UserStatus.COMPLETED || trackedEntity.watchedEpisodes >= 1) unitMins else 0
    } else trackedEntity.watchedEpisodes * unitMins
    val plannedMins = if (isMovie) unitMins else maxEp * unitMins

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Status Picker Card
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Status", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UserStatus.entries.forEach { st ->
                        val allowed = !isUnreleased || (st != UserStatus.COMPLETED && st != UserStatus.WATCHING)
                        val sel = selectedStatus == st
                        val accent = statusColor(st)
                        FilterChip(
                            selected = sel,
                            enabled = allowed,
                            onClick = {
                                if (!allowed) return@FilterChip
                                selectedStatus = st
                                val nextEp = when {
                                    st == UserStatus.COMPLETED -> if (isMovie) 1 else maxEp
                                    st == UserStatus.PLAN_TO_WATCH -> 0
                                    else -> trackedEntity.watchedEpisodes
                                }
                                val nextS = if (st == UserStatus.COMPLETED) maxSeasons else if (st == UserStatus.PLAN_TO_WATCH) 1 else trackedEntity.currentSeason
                                onDynamicUpdate(st, rating, nextS, nextEp, notes)
                            },
                            label = { Text(st.displayName) },
                            shape = RoundedCornerShape(12.dp),
                            colors = sakugaFilterChipColors(selectedAccent = accent),
                            border = sakugaFilterChipBorder(selected = sel, enabled = allowed, selectedBorderColor = accent),
                            modifier = Modifier.testTag("sheet_status_chip_${st.name}")
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = if (isMovie) "Runtime logged" else "${trackedEntity.watchedEpisodes} / $maxEp episodes logged",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${formatWatchedHoursShort(loggedMins)} / ${formatWatchedHoursShort(plannedMins)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = statusColor(selectedStatus)
                    )
                }
                SakugaProgressBar(
                    progress = if (isMovie) {
                        if (selectedStatus == UserStatus.COMPLETED) 1f else 0f
                    } else (trackedEntity.watchedEpisodes.toFloat() / maxEp.toFloat()).coerceIn(0f, 1f),
                    fillColor = statusColor(selectedStatus),
                    height = 6.dp
                )
            }
        }

        // Personal Rating Card
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = UiTokens.CardShape, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Personal Rating", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Star, null, tint = gold, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (rating > 0f) String.format(Locale.US, "%.1f / 10", rating) else "Unrated",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = gold
                        )
                    }
                }
                SakugaRatingSelector(
                    rating = rating,
                    onRatingChange = { next ->
                        rating = next
                        onDynamicUpdate(selectedStatus, next, trackedEntity.currentSeason, trackedEntity.watchedEpisodes, notes)
                    }
                )
            }
        }

        // Personal Notes Card (Debounced auto-save)
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = UiTokens.CardShape, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.EditNote, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
                        Text("Personal Notes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text("Auto-saved", style = MaterialTheme.typography.labelSmall, color = emerald)
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { updated ->
                        notes = updated
                        onNotesChangeDebounced?.invoke(updated)
                    },
                    placeholder = { Text("Write thoughts, favorite scenes, or review notes…") },
                    minLines = 3,
                    maxLines = 6,
                    shape = UiTokens.ButtonShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("user_notes_input")
                )
            }
        }

        // Delete button (with confirmation dialog triggered by parent)
        Surface(
            color = sakugaTintedSurface(coral, 0.14f),
            shape = UiTokens.ButtonShape,
            onClick = onRequestDelete,
            modifier = Modifier.fillMaxWidth().testTag("delete_media_button")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.DeleteOutline, null, tint = coral, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Remove from Library", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = coral)
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun CastAndInfoTabContent(
    detailState: DiscoverMediaDetailState?,
    trackedEntity: MediaEntity?,
    trackedMediaMap: Map<String, MediaEntity>,
    isMovie: Boolean,
    releaseDate: String,
    onCastMemberClick: (personId: Int, personName: String) -> Unit,
    onCastNameClick: (personName: String) -> Unit,
    onOpenFranchiseCollection: (collectionId: Int, collectionName: String) -> Unit,
    onRelatedMediaClick: (TmdbMediaSummaryDto) -> Unit
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Collapsible 1: Cast & Characters
        val cast = detailState?.cast.orEmpty()
        val legacyCast = trackedEntity?.formattedCastList.orEmpty()
        if (cast.isNotEmpty() || legacyCast.isNotEmpty()) {
            CollapsibleSectionCard(title = "Cast & Characters", countBadge = "${if (cast.isNotEmpty()) cast.size else legacyCast.size}", initiallyExpanded = true) {
                if (cast.isNotEmpty()) {
                    CastCarouselSection(cast = cast, onCastMemberClick = onCastMemberClick)
                } else {
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        legacyCast.forEach { name ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(12.dp),
                                onClick = { onCastNameClick(name) }
                            ) {
                                Text(name, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                            }
                        }
                    }
                }
            }
        }

        // Collapsible 2: Directors / Creators (tappable!)
        val creators = detailState?.directorsOrCreators.orEmpty()
        if (creators.isNotEmpty()) {
            CollapsibleSectionCard(
                title = if (isMovie) "Director" else "Creators",
                countBadge = "${creators.size}",
                initiallyExpanded = true
            ) {
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    creators.forEach { (id, name) ->
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            onClick = { if (id > 0) onCastMemberClick(id, name) else onCastNameClick(name) }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Default.Person, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                    }
                }
            }
        }

        // Collapsible 3: Series / Film Facts (+ subtle Trailer info link)
        CollapsibleSectionCard(
            title = if (isMovie) "Film Details" else "Series Details",
            initiallyExpanded = true
        ) {
            MediaMetadataFactsCard(
                detailState = detailState,
                isMovie = isMovie,
                fallbackReleaseDate = releaseDate
            )
            detailState?.trailerYoutubeUrl?.let { url ->
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(12.dp),
                    onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Official Trailer (YouTube)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, "Open trailer externally", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Collapsible 4: Franchise / Collection
        if (!detailState?.franchiseItems.isNullOrEmpty()) {
            CollapsibleSectionCard(
                title = detailState?.franchiseName ?: "Franchise",
                countBadge = "${detailState?.franchiseItems?.size ?: 0}",
                initiallyExpanded = true
            ) {
                FranchiseCarouselSection(
                    franchiseName = detailState?.franchiseName ?: "Franchise",
                    franchiseCollectionId = detailState?.franchiseCollectionId,
                    franchiseItems = detailState?.franchiseItems.orEmpty(),
                    currentMediaId = detailState?.summary?.id ?: 0,
                    trackedMediaMap = trackedMediaMap,
                    onOpenFullCollection = onOpenFranchiseCollection,
                    onFranchiseItemClick = onRelatedMediaClick
                )
            }
        }
    }
}

@Composable
fun CollapsibleSectionCard(
    title: String,
    countBadge: String? = null,
    initiallyExpanded: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    var expanded by remember(title) { mutableStateOf(initiallyExpanded) }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { expanded = !expanded }
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (countBadge != null) {
                        Surface(color = MaterialTheme.colorScheme.surfaceContainerHighest, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = countBadge,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 12.dp), content = content)
            }
        }
    }
}

@Composable
fun MediaRatingsComparisonCard(
    userRating: Float?,
    isInLibrary: Boolean,
    tmdbVoteAverage: Double,
    tmdbVoteCount: Int,
    onMyRatingClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val gold = sakugaGold()
    val teal = sakugaTeal()
    val hasMyRating = userRating != null && userRating > 0f
    val hasTmdbRating = tmdbVoteAverage > 0.0

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.fillMaxWidth().testTag("media_ratings_comparison_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .then(if (onMyRatingClick != null) Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onMyRatingClick) else Modifier),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text("MY SCORE", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (hasMyRating) Icons.Default.Star else Icons.Outlined.StarOutline, null, tint = if (hasMyRating) gold else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (hasMyRating) String.format(Locale.US, "%.1f", userRating) else "—",
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = if (hasMyRating) gold else MaterialTheme.colorScheme.onSurface
                    )
                    if (hasMyRating) Text("/10", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    text = when {
                        hasMyRating -> "Personal score"
                        isInLibrary -> "Tap to rate"
                        else -> "Track to rate"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box(modifier = Modifier.padding(horizontal = 12.dp).width(1.dp).height(44.dp).background(MaterialTheme.colorScheme.outlineVariant))

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("TMDB SCORE", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Star, null, tint = if (hasTmdbRating) teal else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (hasTmdbRating) String.format(Locale.US, "%.1f", tmdbVoteAverage) else "—",
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = if (hasTmdbRating) teal else MaterialTheme.colorScheme.onSurface
                    )
                    if (hasTmdbRating) Text("/10", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    text = if (tmdbVoteCount > 0) "${formatVoteCountCompact(tmdbVoteCount)} votes" else "Community",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun MediaMetadataFactsCard(
    detailState: DiscoverMediaDetailState?,
    isMovie: Boolean,
    fallbackReleaseDate: String = "",
    modifier: Modifier = Modifier
) {
    val language = detailState?.originalLanguageName
    val country = detailState?.countries?.take(3)?.joinToString(", ")?.takeIf { it.isNotBlank() }
    val cert = detailState?.certification?.takeIf { it.isNotBlank() }
    val studios = detailState?.studios?.take(2)?.joinToString(", ")?.takeIf { it.isNotBlank() }
    val statusAndSpan = buildString {
        detailState?.statusText?.takeIf { it.isNotBlank() }?.let { append(it) }
        val span = if (!isMovie) detailState?.airSpan else fallbackReleaseDate.take(4).takeIf { it.length == 4 }
        if (!span.isNullOrBlank()) {
            if (isNotEmpty()) append(" · ")
            append(span)
        }
    }.takeIf { it.isNotBlank() }
    val originalTitle = detailState?.originalTitleDiffers
    val tagline = detailState?.tagline

    val teal = sakugaTeal()
    val violet = sakugaViolet()
    val gold = sakugaGold()

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (tagline != null) {
            Text(
                text = "“$tagline”",
                style = MaterialTheme.typography.bodyMedium,
                fontStyle = FontStyle.Italic,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        val facts = buildList {
            if (language != null) add(Triple(Icons.Default.Translate, "Language", language) to teal)
            if (country != null) add(Triple(Icons.Default.Public, "Country", country) to violet)
            if (cert != null) add(Triple(Icons.Default.Shield, "Rating", cert) to gold)
            if (statusAndSpan != null) add(Triple(Icons.Default.CalendarMonth, "Status", statusAndSpan) to gold)
            if (studios != null) add(Triple(Icons.Default.Business, "Studio", studios) to violet)
            if (originalTitle != null) add(Triple(Icons.Default.MovieCreation, "Original Title", originalTitle) to teal)
        }
        facts.chunked(2).forEachIndexed { idx, rowItems ->
            if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                rowItems.forEach { (triple, tint) ->
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(triple.first, null, tint = tint, modifier = Modifier.size(13.dp))
                            Text(triple.second.uppercase(Locale.US), style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(triple.third, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (rowItems.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun CastCarouselSection(
    cast: List<TmdbCastMemberDto>,
    onCastMemberClick: (personId: Int, personName: String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        cast.forEach { member ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .width(92.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onCastMemberClick(member.id, member.name) }
                    .padding(4.dp)
                    .testTag("cast_card_${member.id}")
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    contentAlignment = Alignment.Center
                ) {
                    if (member.fullProfileUrl != null) {
                        AsyncImage(member.fullProfileUrl, member.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Icon(Icons.Default.Person, member.name, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(30.dp))
                    }
                }
                Text(member.name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(member.character?.takeIf { it.isNotBlank() } ?: "Cast", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun MoreLikeThisPosterGrid(
    items: List<TmdbMediaSummaryDto>,
    onItemClick: (TmdbMediaSummaryDto) -> Unit,
    modifier: Modifier = Modifier
) {
    val gold = sakugaGold()
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.chunked(3).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { item ->
                    val type = runCatching { MediaType.valueOf(item.resolvedMediaTypeBadge) }.getOrDefault(MediaType.TV)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(0.67f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable { onItemClick(item) }
                    ) {
                        if (item.fullPosterUrl != null) {
                            AsyncImage(item.fullPosterUrl, item.resolvedTitle, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            PosterFallbackGraphic(item.resolvedTitle, type)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .align(Alignment.BottomCenter)
                                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                        )
                        val score = item.voteAverage ?: 0.0
                        if (score > 0.0) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.align(Alignment.TopStart).padding(5.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)) {
                                    Icon(Icons.Default.Star, null, tint = CinemaGold, modifier = Modifier.size(10.dp))
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text(String.format(Locale.US, "%.1f", score), style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = gold)
                                }
                            }
                        }
                        Text(
                            text = item.resolvedTitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.align(Alignment.BottomStart).padding(7.dp)
                        )
                    }
                }
                repeat(3 - row.size) { Spacer(modifier = Modifier.weight(1f)) }
            }
        }
    }
}
