package com.example.ui.screens

import androidx.compose.runtime.Composable
import com.example.data.local.MediaEntity
import com.example.data.local.UserStatus
import com.example.data.remote.TmdbMediaSummaryDto
import com.example.ui.viewmodel.DiscoverMediaDetailState

@Composable
fun DiscoverMediaDetailSheet(
    detailState: DiscoverMediaDetailState,
    trackedEntity: MediaEntity?,
    watchedEpisodesSet: Set<Pair<Int, Int>> = emptySet(),
    trackedMediaMap: Map<String, MediaEntity> = emptyMap(),
    isAdding: Boolean,
    onBackOrDismiss: () -> Unit,
    onDismissAll: () -> Unit,
    onOpenWatchedOptions: (TmdbMediaSummaryDto) -> Unit,
    onMovieOneClickWatched: (TmdbMediaSummaryDto) -> Unit,
    onAddWatchlist: (TmdbMediaSummaryDto) -> Unit,
    onDynamicUpdate: ((UserStatus, Float, Int, Int, String) -> Unit)? = null,
    onNotesChangeDebounced: ((String) -> Unit)? = null,
    onToggleReminder: ((MediaEntity) -> Unit)? = null,
    onSelectSeason: (Int) -> Unit = {},
    onToggleEpisode: (seasonNumber: Int, episodeNumber: Int, currentlyWatched: Boolean) -> Unit = { _, _, _ -> },
    onMarkEpisodesUpTo: (seasonNumber: Int, episodeNumber: Int) -> Unit = { _, _ -> },
    onMarkSeasonAll: (seasonNumber: Int, episodeCount: Int, markWatched: Boolean) -> Unit = { _, _, _ -> },
    onDelete: (() -> Unit)? = null,
    onCastMemberClick: (personId: Int, personName: String) -> Unit,
    onOpenFranchiseCollection: (collectionId: Int, collectionName: String) -> Unit = { _, _ -> },
    onRelatedMediaClick: (TmdbMediaSummaryDto) -> Unit
) {
    UnifiedMediaDetailSheet(
        summary = detailState.summary,
        detailState = detailState,
        trackedEntity = trackedEntity,
        watchedEpisodesSet = watchedEpisodesSet,
        trackedMediaMap = trackedMediaMap,
        isAdding = isAdding,
        onBackOrDismiss = onBackOrDismiss,
        onDismissAll = onDismissAll,
        onToggleReminder = onToggleReminder,
        onSelectSeason = onSelectSeason,
        onToggleEpisode = onToggleEpisode,
        onMarkEpisodesUpTo = onMarkEpisodesUpTo,
        onMarkSeasonAll = onMarkSeasonAll,
        onPrimaryTrackClick = {
            if (detailState.isMovie) onMovieOneClickWatched(detailState.summary)
            else onOpenWatchedOptions(detailState.summary)
        },
        onAddWatchlist = { onAddWatchlist(detailState.summary) },
        onDynamicUpdate = onDynamicUpdate,
        onNotesChangeDebounced = onNotesChangeDebounced,
        onDelete = onDelete,
        onCastMemberClick = onCastMemberClick,
        onOpenFranchiseCollection = onOpenFranchiseCollection,
        onRelatedMediaClick = onRelatedMediaClick,
        testTag = "discover_media_detail_sheet"
    )
}
