package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FilterListOff
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.LibrarySortOrder
import com.example.data.local.MediaEntity
import com.example.data.local.MediaType
import com.example.data.local.UserStatus
import com.example.data.remote.formatAirDateRelative
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.LibraryFilterState
import java.util.Locale

@Composable
fun LibraryScreen(
    allItemsCount: Int,
    filteredItems: List<MediaEntity>,
    activeSeriesUpNext: List<MediaEntity> = emptyList(),
    upcomingEpisodes: List<MediaEntity> = emptyList(),
    filterState: LibraryFilterState,
    sortOrder: LibrarySortOrder = LibrarySortOrder.RECENTLY_UPDATED,
    totalHoursWatched: Float = 0f,
    topContentPadding: Dp = 88.dp,
    compactCards: Boolean = false,
    scrollToTopTrigger: Int = 0,
    onResetPinnedOrder: () -> Unit = {},
    onSearchQueryChange: (String) -> Unit = {},
    onSortOrderChange: (LibrarySortOrder) -> Unit = {},
    onStatusFilterSelect: (UserStatus?) -> Unit,
    onMediaTypeFilterSelect: (MediaType?) -> Unit,
    onClearFilters: () -> Unit,
    onMediaClick: (MediaEntity) -> Unit,
    onIncrementEpisode: (MediaEntity) -> Unit,
    onMarkMovieWatched: (MediaEntity) -> Unit,
    onNavigateToDiscover: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var showInlineSearch by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    val showScrollToTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex >= 4 }
    }
    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0) {
            onResetPinnedOrder()
            listState.animateScrollToItem(0)
        }
    }
    val hasActiveFilter = filterState.searchQuery.isNotBlank() ||
        filterState.selectedStatus != null ||
        filterState.selectedMediaType != null
    val teal = sakugaTeal()

    Box(modifier = modifier.fillMaxSize()) {
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("library_lazy_column"),
        contentPadding = PaddingValues(
            top = topContentPadding,
            bottom = 96.dp,
            start = UiTokens.PagePadding,
            end = UiTokens.PagePadding
        ),
        verticalArrangement = Arrangement.spacedBy(if (compactCards) 10.dp else 12.dp)
    ) {
        // 1. Up Next · Active Series Strip (Pure tracker wording)
        if (!hasActiveFilter && activeSeriesUpNext.isNotEmpty()) {
            item(key = "library_up_next") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Up Next · Active Series",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${activeSeriesUpNext.size} tracking",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = teal
                        )
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(end = 4.dp)
                    ) {
                        items(activeSeriesUpNext, key = { "upnext_${it.mediaKey}" }) { series ->
                            ActiveSeriesUpNextCard(
                                media = series,
                                onCardClick = { onMediaClick(series) },
                                onLogNext = { onIncrementEpisode(series) }
                            )
                        }
                    }
                }
            }
        }

        // 2. Upcoming Air Dates Strip (only when ongoing series have future episodes)
        if (!hasActiveFilter && upcomingEpisodes.isNotEmpty()) {
            item(key = "library_upcoming") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.CalendarMonth, null, tint = teal, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Upcoming Episodes",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        upcomingEpisodes.forEach { item ->
                            val epCode = String.format(Locale.US, "S%02dE%02d", item.nextEpisodeSeason, item.nextEpisodeNumber)
                            val relDate = formatAirDateRelative(item.nextEpisodeAirDate) ?: item.nextEpisodeAirDate
                            Surface(
                                color = sakugaTintedSurface(teal, 0.14f),
                                shape = RoundedCornerShape(14.dp),
                                onClick = { onMediaClick(item) }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Column {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "$epCode · $relDate",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            color = teal
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Compact Filter & Sort Controls Row
        item(key = "library_filters_row") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val allTypes = filterState.selectedMediaType == null
                    FilterChip(
                        selected = allTypes,
                        onClick = { onMediaTypeFilterSelect(null) },
                        label = { Text("All Types") },
                        shape = UiTokens.ChipShape,
                        colors = sakugaFilterChipColors(),
                        border = sakugaFilterChipBorder(allTypes),
                        modifier = Modifier.testTag("filter_type_all")
                    )
                    MediaType.entries.forEach { type ->
                        val sel = filterState.selectedMediaType == type
                        FilterChip(
                            selected = sel,
                            onClick = { onMediaTypeFilterSelect(type) },
                            label = { Text(type.displayName) },
                            shape = UiTokens.ChipShape,
                            colors = sakugaFilterChipColors(),
                            border = sakugaFilterChipBorder(sel),
                            modifier = Modifier.testTag("filter_type_${type.name}")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val allStatuses = filterState.selectedStatus == null
                    FilterChip(
                        selected = allStatuses,
                        onClick = { onStatusFilterSelect(null) },
                        label = { Text("All Statuses") },
                        shape = UiTokens.ChipShape,
                        colors = sakugaFilterChipColors(selectedAccent = MaterialTheme.colorScheme.secondary),
                        border = sakugaFilterChipBorder(allStatuses, selectedBorderColor = MaterialTheme.colorScheme.secondary),
                        modifier = Modifier.testTag("filter_status_all")
                    )
                    UserStatus.entries.forEach { status ->
                        val sel = filterState.selectedStatus == status
                        val accent = statusColor(status)
                        FilterChip(
                            selected = sel,
                            onClick = { onStatusFilterSelect(status) },
                            label = { Text(status.displayName) },
                            shape = UiTokens.ChipShape,
                            colors = sakugaFilterChipColors(selectedAccent = accent),
                            border = sakugaFilterChipBorder(sel, selectedBorderColor = accent),
                            modifier = Modifier.testTag("filter_status_${status.name}")
                        )
                    }
                }
            }
        }

        // 4. Inline Search Field (togglable)
        item(key = "library_summary_sort_header") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val hoursSuffix = if (totalHoursWatched > 0f) {
                        " · ${String.format(Locale.US, "%.0f", totalHoursWatched)}h"
                    } else ""
                    Text(
                        text = "${filteredItems.size} of $allItemsCount$hoursSuffix",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (hasActiveFilter) {
                            TextButton(
                                onClick = {
                                    showInlineSearch = false
                                    onClearFilters()
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("reset_library_filters_button")
                            ) {
                                Icon(Icons.Default.FilterListOff, null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Reset", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        IconButton(onClick = { showInlineSearch = !showInlineSearch }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Default.Search, "Filter library", tint = if (showInlineSearch || filterState.searchQuery.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                        Box {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(10.dp),
                                onClick = { showSortMenu = true }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.Sort, "Sort library", modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(sortOrder.displayName, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                                LibrarySortOrder.entries.forEach { order ->
                                    DropdownMenuItem(
                                        text = { Text(order.displayName) },
                                        leadingIcon = {
                                            if (order == sortOrder) Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary)
                                        },
                                        onClick = {
                                            showSortMenu = false
                                            onSortOrderChange(order)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = showInlineSearch || filterState.searchQuery.isNotBlank()) {
                    OutlinedTextField(
                        value = filterState.searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = { Text("Filter by title, genre, cast, or notes…") },
                        leadingIcon = { Icon(Icons.Default.Search, null, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            if (filterState.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(Icons.Default.Clear, "Clear filter", modifier = Modifier.size(18.dp))
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 5. Empty State OR Tracked Items List
        if (filteredItems.isEmpty()) {
            item(key = "library_empty_view") {
                Surface(
                    shape = UiTokens.CardShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(28.dp)
                    ) {
                        CinemaVaultHeroIllustration()
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = if (allItemsCount == 0) stringResource(R.string.empty_library_title) else "No Matching Titles",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (allItemsCount == 0) {
                                "Discover series, anime, and films on TMDB to start logging episodes, scores, and personal notes."
                            } else {
                                "Adjust your filters or tap Search below to find new titles."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        if (allItemsCount == 0) {
                            SakugaImpactButton(
                                text = "Explore Catalog",
                                icon = Icons.Default.Explore,
                                onClick = onNavigateToDiscover,
                                height = 46.dp,
                                cornerRadius = 23.dp,
                                modifier = Modifier.width(210.dp).testTag("empty_library_discover_button")
                            )
                        } else {
                            SakugaImpactButton(
                                text = "Show All $allItemsCount Titles",
                                onClick = {
                                    showInlineSearch = false
                                    onClearFilters()
                                },
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                height = 44.dp,
                                cornerRadius = 22.dp,
                                modifier = Modifier.width(210.dp)
                            )
                        }
                    }
                }
            }
        } else {
            items(items = filteredItems, key = { it.mediaKey }, contentType = { "library_card" }) { media ->
                ExpressiveLibraryCard(
                    media = media,
                    compact = compactCards,
                    onCardClick = { onMediaClick(media) },
                    onIncrementEpisode = { onIncrementEpisode(media) },
                    onMarkMovieWatched = { onMarkMovieWatched(media) },
                    modifier = Modifier.animateItem()
                )
            }
        }
    }

    AnimatedVisibility(
        visible = showScrollToTop,
        enter = fadeIn() + scaleIn(),
        exit = fadeOut() + scaleOut(),
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(end = 16.dp, bottom = 92.dp)
    ) {
        SmallFloatingActionButton(
            onClick = {
                onResetPinnedOrder()
                coroutineScope.launch { listState.animateScrollToItem(0) }
            },
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shape = CircleShape,
            modifier = Modifier.testTag("library_scroll_to_top_fab")
        ) {
            Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Scroll to top")
        }
    }
    }
}

@Composable
private fun ActiveSeriesUpNextCard(
    media: MediaEntity,
    onCardClick: () -> Unit,
    onLogNext: () -> Unit
) {
    val teal = sakugaTeal()
    val emerald = sakugaEmerald()
    val imgUrl = media.fullNextEpisodeStillUrl ?: media.fullBackdropUrl ?: media.fullPosterUrl
    val canLog = media.totalEpisodes <= 0 || media.watchedEpisodes < media.totalEpisodes

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .width(248.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onCardClick)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                if (imgUrl != null) {
                    AsyncImage(
                        model = imgUrl,
                        contentDescription = media.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    PosterFallbackGraphic(media.title, media.parsedMediaType)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                )
                Text(
                    text = media.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val subtitle = if (media.hasUpcomingEpisode) {
                        String.format(Locale.US, "S%02d·E%02d · %s", media.nextEpisodeSeason, media.nextEpisodeNumber, media.nextEpisodeTitle)
                    } else {
                        "S${media.currentSeason} · Ep ${media.watchedEpisodes}/${media.totalEpisodes.coerceAtLeast(1)}"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    SakugaProgressBar(progress = media.progressFraction, fillColor = teal, height = 4.dp)
                }
                if (canLog) {
                    Surface(
                        color = sakugaTintedSurface(emerald, 0.2f),
                        shape = CircleShape,
                        onClick = onLogNext,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Check, "Log next episode", tint = emerald, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
