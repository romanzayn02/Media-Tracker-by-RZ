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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesomeMotion
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.local.MediaEntity
import com.example.data.local.MediaType
import com.example.data.local.UserStatus
import com.example.data.remote.TmdbMediaSummaryDto
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.FranchiseDetailUiState
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FranchiseCollectionSheet(
    franchiseState: FranchiseDetailUiState,
    trackedMediaMap: Map<String, MediaEntity>,
    onDismiss: () -> Unit,
    onBackOrDismiss: () -> Unit = onDismiss,
    onInstallmentClick: (TmdbMediaSummaryDto) -> Unit,
    onQuickTrackInstallment: (TmdbMediaSummaryDto) -> Unit
) {
    var chronologicalOrder by remember(franchiseState.collectionId) { mutableStateOf(true) }

    val sortedParts = remember(franchiseState.parts, chronologicalOrder) {
        if (chronologicalOrder) {
            franchiseState.parts.sortedBy { it.resolvedReleaseDateSortable.ifEmpty { "9999-99-99" } }
        } else {
            franchiseState.parts.sortedByDescending { it.resolvedReleaseDateSortable }
        }
    }

    val loggedCount = remember(franchiseState.parts, trackedMediaMap) {
        franchiseState.parts.count { part ->
            val tracked = trackedMediaMap[part.mediaKey]
            tracked != null && (tracked.parsedUserStatus == UserStatus.COMPLETED || tracked.watchedEpisodes > 0)
        }
    }
    val totalCount = franchiseState.parts.size.coerceAtLeast(1)
    val completionFraction = if (franchiseState.parts.isNotEmpty()) {
        (loggedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val gold = sakugaGold()
    val emerald = sakugaEmerald()
    val teal = sakugaTeal()

    NonSwipeableModalSheet(
        onDismissRequest = onBackOrDismiss,
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.testTag("franchise_collection_sheet")
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 56.dp),
            verticalArrangement = Arrangement.spacedBy(UiTokens.SectionSpacing)
        ) {
            // 1. Hero Header
            item(key = "franchise_hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                ) {
                    val heroImage = franchiseState.backdropUrl ?: franchiseState.posterUrl
                        ?: franchiseState.parts.firstOrNull()?.fullBackdropUrl
                        ?: franchiseState.parts.firstOrNull()?.fullPosterUrl
                    if (heroImage != null) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(heroImage)
                                .crossfade(true)
                                .build(),
                            contentDescription = franchiseState.collectionName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        PosterFallbackGraphic(
                            title = franchiseState.collectionName,
                            mediaType = MediaType.MOVIE
                        )
                    }

                    val heroFadeColor = MaterialTheme.colorScheme.background
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.0f to Color.Black.copy(alpha = 0.55f),
                                        0.45f to Color.Black.copy(alpha = 0.25f),
                                        0.85f to heroFadeColor.copy(alpha = 0.90f),
                                        1.0f to heroFadeColor
                                    )
                                )
                            )
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.55f),
                            shape = CircleShape,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { onBackOrDismiss() }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Back",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close Franchise Collection",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SakugaTagChip(
                            text = "FRANCHISE COLLECTION",
                            accentColor = CinemaGold
                        )

                        Text(
                            text = franchiseState.collectionName,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (!franchiseState.isLoading && franchiseState.parts.isNotEmpty()) {
                            Text(
                                text = "${franchiseState.parts.size} Installments · $loggedCount Logged",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = teal,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // 2. Progress & Sort
            item(key = "franchise_progress_and_overview") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!franchiseState.isLoading && franchiseState.parts.isNotEmpty()) {
                        val barAccent = if (loggedCount == franchiseState.parts.size) emerald else teal
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Collection Progress",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "$loggedCount / ${franchiseState.parts.size} (${(completionFraction * 100).toInt()}%)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = barAccent
                                    )
                                }
                                SakugaProgressBar(
                                    progress = completionFraction,
                                    fillColor = barAccent,
                                    height = 8.dp
                                )
                            }
                        }
                    }

                    val overview = franchiseState.overview?.trim().orEmpty()
                    if (overview.isNotBlank()) {
                        Text(
                            text = overview,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (franchiseState.parts.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = chronologicalOrder,
                                onClick = { chronologicalOrder = true },
                                label = { Text("Release Order (Oldest → Newest)") },
                                leadingIcon = if (chronologicalOrder) {
                                    { Icon(Icons.Default.Check, null, modifier = Modifier.size(15.dp)) }
                                } else null,
                                colors = sakugaFilterChipColors(selectedAccent = gold),
                                border = sakugaFilterChipBorder(selected = chronologicalOrder, selectedBorderColor = gold)
                            )
                            FilterChip(
                                selected = !chronologicalOrder,
                                onClick = { chronologicalOrder = false },
                                label = { Text("Newest First") },
                                leadingIcon = if (!chronologicalOrder) {
                                    { Icon(Icons.Default.Check, null, modifier = Modifier.size(15.dp)) }
                                } else null,
                                colors = sakugaFilterChipColors(selectedAccent = sakugaViolet()),
                                border = sakugaFilterChipBorder(selected = !chronologicalOrder, selectedBorderColor = sakugaViolet())
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                }
            }

            // 3. Loading / Error / Installment List
            when {
                franchiseState.isLoading -> {
                    item(key = "franchise_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 42.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = gold)
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Loading ${franchiseState.collectionName}…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                franchiseState.errorMessage != null -> {
                    item(key = "franchise_error") {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                        ) {
                            Text(
                                text = franchiseState.errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }

                else -> {
                    itemsIndexed(
                        items = sortedParts,
                        key = { _, item -> item.mediaKey }
                    ) { idx, part ->
                        val tracked = trackedMediaMap[part.mediaKey]
                        val displayNumber = if (chronologicalOrder) idx + 1 else sortedParts.size - idx
                        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                            FranchiseInstallmentRowCard(
                                number = displayNumber,
                                part = part,
                                trackedEntity = tracked,
                                onCardClick = { onInstallmentClick(part) },
                                onQuickTrack = { onQuickTrackInstallment(part) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FranchiseInstallmentRowCard(
    number: Int,
    part: TmdbMediaSummaryDto,
    trackedEntity: MediaEntity?,
    onCardClick: () -> Unit,
    onQuickTrack: () -> Unit
) {
    val resolvedType = runCatching {
        MediaType.valueOf(part.resolvedMediaTypeBadge)
    }.getOrDefault(MediaType.MOVIE)
    val emerald = sakugaEmerald()
    val gold = sakugaGold()

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = UiTokens.CardShape,
        modifier = Modifier
            .fillMaxWidth()
            .clip(UiTokens.CardShape)
            .clickable { onCardClick() }
            .testTag("franchise_part_${part.mediaKey}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(64.dp)
                    .height(96.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                if (part.fullPosterUrl != null) {
                    AsyncImage(
                        model = part.fullPosterUrl,
                        contentDescription = part.resolvedTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    PosterFallbackGraphic(
                        title = part.resolvedTitle,
                        mediaType = resolvedType
                    )
                }

                Surface(
                    color = Color.Black.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(bottomEnd = 10.dp),
                    modifier = Modifier.align(Alignment.TopStart)
                ) {
                    Text(
                        text = "#$number",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = CinemaGold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    MediaTypeBadge(mediaType = resolvedType)

                    Text(
                        text = part.resolvedYear,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )

                    val score = part.voteAverage ?: 0.0
                    if (score > 0.0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = gold,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = String.format(Locale.US, "%.1f", score),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                color = gold
                            )
                        }
                    }
                }

                Text(
                    text = part.resolvedTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = part.overview?.takeIf { it.isNotBlank() } ?: "Installment #$number of the collection.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            if (trackedEntity != null) {
                Surface(
                    color = sakugaTintedSurface(emerald, 0.16f),
                    shape = CircleShape
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = emerald,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (trackedEntity.parsedUserStatus == UserStatus.COMPLETED) {
                                "Completed"
                            } else {
                                trackedEntity.parsedUserStatus.displayName
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = emerald
                        )
                    }
                }
            } else if (part.isUnreleased) {
                UnreleasedBadge(
                    year = part.resolvedYear.takeIf { it != "TBA" }.orEmpty(),
                    compact = true
                )
            } else {
                SakugaImpactButton(
                    text = if (part.isMovieCandidate) "Done" else "Track",
                    icon = Icons.Default.Add,
                    onClick = onQuickTrack,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    height = 36.dp,
                    cornerRadius = UiTokens.ButtonCorner,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        }
    }
}

/**
 * Reusable Franchise / Collection horizontal carousel displayed inside UnifiedMediaDetailSheet.
 */
@Composable
fun FranchiseCarouselSection(
    franchiseName: String,
    franchiseCollectionId: Int?,
    franchiseItems: List<TmdbMediaSummaryDto>,
    currentMediaId: Int,
    trackedMediaMap: Map<String, MediaEntity> = emptyMap(),
    onOpenFullCollection: ((collectionId: Int, collectionName: String) -> Unit)? = null,
    onFranchiseItemClick: (TmdbMediaSummaryDto) -> Unit
) {
    if (franchiseItems.isEmpty()) return

    val gold = sakugaGold()
    val emerald = sakugaEmerald()
    val teal = sakugaTeal()

    val loggedInFranchise = remember(franchiseItems, trackedMediaMap) {
        franchiseItems.count { item ->
            val tracked = trackedMediaMap[item.mediaKey]
            tracked != null && (tracked.parsedUserStatus == UserStatus.COMPLETED || tracked.watchedEpisodes > 0)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesomeMotion,
                        contentDescription = null,
                        tint = gold,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = franchiseName.ifBlank { "Franchise & Spin-Offs" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${franchiseItems.size} Titles" +
                        if (trackedMediaMap.isNotEmpty()) " · $loggedInFranchise Logged" else " · Release order",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = teal,
                    fontWeight = FontWeight.Medium
                )
            }

            if (franchiseCollectionId != null && onOpenFullCollection != null) {
                TextButton(onClick = { onOpenFullCollection(franchiseCollectionId, franchiseName) }) {
                    Text("View All")
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            franchiseItems.forEachIndexed { index, item ->
                val isCurrent = item.id == currentMediaId
                val isLogged = trackedMediaMap[item.mediaKey]?.let {
                    it.parsedUserStatus == UserStatus.COMPLETED || it.watchedEpisodes > 0
                } == true
                val itemType = runCatching {
                    MediaType.valueOf(item.resolvedMediaTypeBadge)
                }.getOrDefault(MediaType.MOVIE)

                Surface(
                    color = if (isCurrent) {
                        sakugaTintedSurface(gold, 0.16f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .width(136.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            if (!isCurrent) {
                                onFranchiseItemClick(item)
                            } else if (franchiseCollectionId != null && onOpenFullCollection != null) {
                                onOpenFullCollection(franchiseCollectionId, franchiseName)
                            }
                        }
                        .testTag("franchise_carousel_item_${item.mediaKey}")
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(182.dp)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        ) {
                            if (item.fullPosterUrl != null) {
                                AsyncImage(
                                    model = item.fullPosterUrl,
                                    contentDescription = item.resolvedTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                PosterFallbackGraphic(
                                    title = item.resolvedTitle,
                                    mediaType = itemType
                                )
                            }

                            Surface(
                                color = Color.Black.copy(alpha = 0.78f),
                                shape = RoundedCornerShape(bottomEnd = 8.dp),
                                modifier = Modifier.align(Alignment.TopStart)
                            ) {
                                Text(
                                    text = "#${index + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = CinemaGold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }

                            if (isLogged) {
                                Surface(
                                    color = emerald,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(22.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Logged",
                                            tint = Color.Black,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            } else if (isCurrent) {
                                Surface(
                                    color = CinemaGold,
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                ) {
                                    Text(
                                        text = "OPEN",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.Black,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = item.resolvedTitle,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = if (itemType == MediaType.MOVIE) Icons.Default.Movie else Icons.Default.Tv,
                                    contentDescription = null,
                                    tint = gold,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "${item.resolvedYear} · ${if (isLogged) "Logged" else itemType.displayName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = if (isLogged) emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
