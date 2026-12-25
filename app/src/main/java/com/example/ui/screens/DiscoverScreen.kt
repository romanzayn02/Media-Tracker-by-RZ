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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TheaterComedy
import androidx.compose.material.icons.filled.ThumbDownOffAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.MediaEntity
import com.example.data.local.MediaType
import com.example.data.local.UserStatus
import com.example.data.remote.GeminiRecommendationService
import com.example.data.remote.TmdbMediaSummaryDto
import com.example.data.repository.DiscoverCategory
import com.example.data.repository.DiscoverSortOption
import com.example.data.repository.ForYouFilter
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.AiPicksUiState
import com.example.ui.viewmodel.DiscoverUiState
import java.util.Locale

@Composable
fun DiscoverScreen(
    discoverState: DiscoverUiState,
    aiPicksState: AiPicksUiState = AiPicksUiState(),
    hasGeminiKey: Boolean = false,
    trackedMediaMap: Map<String, MediaEntity>,
    topContentPadding: Dp = 88.dp,
    posterGridMode: Boolean = false,
    scrollToTopTrigger: Int = 0,
    onTogglePosterGridMode: (Boolean) -> Unit = {},
    onSelectCategory: (DiscoverCategory) -> Unit,
    onSelectForYouFilter: (ForYouFilter) -> Unit = {},
    onSelectSort: (DiscoverSortOption) -> Unit,
    onToggleHideTracked: () -> Unit = {},
    onToggleHideDocsAndTalk: () -> Unit = {},
    onToggleHideKidsAndFamily: () -> Unit = {},
    onDismissRecommendation: (TmdbMediaSummaryDto) -> Unit = {},
    onShuffleForYou: () -> Unit,
    onRefreshFeed: () -> Unit,
    onLoadNextPage: () -> Unit,
    onAiMoodPromptChange: (String) -> Unit = {},
    onGenerateAiPicks: (String) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenMediaDetails: (TmdbMediaSummaryDto) -> Unit = {},
    onMovieOneClickWatched: (TmdbMediaSummaryDto) -> Unit,
    onSeriesWatchedClick: (TmdbMediaSummaryDto) -> Unit,
    onAddWatchlist: (TmdbMediaSummaryDto) -> Unit,
    onOpenTrackedMedia: (MediaEntity) -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var showFilterMenu by remember { mutableStateOf(false) }
    val showScrollToTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex >= 4 }
    }
    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0) {
            listState.animateScrollToItem(0)
        }
    }

    val emerald = sakugaEmerald()
    val gold = sakugaGold()
    val primary = MaterialTheme.colorScheme.primary
    val isAiTab = discoverState.selectedCategory == DiscoverCategory.AI_PICKS
    val activeItems = if (isAiTab) aiPicksState.items else discoverState.items
    val isLoading = if (isAiTab) aiPicksState.isLoading else discoverState.isLoading
    val errorMsg = if (isAiTab) aiPicksState.errorMessage else discoverState.errorMessage

    val shouldLoadMore by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val total = layoutInfo.totalItemsCount
            val last = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && last >= (total - 4)
        }
    }

    LaunchedEffect(shouldLoadMore, discoverState.canLoadMore, discoverState.currentPage, isAiTab) {
        if (!isAiTab && shouldLoadMore && discoverState.canLoadMore) onLoadNextPage()
    }

    Box(modifier = modifier.fillMaxSize()) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().testTag("discover_lazy_column"),
        contentPadding = PaddingValues(top = topContentPadding, bottom = 96.dp, start = UiTokens.PagePadding, end = UiTokens.PagePadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Streamlined Row 1: Category Pills
        item(key = "discover_categories") {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DiscoverCategory.entries.forEach { category ->
                    val sel = discoverState.selectedCategory == category
                    val accent = if (category == DiscoverCategory.AI_PICKS) gold else primary
                    FilterChip(
                        selected = sel,
                        onClick = { onSelectCategory(category) },
                        label = { Text(category.title) },
                        leadingIcon = { Icon(categoryIcon(category), null, Modifier.size(16.dp)) },
                        shape = UiTokens.ChipShape,
                        colors = sakugaFilterChipColors(selectedAccent = accent),
                        border = sakugaFilterChipBorder(sel, selectedBorderColor = accent),
                        modifier = Modifier.testTag("discover_cat_${category.name}")
                    )
                }
            }
        }

        // Streamlined Row 2: Compact Contextual Controls (ForYou filter OR Sort + Filter Menu + View Toggle + Shuffle)
        item(key = "discover_compact_toolbar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (discoverState.selectedCategory == DiscoverCategory.FOR_YOU) {
                        ForYouFilter.entries.forEach { f ->
                            val sel = discoverState.forYouFilter == f
                            FilterChip(
                                selected = sel,
                                onClick = { onSelectForYouFilter(f) },
                                label = { Text(f.label, style = MaterialTheme.typography.labelMedium) },
                                shape = RoundedCornerShape(10.dp),
                                colors = sakugaFilterChipColors(selectedAccent = primary),
                                border = sakugaFilterChipBorder(sel)
                            )
                        }
                    } else if (discoverState.selectedCategory.supportsSort) {
                        DiscoverSortOption.entries.forEach { opt ->
                            val sel = discoverState.selectedSort == opt
                            FilterChip(
                                selected = sel,
                                onClick = { onSelectSort(opt) },
                                label = { Text(opt.displayName, style = MaterialTheme.typography.labelMedium) },
                                shape = RoundedCornerShape(10.dp),
                                colors = sakugaFilterChipColors(selectedAccent = primary),
                                border = sakugaFilterChipBorder(sel)
                            )
                        }
                    } else {
                        Text(
                            text = if (isAiTab) "Gemini · ${aiPicksState.activeModelUsed}" else discoverState.selectedCategory.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    // Filter dropdown button
                    Box {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = CircleShape,
                            onClick = { showFilterMenu = true },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Tune, "Filters", modifier = Modifier.size(17.dp))
                            }
                        }
                        DropdownMenu(expanded = showFilterMenu, onDismissRequest = { showFilterMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Hide Titles in Library") },
                                leadingIcon = { if (discoverState.hideTrackedItems) Icon(Icons.Default.Check, null, tint = emerald) },
                                onClick = { showFilterMenu = false; onToggleHideTracked() }
                            )
                            DropdownMenuItem(
                                text = { Text("Hide Docs, Talk & Reality") },
                                leadingIcon = { if (discoverState.hideDocsAndTalkShows) Icon(Icons.Default.Check, null, tint = emerald) },
                                onClick = { showFilterMenu = false; onToggleHideDocsAndTalk() }
                            )
                            DropdownMenuItem(
                                text = { Text("Hide Kids & Family Cartoons") },
                                leadingIcon = { if (discoverState.hideKidsAndFamily) Icon(Icons.Default.Check, null, tint = emerald) },
                                onClick = { showFilterMenu = false; onToggleHideKidsAndFamily() }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Open Filter Settings") },
                                leadingIcon = { Icon(Icons.Default.Settings, null, modifier = Modifier.size(18.dp)) },
                                onClick = { showFilterMenu = false; onOpenSettings() }
                            )
                        }
                    }

                    // List / Grid toggle
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = CircleShape,
                        onClick = { onTogglePosterGridMode(!posterGridMode) },
                        modifier = Modifier.size(34.dp).testTag("discover_toggle_view_mode")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (posterGridMode) Icons.Default.ViewAgenda else Icons.Default.GridView,
                                contentDescription = "Toggle grid or list view",
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }

                    if (discoverState.selectedCategory == DiscoverCategory.FOR_YOU) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = CircleShape,
                            onClick = onShuffleForYou,
                            modifier = Modifier.size(34.dp).testTag("shuffle_for_you_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Shuffle, "Shuffle recommendations", tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(17.dp))
                            }
                        }
                    } else if (!isAiTab) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = CircleShape,
                            onClick = onRefreshFeed,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Refresh, "Refresh feed", modifier = Modifier.size(17.dp))
                            }
                        }
                    }
                }
            }
        }

        // Gemini AI Picks Prompt Box (only on AI Picks tab)
        if (isAiTab) {
            item(key = "ai_picks_controls") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = UiTokens.CardShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(UiTokens.CardPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (!hasGeminiKey) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Gemini API Key Needed", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("Add your Google AI Studio key in Settings to generate tailored picks.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                SakugaImpactButton(
                                    text = "Settings",
                                    onClick = onOpenSettings,
                                    height = 38.dp,
                                    cornerRadius = UiTokens.ButtonCorner
                                )
                            }
                        } else {
                            OutlinedTextField(
                                value = aiPicksState.moodPrompt,
                                onValueChange = onAiMoodPromptChange,
                                placeholder = { Text("Describe a mood (e.g., Dark realistic crime thriller)") },
                                singleLine = true,
                                trailingIcon = {
                                    if (aiPicksState.moodPrompt.isNotBlank()) {
                                        IconButton(onClick = { onAiMoodPromptChange("") }) {
                                            Icon(Icons.Default.Clear, "Clear", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                },
                                shape = UiTokens.ButtonShape,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    focusedBorderColor = primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                GeminiRecommendationService.MOOD_PRESETS.forEach { preset ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = UiTokens.ChipShape,
                                        onClick = {
                                            onAiMoodPromptChange(preset)
                                            onGenerateAiPicks(preset)
                                        }
                                    ) {
                                        Text(preset, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                                    }
                                }
                            }
                            SakugaImpactButton(
                                text = if (aiPicksState.isLoading) "Generating…" else "Generate AI Picks",
                                icon = Icons.Default.AutoAwesome,
                                isLoading = aiPicksState.isLoading,
                                onClick = { onGenerateAiPicks(aiPicksState.moodPrompt) },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                height = 42.dp,
                                cornerRadius = UiTokens.ButtonCorner,
                                modifier = Modifier.fillMaxWidth()
                            )
                            aiPicksState.tasteSummary?.takeIf { it.isNotBlank() }?.let { summary ->
                                Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // Transient Feedback Banner
        if (discoverState.bannerMessage != null) {
            item(key = "discover_banner") {
                Surface(
                    color = sakugaTintedSurface(emerald, 0.16f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Check, null, tint = emerald, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(discoverState.bannerMessage, style = MaterialTheme.typography.labelLarge, color = emerald)
                        }
                        IconButton(onClick = onDismissBanner, modifier = Modifier.size(26.dp)) {
                            Icon(Icons.Default.Close, "Dismiss", tint = emerald, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // Main Feed Content
        when {
            isLoading && activeItems.isEmpty() -> {
                item(key = "loading") {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 56.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Text(
                                text = if (isAiTab) "Gemini is analyzing your library & verifying on TMDB…"
                                else if (discoverState.selectedCategory == DiscoverCategory.FOR_YOU) "Finding picks matching your library…"
                                else "Loading catalog…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            errorMsg != null && activeItems.isEmpty() -> {
                item(key = "error") {
                    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = UiTokens.CardShape, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Unable to Load", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                            Text(errorMsg, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            SakugaImpactButton(text = "Retry", icon = Icons.Default.Refresh, onClick = onRefreshFeed, height = 40.dp, cornerRadius = UiTokens.ButtonCorner, modifier = Modifier.width(140.dp))
                        }
                    }
                }
            }

            activeItems.isEmpty() -> {
                item(key = "empty") {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = if (isAiTab) "Pick a mood above or tap Generate AI Picks." else "No titles match your current filters.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            else -> {
                if (posterGridMode) {
                    val rows = activeItems.chunked(3)
                    items(rows, key = { row -> "grid_" + row.joinToString("_") { it.mediaKey } }) { rowItems ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            rowItems.forEach { dto ->
                                val tracked = trackedMediaMap[dto.mediaKey]
                                val isAdding = discoverState.addingKeys.contains(dto.mediaKey)
                                DiscoverPosterGridTile(
                                    summary = dto,
                                    trackedEntity = tracked,
                                    isAdding = isAdding,
                                    onOpenDetailsClick = { onOpenMediaDetails(dto) },
                                    onMovieOneClickWatched = { onMovieOneClickWatched(dto) },
                                    onSeriesWatchedClick = { onSeriesWatchedClick(dto) },
                                    onOpenTrackedClick = { tracked?.let(onOpenTrackedMedia) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(3 - rowItems.size) { Spacer(modifier = Modifier.weight(1f)) }
                        }
                    }
                } else {
                    items(activeItems, key = { it.mediaKey }) { dto ->
                        val tracked = trackedMediaMap[dto.mediaKey]
                        val isAdding = discoverState.addingKeys.contains(dto.mediaKey)
                        TmdbDiscoverCard(
                            summary = dto,
                            trackedEntity = tracked,
                            isAdding = isAdding,
                            showDismiss = discoverState.selectedCategory == DiscoverCategory.FOR_YOU || isAiTab,
                            onDismissClick = { onDismissRecommendation(dto) },
                            onOpenDetailsClick = { onOpenMediaDetails(dto) },
                            onMovieOneClickWatched = { onMovieOneClickWatched(dto) },
                            onSeriesWatchedClick = { onSeriesWatchedClick(dto) },
                            onAddWatchlist = { onAddWatchlist(dto) },
                            onOpenTrackedClick = { tracked?.let(onOpenTrackedMedia) }
                        )
                    }
                }

                if (!isAiTab) {
                    item(key = "load_more_footer") {
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                            when {
                                discoverState.isLoadingMore -> CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                                discoverState.canLoadMore -> SakugaImpactButton(
                                    text = "Load More",
                                    onClick = onLoadNextPage,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    height = 40.dp,
                                    cornerRadius = 20.dp,
                                    modifier = Modifier.width(150.dp)
                                )
                            }
                        }
                    }
                }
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
            onClick = { coroutineScope.launch { listState.animateScrollToItem(0) } },
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shape = CircleShape,
            modifier = Modifier.testTag("discover_scroll_to_top_fab")
        ) {
            Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Scroll to top")
        }
    }
    }
}

private fun categoryIcon(category: DiscoverCategory): ImageVector = when (category) {
    DiscoverCategory.FOR_YOU -> Icons.Default.AutoAwesome
    DiscoverCategory.AI_PICKS -> Icons.Default.Psychology
    DiscoverCategory.TRENDING_NOW -> Icons.Default.LocalFireDepartment
    DiscoverCategory.TOP_RATED -> Icons.Default.EmojiEvents
    DiscoverCategory.POPULAR_MOVIES -> Icons.Default.Movie
    DiscoverCategory.SCI_FI -> Icons.Default.Public
    DiscoverCategory.MYSTERY -> Icons.Default.Psychology
    DiscoverCategory.ANIME_HUB -> Icons.Default.Animation
    DiscoverCategory.ACCLAIMED_DRAMA -> Icons.Default.TheaterComedy
    DiscoverCategory.ACTION_CRIME -> Icons.Default.LocalPolice
    DiscoverCategory.CURRENTLY_AIRING -> Icons.Default.LiveTv
}

@Composable
private fun DiscoverPosterGridTile(
    summary: TmdbMediaSummaryDto,
    trackedEntity: MediaEntity?,
    isAdding: Boolean,
    onOpenDetailsClick: () -> Unit,
    onMovieOneClickWatched: () -> Unit,
    onSeriesWatchedClick: () -> Unit,
    onOpenTrackedClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val resolvedType = runCatching { MediaType.valueOf(summary.resolvedMediaTypeBadge) }.getOrDefault(MediaType.TV)
    val isMovie = summary.isMovieCandidate
    val emerald = sakugaEmerald()
    val isTracked = trackedEntity != null

    Box(
        modifier = modifier
            .aspectRatio(0.67f)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onOpenDetailsClick)
            .testTag("discover_grid_tile_${summary.mediaKey}")
    ) {
        if (summary.fullPosterUrl != null) {
            AsyncImage(summary.fullPosterUrl, summary.resolvedTitle, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            PosterFallbackGraphic(summary.resolvedTitle, resolvedType)
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp)
                .align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))))
        )

        val score = summary.voteAverage ?: 0.0
        if (score > 0.0) {
            Surface(
                color = Color.Black.copy(alpha = 0.7f),
                shape = RoundedCornerShape(7.dp),
                modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)) {
                    Icon(Icons.Default.Star, null, tint = CinemaGold, modifier = Modifier.size(10.dp))
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(String.format(Locale.US, "%.1f", score), style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = CinemaGold)
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(40.dp)
                .clickable(enabled = !isAdding) {
                    when {
                        isTracked -> onOpenTrackedClick()
                        summary.isUnreleased -> onOpenDetailsClick()
                        isMovie -> onMovieOneClickWatched()
                        else -> onSeriesWatchedClick()
                    }
                }
                .padding(5.dp),
            contentAlignment = Alignment.TopEnd
        ) {
            Surface(
                color = if (isTracked) emerald else Color.Black.copy(alpha = 0.7f),
                shape = CircleShape,
                modifier = Modifier.size(28.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    when {
                        isAdding -> CircularProgressIndicator(Modifier.size(13.dp), strokeWidth = 2.dp, color = Color.White)
                        summary.isUnreleased && !isTracked -> Icon(Icons.Default.Schedule, "Unreleased", tint = CinemaGold, modifier = Modifier.size(14.dp))
                        else -> Icon(Icons.Default.Check, if (isTracked) "In library" else "Mark completed", tint = if (isTracked) Color(0xFF062015) else Color.White, modifier = Modifier.size(15.dp))
                    }
                }
            }
        }

        Column(modifier = Modifier.align(Alignment.BottomStart).padding(7.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(summary.resolvedTitle, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("${resolvedType.name} · ${summary.resolvedYear}", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = Color.White.copy(alpha = 0.8f), maxLines = 1)
        }
    }
}

@Composable
private fun TmdbDiscoverCard(
    summary: TmdbMediaSummaryDto,
    trackedEntity: MediaEntity?,
    isAdding: Boolean,
    showDismiss: Boolean,
    onDismissClick: () -> Unit,
    onOpenDetailsClick: () -> Unit,
    onMovieOneClickWatched: () -> Unit,
    onSeriesWatchedClick: () -> Unit,
    onAddWatchlist: () -> Unit,
    onOpenTrackedClick: () -> Unit
) {
    val resolvedType = runCatching { MediaType.valueOf(summary.resolvedMediaTypeBadge) }.getOrDefault(MediaType.TV)
    val isMovie = summary.isMovieCandidate
    val gold = sakugaGold()
    val emerald = sakugaEmerald()

    Surface(
        shape = UiTokens.CardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clip(UiTokens.CardShape)
            .clickable(onClick = onOpenDetailsClick)
            .testTag("discover_card_${summary.mediaKey}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            summary.recommendationReason?.takeIf { it.isNotBlank() }?.let { reason ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(sakugaTintedSurface(MaterialTheme.colorScheme.primary, 0.1f))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.AutoAwesome, null, tint = gold, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(reason, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (showDismiss && trackedEntity == null) {
                        Icon(
                            imageVector = Icons.Default.ThumbDownOffAlt,
                            contentDescription = "Not interested",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onDismissClick)
                                .padding(3.dp)
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .width(84.dp)
                        .height(126.dp)
                        .clip(UiTokens.PosterShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    if (summary.fullPosterUrl != null) {
                        AsyncImage(summary.fullPosterUrl, summary.resolvedTitle, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        PosterFallbackGraphic(summary.resolvedTitle, resolvedType)
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${resolvedType.name} · ${summary.resolvedYear}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val score = summary.voteAverage ?: 0.0
                        if (score > 0.0) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Star, null, tint = gold, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(String.format(Locale.US, "%.1f", score), style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, color = gold)
                            }
                        }
                    }

                    Text(summary.resolvedTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)

                    val genres = summary.resolvedGenreNames
                    if (genres.isNotEmpty()) {
                        Text(genres.take(3).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    Text(
                        text = summary.overview?.takeIf { it.isNotBlank() } ?: "Tap to view details, cast & episodes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (trackedEntity != null) {
                            Surface(
                                color = sakugaTintedSurface(emerald, 0.16f),
                                shape = RoundedCornerShape(18.dp),
                                onClick = onOpenTrackedClick,
                                modifier = Modifier.weight(1f).height(34.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                                    Icon(Icons.Default.CheckCircle, null, tint = emerald, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = when (trackedEntity.parsedUserStatus) {
                                            UserStatus.COMPLETED -> "Completed"
                                            UserStatus.PLAN_TO_WATCH -> "In Watchlist"
                                            else -> "S${trackedEntity.currentSeason} · ${trackedEntity.watchedEpisodes}/${trackedEntity.totalEpisodes} Ep"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = emerald,
                                        maxLines = 1
                                    )
                                }
                            }
                        } else {
                            if (summary.isUnreleased) {
                                UnreleasedBadge(year = summary.resolvedYear, compact = true, modifier = Modifier.weight(1f).height(34.dp))
                            } else {
                                SakugaImpactButton(
                                    text = if (isMovie) "Done" else "Track",
                                    icon = Icons.Default.Add,
                                    isLoading = isAdding,
                                    onClick = { if (isMovie) onMovieOneClickWatched() else onSeriesWatchedClick() },
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    height = 34.dp,
                                    cornerRadius = UiTokens.ButtonCorner,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            SakugaImpactButton(
                                text = "Watchlist",
                                icon = Icons.Default.BookmarkAdd,
                                isLoading = isAdding,
                                onClick = onAddWatchlist,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                height = 34.dp,
                                cornerRadius = UiTokens.ButtonCorner,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}
