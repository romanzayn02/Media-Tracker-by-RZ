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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.MediaEntity
import com.example.data.local.MediaType
import com.example.data.local.UserStatus
import com.example.data.remote.TmdbMediaSummaryDto
import com.example.data.remote.TmdbPersonCreditItemDto
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.FilmographySortOrder
import com.example.ui.viewmodel.PersonDetailUiState
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonFilmographySheet(
    personState: PersonDetailUiState,
    trackedMediaMap: Map<String, MediaEntity>,
    onDismiss: () -> Unit,
    onBackOrDismiss: () -> Unit = onDismiss,
    onSortOrderChange: (FilmographySortOrder) -> Unit = {},
    onCreditClick: (TmdbMediaSummaryDto) -> Unit,
    onQuickTrackCredit: (TmdbMediaSummaryDto) -> Unit
) {
    // 0 = All, 1 = Movies, 2 = TV & Anime, 3 = Crew / Directing
    var selectedTab by remember(personState.personId, personState.personName) {
        mutableIntStateOf(
            if (personState.detail?.knownForDepartment.equals("Directing", ignoreCase = true) &&
                personState.crewCredits.isNotEmpty()
            ) 3 else 0
        )
    }
    var isBioExpanded by remember(personState.personId, personState.personName) { mutableStateOf(false) }

    val displayedCredits = when (selectedTab) {
        1 -> personState.movieCredits
        2 -> personState.tvCredits
        3 -> personState.crewCredits
        else -> personState.allCredits
    }

    val violet = sakugaViolet()
    val gold = sakugaGold()
    val teal = sakugaTeal()
    val pink = sakugaPink()

    NonSwipeableModalSheet(
        onDismissRequest = onBackOrDismiss,
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.testTag("person_filmography_sheet")
    ) {
        ExpressiveSheetTopBar(
            title = personState.personName,
            subtitle = personState.detail?.knownForDepartment?.takeIf { it.isNotBlank() } ?: "Cast & Crew",
            onBack = onBackOrDismiss,
            onClose = onDismiss
        )
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = UiTokens.PagePadding),
            contentPadding = PaddingValues(top = 12.dp, bottom = 56.dp),
            verticalArrangement = Arrangement.spacedBy(UiTokens.SectionSpacing)
        ) {

            // 1. Person Header
            item(key = "person_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        val photoUrl = personState.detail?.fullProfileUrl
                        if (photoUrl != null) {
                            AsyncImage(
                                model = photoUrl,
                                contentDescription = personState.personName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = personState.personName,
                                tint = pink,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = (personState.detail?.knownForDepartment?.takeIf { it.isNotBlank() } ?: "CAST & CREW")
                                .uppercase(Locale.US) + " FILMOGRAPHY",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = pink,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = personState.personName,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )

                        val metaLine = buildString {
                            personState.detail?.birthday?.takeIf { it.isNotBlank() }?.let {
                                append("Born $it")
                            }
                            personState.detail?.placeOfBirth?.takeIf { it.isNotBlank() }?.let { place ->
                                if (isNotEmpty()) append(" · ")
                                append(place)
                            }
                        }
                        if (metaLine.isNotBlank()) {
                            Text(
                                text = metaLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 2. Biography
            val bio = personState.detail?.biography?.trim().orEmpty()
            if (bio.isNotBlank()) {
                item(key = "person_bio") {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { isBioExpanded = !isBioExpanded }
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = bio,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = if (isBioExpanded) 25 else 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isBioExpanded) "Show Less" else "Read Full Biography",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // 3. Loading / Error / Filter Tabs
            when {
                personState.isLoading -> {
                    item(key = "person_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 42.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Loading filmography for ${personState.personName}…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                personState.errorMessage != null -> {
                    item(key = "person_error") {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = personState.errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }

                else -> {
                    item(key = "person_filter_tabs") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = selectedTab == 0,
                                    onClick = { selectedTab = 0 },
                                    label = { Text("All (${personState.allCredits.size})") },
                                    colors = sakugaFilterChipColors(selectedAccent = violet),
                                    border = sakugaFilterChipBorder(selected = selectedTab == 0, selectedBorderColor = violet)
                                )
                                FilterChip(
                                    selected = selectedTab == 1,
                                    onClick = { selectedTab = 1 },
                                    label = { Text("Movies (${personState.movieCredits.size})") },
                                    colors = sakugaFilterChipColors(selectedAccent = gold),
                                    border = sakugaFilterChipBorder(selected = selectedTab == 1, selectedBorderColor = gold)
                                )
                                FilterChip(
                                    selected = selectedTab == 2,
                                    onClick = { selectedTab = 2 },
                                    label = { Text("TV & Anime (${personState.tvCredits.size})") },
                                    colors = sakugaFilterChipColors(selectedAccent = teal),
                                    border = sakugaFilterChipBorder(selected = selectedTab == 2, selectedBorderColor = teal)
                                )
                                if (personState.crewCredits.isNotEmpty()) {
                                    FilterChip(
                                        selected = selectedTab == 3,
                                        onClick = { selectedTab = 3 },
                                        label = { Text("Directing / Crew (${personState.crewCredits.size})") },
                                        colors = sakugaFilterChipColors(selectedAccent = pink),
                                        border = sakugaFilterChipBorder(selected = selectedTab == 3, selectedBorderColor = pink),
                                        modifier = Modifier.testTag("filmography_tab_crew")
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "SORT",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold
                                )
                                FilmographySortOrder.entries.forEach { order ->
                                    val isSelected = personState.sortOrder == order
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { onSortOrderChange(order) },
                                        label = { Text(order.displayName) },
                                        leadingIcon = if (isSelected) {
                                            { Icon(Icons.Default.Check, null, modifier = Modifier.size(14.dp)) }
                                        } else null,
                                        colors = sakugaFilterChipColors(selectedAccent = violet),
                                        border = sakugaFilterChipBorder(selected = isSelected, selectedBorderColor = violet),
                                        modifier = Modifier.testTag("filmography_sort_${order.name}")
                                    )
                                }
                            }
                        }
                    }

                    if (displayedCredits.isEmpty()) {
                        item(key = "person_empty_credits") {
                            Text(
                                text = "No credits found in this category.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 24.dp)
                            )
                        }
                    } else {
                        items(
                            items = displayedCredits,
                            key = { "${selectedTab}_${it.mediaKey}_${it.job.orEmpty()}" }
                        ) { credit ->
                            val tracked = trackedMediaMap[credit.mediaKey]
                            FilmographyCreditCard(
                                credit = credit,
                                trackedEntity = tracked,
                                preferCrewRole = selectedTab == 3,
                                onCardClick = { onCreditClick(credit.toMediaSummaryDto()) },
                                onQuickTrack = { onQuickTrackCredit(credit.toMediaSummaryDto()) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilmographyCreditCard(
    credit: TmdbPersonCreditItemDto,
    trackedEntity: MediaEntity?,
    preferCrewRole: Boolean,
    onCardClick: () -> Unit,
    onQuickTrack: () -> Unit
) {
    val summary = remember(credit) { credit.toMediaSummaryDto() }
    val resolvedType = runCatching {
        MediaType.valueOf(summary.resolvedMediaTypeBadge)
    }.getOrDefault(MediaType.TV)
    val emerald = sakugaEmerald()
    val gold = sakugaGold()
    val teal = sakugaTeal()

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = UiTokens.CardShape,
        modifier = Modifier
            .fillMaxWidth()
            .clip(UiTokens.CardShape)
            .clickable { onCardClick() }
            .testTag("filmography_credit_${credit.mediaKey}")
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
                if (credit.fullPosterUrl != null) {
                    AsyncImage(
                        model = credit.fullPosterUrl,
                        contentDescription = credit.resolvedTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    PosterFallbackGraphic(
                        title = credit.resolvedTitle,
                        mediaType = resolvedType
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
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MediaTypeBadge(mediaType = resolvedType)

                    Text(
                        text = credit.resolvedYear,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    val score = credit.voteAverage ?: 0.0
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
                    text = credit.resolvedTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val roleLine = buildString {
                    when {
                        preferCrewRole && !credit.job.isNullOrBlank() -> append(credit.job)
                        !credit.job.isNullOrBlank() && credit.character.isNullOrBlank() -> append(credit.job)
                        !credit.character.isNullOrBlank() -> append("as ${credit.character}")
                        !credit.job.isNullOrBlank() -> append(credit.job)
                        else -> append("Cast / Crew")
                    }
                    credit.episodeCount?.takeIf { it > 0 }?.let { epCount ->
                        append(" · $epCount ${if (epCount == 1) "Ep" else "Eps"}")
                    }
                }
                Text(
                    text = roleLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = teal,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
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
            } else if (credit.isUnreleased) {
                UnreleasedBadge(
                    year = credit.resolvedYear.takeIf { it != "TBA" }.orEmpty(),
                    compact = true
                )
            } else {
                SakugaImpactButton(
                    text = if (summary.isMovieCandidate) "Done" else "Track",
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
