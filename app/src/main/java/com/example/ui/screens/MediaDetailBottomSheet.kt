package com.example.ui.screens

import androidx.compose.runtime.Composable
import com.example.data.local.MediaEntity
import com.example.data.local.UserStatus
import com.example.data.remote.TmdbMediaSummaryDto
import com.example.ui.viewmodel.DiscoverMediaDetailState

@Composable
fun MediaDetailBottomSheet(
    media: MediaEntity,
    enrichedDetail: DiscoverMediaDetailState? = null,
    watchedEpisodesSet: Set<Pair<Int, Int>> = emptySet(),
    trackedMediaMap: Map<String, MediaEntity> = emptyMap(),
    onDismiss: () -> Unit,
    onBackOrDismiss: () -> Unit = onDismiss,
    onDynamicUpdate: (
        newStatus: UserStatus,
        newRating: Float,
        newCurrentSeason: Int,
        newWatchedEpisodes: Int,
        newNotes: String
    ) -> Unit,
    onNotesChangeDebounced: (String) -> Unit = {},
    onToggleReminder: (MediaEntity) -> Unit = {},
    onSelectSeason: (Int) -> Unit = {},
    onToggleEpisode: (seasonNumber: Int, episodeNumber: Int, currentlyWatched: Boolean) -> Unit = { _, _, _ -> },
    onMarkEpisodesUpTo: (seasonNumber: Int, episodeNumber: Int) -> Unit = { _, _ -> },
    onMarkSeasonAll: (seasonNumber: Int, episodeCount: Int, markWatched: Boolean) -> Unit = { _, _, _ -> },
    onPrimaryMarkCompleted: () -> Unit = {},
    onCastMemberClick: (personId: Int, personName: String) -> Unit = { _, _ -> },
    onCastNameClick: (personName: String) -> Unit = {},
    onOpenFranchiseCollection: (collectionId: Int, collectionName: String) -> Unit = { _, _ -> },
    onRelatedMediaClick: (TmdbMediaSummaryDto) -> Unit = {},
    onDelete: () -> Unit
) {
    val summary = enrichedDetail?.summary ?: TmdbMediaSummaryDto(
        id = media.tmdbId,
        mediaType = if (media.isMovie) "movie" else "tv",
        title = if (media.isMovie) media.title else null,
        name = if (!media.isMovie) media.title else null,
        overview = media.overview,
        posterPath = media.posterPath,
        backdropPath = media.backdropPath,
        releaseDate = if (media.isMovie) media.releaseDate else null,
        firstAirDate = if (!media.isMovie) media.releaseDate else null
    )

    UnifiedMediaDetailSheet(
        summary = summary,
        detailState = enrichedDetail,
        trackedEntity = media,
        watchedEpisodesSet = watchedEpisodesSet,
        trackedMediaMap = trackedMediaMap,
        isAdding = false,
        onBackOrDismiss = onBackOrDismiss,
        onDismissAll = onDismiss,
        onToggleReminder = onToggleReminder,
        onSelectSeason = onSelectSeason,
        onToggleEpisode = onToggleEpisode,
        onMarkEpisodesUpTo = onMarkEpisodesUpTo,
        onMarkSeasonAll = onMarkSeasonAll,
        onPrimaryTrackClick = onPrimaryMarkCompleted,
        onAddWatchlist = {},
        onDynamicUpdate = onDynamicUpdate,
        onNotesChangeDebounced = onNotesChangeDebounced,
        onDelete = onDelete,
        onCastMemberClick = onCastMemberClick,
        onCastNameClick = onCastNameClick,
        onOpenFranchiseCollection = onOpenFranchiseCollection,
        onRelatedMediaClick = onRelatedMediaClick,
        testTag = "media_detail_bottom_sheet"
    )
}
