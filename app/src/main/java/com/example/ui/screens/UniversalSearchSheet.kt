package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesomeMotion
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.MediaEntity
import com.example.data.local.MediaType
import com.example.data.local.UserStatus
import com.example.data.remote.TmdbCollectionSummaryDto
import com.example.data.remote.TmdbMediaSummaryDto
import com.example.data.remote.TmdbPersonSearchResultDto
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianNight
import com.example.ui.viewmodel.UniversalSearchScope
import com.example.ui.viewmodel.UniversalSearchUiState
import java.util.Locale

@Composable
fun UniversalSearchSheet(
    searchState: UniversalSearchUiState,
    trackedMediaMap: Map<String, MediaEntity>,
    addingKeys: Set<String>,
    onDismiss: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSelectScope: (UniversalSearchScope) -> Unit,
    onOpenLibraryMedia: (MediaEntity) -> Unit,
    onIncrementLibraryEpisode: (MediaEntity) -> Unit,
    onMarkLibraryMovieWatched: (MediaEntity) -> Unit,
    onOpenTmdbMediaDetails: (TmdbMediaSummaryDto) -> Unit,
    onMovieOneClickWatched: (TmdbMediaSummaryDto) -> Unit,
    onSeriesWatchedClick: (TmdbMediaSummaryDto) -> Unit,
    onAddWatchlist: (TmdbMediaSummaryDto) -> Unit,
    onOpenPersonFilmography: (personId: Int, personName: String) -> Unit,
    onOpenFranchiseCollection: (collectionId: Int, collectionName: String) -> Unit
) {
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        if (searchState.query.isBlank()) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    val isSearching = searchState.query.isNotBlank()
    val scope = searchState.scope

    val liveLibraryMatches = remember(searchState.query, trackedMediaMap) {
        val q = searchState.query.trim()
        if (q.isBlank()) emptyList()
        else trackedMediaMap.values.filter { item ->
            item.title.contains(q, ignoreCase = true) ||
                item.genres.contains(q, ignoreCase = true) ||
                item.castList.contains(q, ignoreCase = true)
        }.sortedByDescending { it.lastUpdated }
    }

    val quickSuggestions = remember {
        listOf("Dune", "Attack on Titan", "Breaking Bad", "Christopher Nolan", "Severance", "Monster", "Better Call Saul")
    }

    NonSwipeableModalSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.testTag("universal_search_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // Top Search Bar Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .testTag("universal_search_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Close Search",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                OutlinedTextField(
                    value = searchState.query,
                    onValueChange = onQueryChange,
                    placeholder = {
                        Text(
                            text = "Search titles, people, franchises…",
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Universal Search",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    trailingIcon = {
                        if (searchState.query.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Clear Search"
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester)
                        .testTag("universal_search_input")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Scope Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UniversalSearchScope.entries.forEach { itemScope ->
                    val isSelected = scope == itemScope
                    val chipAccent = when (itemScope) {
                        UniversalSearchScope.ALL -> MaterialTheme.colorScheme.primary
                        UniversalSearchScope.NEW_TMDB -> sakugaTeal()
                        UniversalSearchScope.LIBRARY -> sakugaEmerald()
                        UniversalSearchScope.PEOPLE -> sakugaPink()
                        UniversalSearchScope.FRANCHISES -> sakugaGold()
                    }
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectScope(itemScope) },
                        label = { Text(itemScope.displayName) },
                        colors = sakugaFilterChipColors(selectedAccent = chipAccent),
                        border = sakugaFilterChipBorder(selected = isSelected, selectedBorderColor = chipAccent),
                        modifier = Modifier.testTag("universal_scope_${itemScope.name}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(top = 4.dp, bottom = 56.dp),
                verticalArrangement = Arrangement.spacedBy(UiTokens.SectionSpacing)
            ) {
                if (!isSearching) {
                    item(key = "universal_search_prompt") {
                        Surface(
                            shape = UiTokens.CardShape,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "UNIVERSAL SEARCH",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Search your library and TMDB",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Find TV series, anime, films, directors, actors, or multi-part franchise collections in one place.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    quickSuggestions.forEach { sample ->
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .clickable { onQueryChange(sample) }
                                        ) {
                                            Text(
                                                text = sample,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val showLibrary = scope == UniversalSearchScope.ALL || scope == UniversalSearchScope.LIBRARY
                    if (showLibrary && liveLibraryMatches.isNotEmpty()) {
                        item(key = "us_library_header") {
                            UniversalSectionHeader(
                                title = "In Your Library (${liveLibraryMatches.size})",
                                icon = Icons.Default.VideoLibrary,
                                accentColor = sakugaEmerald()
                            )
                        }
                        val libToShow = if (scope == UniversalSearchScope.ALL) liveLibraryMatches.take(3) else liveLibraryMatches
                        items(
                            items = libToShow,
                            key = { "us_lib_${it.mediaKey}" }
                        ) { entity ->
                            ExpressiveLibraryCard(
                                media = entity,
                                compact = true,
                                onCardClick = { onOpenLibraryMedia(entity) },
                                onIncrementEpisode = { onIncrementLibraryEpisode(entity) },
                                onMarkMovieWatched = { onMarkLibraryMovieWatched(entity) }
                            )
                        }
                    }

                    if (searchState.isLoading && scope != UniversalSearchScope.LIBRARY) {
                        item(key = "us_loading") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 20.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.5.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Searching TMDB for \"${searchState.query}\"…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (searchState.errorMessage != null && !searchState.isLoading) {
                        item(key = "us_error") {
                            Text(
                                text = searchState.errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        }
                    }

                    val showTmdbMedia = scope == UniversalSearchScope.ALL || scope == UniversalSearchScope.NEW_TMDB
                    if (showTmdbMedia && searchState.tmdbItems.isNotEmpty()) {
                        item(key = "us_tmdb_header") {
                            UniversalSectionHeader(
                                title = "Shows, Anime & Movies (${searchState.tmdbItems.size})",
                                icon = Icons.Default.Movie,
                                accentColor = sakugaTeal()
                            )
                        }
                        items(
                            items = searchState.tmdbItems,
                            key = { "us_tmdb_${it.mediaKey}" }
                        ) { summary ->
                            val tracked = trackedMediaMap[summary.mediaKey]
                            UniversalTmdbResultCard(
                                summary = summary,
                                trackedEntity = tracked,
                                isAdding = addingKeys.contains(summary.mediaKey),
                                onOpenDetailsClick = { onOpenTmdbMediaDetails(summary) },
                                onMovieOneClickWatched = { onMovieOneClickWatched(summary) },
                                onSeriesWatchedClick = { onSeriesWatchedClick(summary) },
                                onAddWatchlist = { onAddWatchlist(summary) },
                                onOpenTrackedClick = { tracked?.let(onOpenLibraryMedia) }
                            )
                        }
                    }

                    val showFranchises = scope == UniversalSearchScope.ALL || scope == UniversalSearchScope.FRANCHISES
                    if (showFranchises && searchState.collectionResults.isNotEmpty()) {
                        item(key = "us_franchise_header") {
                            UniversalSectionHeader(
                                title = "Franchise Collections (${searchState.collectionResults.size})",
                                icon = Icons.Default.AutoAwesomeMotion,
                                accentColor = sakugaGold()
                            )
                        }
                        val collectionsToShow = if (scope == UniversalSearchScope.ALL) {
                            searchState.collectionResults.take(4)
                        } else {
                            searchState.collectionResults
                        }
                        items(
                            items = collectionsToShow,
                            key = { "us_col_${it.id}" }
                        ) { col ->
                            UniversalFranchiseCard(
                                collection = col,
                                onClick = { onOpenFranchiseCollection(col.id, col.resolvedName) }
                            )
                        }
                    }

                    val showPeople = scope == UniversalSearchScope.ALL || scope == UniversalSearchScope.PEOPLE
                    if (showPeople && searchState.peopleResults.isNotEmpty()) {
                        item(key = "us_people_header") {
                            UniversalSectionHeader(
                                title = "People & Crew (${searchState.peopleResults.size})",
                                icon = Icons.Default.Person,
                                accentColor = sakugaPink()
                            )
                        }
                        val peopleToShow = if (scope == UniversalSearchScope.ALL) {
                            searchState.peopleResults.take(5)
                        } else {
                            searchState.peopleResults
                        }
                        items(
                            items = peopleToShow,
                            key = { "us_person_${it.id}" }
                        ) { person ->
                            UniversalPersonCard(
                                person = person,
                                onClick = { onOpenPersonFilmography(person.id, person.resolvedName) }
                            )
                        }
                    }

                    val hasAnyMatch = (showLibrary && liveLibraryMatches.isNotEmpty()) ||
                        (showTmdbMedia && searchState.tmdbItems.isNotEmpty()) ||
                        (showFranchises && searchState.collectionResults.isNotEmpty()) ||
                        (showPeople && searchState.peopleResults.isNotEmpty())

                    if (!searchState.isLoading && !hasAnyMatch && searchState.errorMessage == null) {
                        item(key = "us_empty") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No results found for \"${searchState.query}\"",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UniversalSectionHeader(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = title.uppercase(Locale.US),
            style = MaterialTheme.typography.labelSmall,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            color = accentColor
        )
    }
}

@Composable
private fun UniversalTmdbResultCard(
    summary: TmdbMediaSummaryDto,
    trackedEntity: MediaEntity?,
    isAdding: Boolean,
    onOpenDetailsClick: () -> Unit,
    onMovieOneClickWatched: () -> Unit,
    onSeriesWatchedClick: () -> Unit,
    onAddWatchlist: () -> Unit,
    onOpenTrackedClick: () -> Unit
) {
    val resolvedType = runCatching { MediaType.valueOf(summary.resolvedMediaTypeBadge) }.getOrDefault(MediaType.TV)
    val isMovie = summary.isMovieCandidate
    val goldColor = sakugaGold()
    val emeraldColor = sakugaEmerald()
    val typeAccent = when (resolvedType) {
        MediaType.ANIME -> sakugaPink()
        MediaType.MOVIE -> goldColor
        MediaType.TV -> sakugaViolet()
    }

    Surface(
        shape = UiTokens.CardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clip(UiTokens.CardShape)
            .clickable { onOpenDetailsClick() }
            .testTag("universal_tmdb_card_${summary.mediaKey}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(72.dp)
                    .height(108.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                if (summary.fullPosterUrl != null) {
                    AsyncImage(
                        model = summary.fullPosterUrl,
                        contentDescription = "${summary.resolvedTitle} Poster",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    PosterFallbackGraphic(title = summary.resolvedTitle, mediaType = resolvedType)
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val meta = buildString {
                        append(resolvedType.name)
                        if (summary.resolvedYear.isNotBlank()) append(" · ${summary.resolvedYear}")
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = typeAccent
                    )
                    val score = summary.voteAverage ?: 0.0
                    if (score > 0.0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = goldColor,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = String.format(Locale.US, "%.1f", score),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                color = goldColor
                            )
                        }
                    }
                }

                Text(
                    text = summary.resolvedTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = summary.overview?.takeIf { it.isNotBlank() } ?: "Tap to inspect full details, cast & episodes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (trackedEntity != null) {
                        Surface(
                            color = sakugaTintedSurface(emeraldColor, 0.14f),
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .clickable { onOpenTrackedClick() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = emeraldColor,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = when (trackedEntity.parsedUserStatus) {
                                            UserStatus.COMPLETED -> "Completed"
                                            UserStatus.PLAN_TO_WATCH -> "In Watchlist"
                                            else -> "S${trackedEntity.currentSeason} · ${trackedEntity.watchedEpisodes}/${trackedEntity.totalEpisodes}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        color = emeraldColor
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Edit",
                                    tint = emeraldColor,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    } else {
                        if (summary.isUnreleased) {
                            UnreleasedBadge(
                                year = summary.resolvedYear,
                                compact = true,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            SakugaImpactButton(
                                text = if (isMovie) "Done" else "Track",
                                icon = Icons.Default.Add,
                                onClick = {
                                    if (isMovie) onMovieOneClickWatched() else onSeriesWatchedClick()
                                },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                isLoading = isAdding,
                                height = 34.dp,
                                cornerRadius = UiTokens.ButtonCorner,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        SakugaImpactButton(
                            text = "Watchlist",
                            icon = Icons.Default.BookmarkAdd,
                            onClick = onAddWatchlist,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            isLoading = isAdding,
                            height = 34.dp,
                            cornerRadius = 17.dp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UniversalFranchiseCard(
    collection: TmdbCollectionSummaryDto,
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(62.dp)
                    .height(92.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                val img = collection.fullPosterUrl ?: collection.fullBackdropUrl
                if (img != null) {
                    AsyncImage(
                        model = img,
                        contentDescription = collection.resolvedName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.linearGradient(listOf(CinemaGold.copy(alpha = 0.35f), ObsidianNight))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesomeMotion,
                            contentDescription = null,
                            tint = CinemaGold,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SakugaTagChip(text = "FRANCHISE", accentColor = sakugaGold())
                Text(
                    text = collection.resolvedName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = collection.overview?.takeIf { it.isNotBlank() }
                        ?: "Explore every installment in ${collection.resolvedName}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun UniversalPersonCard(
    person: TmdbPersonSearchResultDto,
    onClick: () -> Unit
) {
    val pink = sakugaPink()
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                if (person.fullProfileUrl != null) {
                    AsyncImage(
                        model = person.fullProfileUrl,
                        contentDescription = person.resolvedName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = person.resolvedName,
                        tint = pink,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                SakugaTagChip(
                    text = (person.knownForDepartment?.takeIf { it.isNotBlank() } ?: "CAST").uppercase(Locale.US),
                    accentColor = pink
                )
                Text(
                    text = person.resolvedName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (person.knownForSummary.isNotBlank()) {
                    Text(
                        text = "Known for: ${person.knownForSummary}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
