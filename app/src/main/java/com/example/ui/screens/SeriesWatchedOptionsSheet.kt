package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.UserStatus
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.SeriesWatchedPromptState
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeriesWatchedOptionsSheet(
    promptState: SeriesWatchedPromptState,
    onDismiss: () -> Unit,
    onConfirmSelection: (
        status: UserStatus,
        season: Int,
        watchedEpisodes: Int,
        rating: Float
    ) -> Unit
) {
    val maxSeasons = promptState.totalSeasons.coerceAtLeast(1)
    val maxEpisodes = promptState.totalEpisodes.coerceAtLeast(1)

    val seasonBreakdowns = remember(maxSeasons, maxEpisodes, promptState.tvDetail?.seasons) {
        computeSeasonBreakdown(maxSeasons, maxEpisodes, promptState.tvDetail?.seasons)
    }
    val releasedSeasonBreakdowns = remember(seasonBreakdowns) {
        seasonBreakdowns.filter { it.isReleased }
    }
    val maxLoggableSeasons = remember(releasedSeasonBreakdowns, maxSeasons) {
        if (seasonBreakdowns.isNotEmpty() && releasedSeasonBreakdowns.isNotEmpty()) {
            releasedSeasonBreakdowns.maxOf { it.seasonNumber }.coerceAtLeast(1)
        } else {
            maxSeasons
        }
    }
    val maxLoggableEpisodes = remember(releasedSeasonBreakdowns, maxEpisodes) {
        if (seasonBreakdowns.isNotEmpty() && releasedSeasonBreakdowns.isNotEmpty()) {
            releasedSeasonBreakdowns.maxOf { it.endEpisode }.coerceAtLeast(1)
        } else {
            maxEpisodes
        }
    }

    var selectedSeason by remember(promptState.summary.mediaKey) {
        mutableIntStateOf((promptState.existingEntity?.currentSeason ?: 1).coerceIn(1, maxLoggableSeasons))
    }
    var loggedEpisodes by remember(promptState.summary.mediaKey) {
        mutableIntStateOf((promptState.existingEntity?.watchedEpisodes ?: 1).coerceIn(0, maxLoggableEpisodes))
    }
    var selectedStatus by remember(promptState.summary.mediaKey) {
        mutableStateOf(promptState.existingEntity?.parsedUserStatus ?: UserStatus.WATCHING)
    }
    var rating by remember(promptState.summary.mediaKey) {
        mutableFloatStateOf(promptState.existingEntity?.userRating ?: 0f)
    }

    LaunchedEffect(maxLoggableSeasons, maxLoggableEpisodes) {
        selectedSeason = selectedSeason.coerceIn(1, maxLoggableSeasons)
        loggedEpisodes = loggedEpisodes.coerceIn(0, maxLoggableEpisodes)
    }

    val progressFraction = if (maxLoggableEpisodes > 0) {
        (loggedEpisodes.toFloat() / maxLoggableEpisodes.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val emerald = sakugaEmerald()
    val teal = sakugaTeal()
    val gold = sakugaGold()

    NonSwipeableModalSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.testTag("series_watched_options_sheet")
    ) {
        ExpressiveSheetTopBar(
            title = promptState.summary.resolvedTitle,
            subtitle = if (promptState.isMovie) "Log Movie" else "$maxSeasons Seasons · $maxEpisodes Episodes",
            onBack = onDismiss
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = UiTokens.PagePadding)
                .padding(top = 12.dp, bottom = 56.dp),
            verticalArrangement = Arrangement.spacedBy(UiTokens.SectionSpacing)
        ) {

            // 1-Tap Option: Mark All Released / Completed
            Surface(
                color = sakugaTintedSurface(emerald, 0.14f),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable {
                        val finalStatus = if (maxLoggableEpisodes >= maxEpisodes) {
                            UserStatus.COMPLETED
                        } else {
                            UserStatus.WATCHING
                        }
                        onConfirmSelection(
                            finalStatus,
                            maxLoggableSeasons,
                            maxLoggableEpisodes,
                            rating
                        )
                    }
                    .testTag("series_option_all_watched")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(emerald.copy(alpha = 0.22f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.DoneAll,
                                contentDescription = null,
                                tint = emerald,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = if (promptState.isMovie) {
                                    "Mark Completed"
                                } else if (maxLoggableEpisodes < maxEpisodes) {
                                    "Mark All Released"
                                } else {
                                    "Mark Completed (100%)"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = emerald
                            )
                            Text(
                                text = if (promptState.isMovie) {
                                    "Save this film as Completed in your library"
                                } else if (maxLoggableEpisodes < maxEpisodes) {
                                    "Log all $maxLoggableEpisodes released episodes ($maxLoggableSeasons seasons)"
                                } else {
                                    "Log all $maxEpisodes episodes ($maxSeasons seasons) as Completed"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = emerald
                    )
                }
            }

            if (!promptState.isMovie) {
                // Choose Seasons Card
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Completed Seasons",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Tap a released season to mark up through it",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (loggedEpisodes > 0) {
                                Text(
                                    text = "Reset",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            loggedEpisodes = 0
                                            selectedSeason = 1
                                            selectedStatus = UserStatus.PLAN_TO_WATCH
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            seasonBreakdowns.forEach { s ->
                                val isUnreleasedSeason = s.isUnreleased
                                val isFullyLogged = !isUnreleasedSeason && s.isFullyWatched(loggedEpisodes)
                                val isPartiallyLogged = !isUnreleasedSeason && s.isPartiallyWatched(loggedEpisodes)
                                val loggedInSeason = s.watchedEpisodesInSeason(loggedEpisodes)

                                val bgColor = when {
                                    isUnreleasedSeason -> MaterialTheme.colorScheme.surfaceContainerLow
                                    isFullyLogged -> sakugaTintedSurface(emerald, 0.16f)
                                    isPartiallyLogged -> sakugaTintedSurface(teal, 0.16f)
                                    else -> MaterialTheme.colorScheme.surfaceContainerHighest
                                }
                                val accentColor = when {
                                    isUnreleasedSeason -> gold
                                    isFullyLogged -> emerald
                                    isPartiallyLogged -> teal
                                    else -> MaterialTheme.colorScheme.onSurface
                                }

                                Surface(
                                    color = bgColor,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable(enabled = !isUnreleasedSeason) {
                                            if (isFullyLogged) {
                                                loggedEpisodes = s.startEpisode - 1
                                                selectedSeason = (s.seasonNumber - 1).coerceAtLeast(1)
                                                selectedStatus = if (loggedEpisodes == 0) UserStatus.PLAN_TO_WATCH else UserStatus.WATCHING
                                            } else {
                                                loggedEpisodes = s.endEpisode.coerceAtMost(maxLoggableEpisodes)
                                                selectedSeason = if (s.seasonNumber < maxLoggableSeasons) s.seasonNumber + 1 else s.seasonNumber
                                                selectedStatus = if (loggedEpisodes >= maxEpisodes) UserStatus.COMPLETED else UserStatus.WATCHING
                                            }
                                        }
                                        .testTag("series_watched_sheet_season_${s.seasonNumber}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = when {
                                                    isUnreleasedSeason -> Icons.Default.Lock
                                                    isFullyLogged -> Icons.Default.CheckCircle
                                                    isPartiallyLogged -> Icons.Default.Schedule
                                                    else -> Icons.Default.CheckCircle
                                                },
                                                contentDescription = null,
                                                tint = if (isUnreleasedSeason || isFullyLogged || isPartiallyLogged) accentColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = s.name,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = accentColor
                                            )
                                        }
                                        Text(
                                            text = when {
                                                isUnreleasedSeason -> if (s.airYear.isNotBlank() && s.airYear != "TBA") "Upcoming (${s.airYear})" else "Upcoming"
                                                isFullyLogged -> "${s.episodeCount} Ep · Done"
                                                isPartiallyLogged -> "$loggedInSeason / ${s.episodeCount} Ep"
                                                else -> "${s.episodeCount} Episodes"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            color = if (isUnreleasedSeason || isFullyLogged || isPartiallyLogged) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        // Quick Presets
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val primaryAccent = MaterialTheme.colorScheme.primary
                            if (releasedSeasonBreakdowns.isNotEmpty()) {
                                val s1 = releasedSeasonBreakdowns.first()
                                val sel = loggedEpisodes == s1.endEpisode
                                FilterChip(
                                    selected = sel,
                                    onClick = {
                                        loggedEpisodes = s1.endEpisode
                                        selectedSeason = if (maxLoggableSeasons > 1) 2 else 1
                                        selectedStatus = if (loggedEpisodes >= maxEpisodes) UserStatus.COMPLETED else UserStatus.WATCHING
                                    },
                                    label = { Text("Season 1") },
                                    colors = sakugaFilterChipColors(selectedAccent = primaryAccent),
                                    border = sakugaFilterChipBorder(selected = sel, selectedBorderColor = primaryAccent)
                                )
                            }
                            if (releasedSeasonBreakdowns.size >= 2) {
                                val s2 = releasedSeasonBreakdowns[1]
                                val sel = loggedEpisodes == s2.endEpisode
                                FilterChip(
                                    selected = sel,
                                    onClick = {
                                        loggedEpisodes = s2.endEpisode
                                        selectedSeason = if (maxLoggableSeasons > 2) 3 else 2
                                        selectedStatus = if (loggedEpisodes >= maxEpisodes) UserStatus.COMPLETED else UserStatus.WATCHING
                                    },
                                    label = { Text("Through S2") },
                                    colors = sakugaFilterChipColors(selectedAccent = primaryAccent),
                                    border = sakugaFilterChipBorder(selected = sel, selectedBorderColor = primaryAccent)
                                )
                            }
                            if (releasedSeasonBreakdowns.size >= 3) {
                                val s3 = releasedSeasonBreakdowns[2]
                                val sel = loggedEpisodes == s3.endEpisode
                                FilterChip(
                                    selected = sel,
                                    onClick = {
                                        loggedEpisodes = s3.endEpisode
                                        selectedSeason = if (maxLoggableSeasons > 3) 4 else 3
                                        selectedStatus = if (loggedEpisodes >= maxEpisodes) UserStatus.COMPLETED else UserStatus.WATCHING
                                    },
                                    label = { Text("Through S3") },
                                    colors = sakugaFilterChipColors(selectedAccent = primaryAccent),
                                    border = sakugaFilterChipBorder(selected = sel, selectedBorderColor = primaryAccent)
                                )
                            }
                            val allSel = loggedEpisodes == maxLoggableEpisodes
                            FilterChip(
                                selected = allSel,
                                onClick = {
                                    loggedEpisodes = maxLoggableEpisodes
                                    selectedSeason = maxLoggableSeasons
                                    selectedStatus = if (maxLoggableEpisodes >= maxEpisodes) UserStatus.COMPLETED else UserStatus.WATCHING
                                },
                                label = {
                                    Text(
                                        if (maxLoggableEpisodes < maxEpisodes) "All Released ($maxLoggableEpisodes)"
                                        else "All $maxSeasons Seasons"
                                    )
                                },
                                colors = sakugaFilterChipColors(selectedAccent = emerald),
                                border = sakugaFilterChipBorder(selected = allSel, selectedBorderColor = emerald)
                            )
                        }
                    }
                }

                // Custom Progress Card
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Custom Progress",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${(progressFraction * 100).toInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = teal
                            )
                        }

                        SakugaProgressBar(
                            progress = progressFraction,
                            fillColor = teal,
                            height = 8.dp
                        )

                        if (maxSeasons > 1) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Current Season",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Season $selectedSeason of $maxLoggableSeasons",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SakugaStepperIconButton(
                                        icon = Icons.Default.Remove,
                                        contentDescription = "Previous Season",
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                        onClick = { if (selectedSeason > 1) selectedSeason -= 1 }
                                    )
                                    SakugaStepperIconButton(
                                        icon = Icons.Default.Add,
                                        contentDescription = "Next Season",
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        onClick = { if (selectedSeason < maxLoggableSeasons) selectedSeason += 1 }
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Episodes Logged",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "$loggedEpisodes / $maxLoggableEpisodes Episodes",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SakugaStepperIconButton(
                                    icon = Icons.Default.Remove,
                                    contentDescription = "Decrease Episodes",
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    onClick = {
                                        if (loggedEpisodes > 0) {
                                            loggedEpisodes -= 1
                                            if (loggedEpisodes < maxEpisodes && selectedStatus == UserStatus.COMPLETED) {
                                                selectedStatus = UserStatus.WATCHING
                                            }
                                        }
                                    }
                                )
                                SakugaStepperIconButton(
                                    icon = Icons.Default.Add,
                                    contentDescription = "Increase Episodes",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    onClick = {
                                        if (loggedEpisodes < maxLoggableEpisodes) {
                                            loggedEpisodes += 1
                                            if (loggedEpisodes >= maxEpisodes) {
                                                selectedStatus = UserStatus.COMPLETED
                                            } else if (selectedStatus == UserStatus.PLAN_TO_WATCH) {
                                                selectedStatus = UserStatus.WATCHING
                                            }
                                        }
                                    }
                                )
                            }
                        }

                        if (maxLoggableEpisodes > 1) {
                            Slider(
                                value = loggedEpisodes.toFloat(),
                                onValueChange = { raw ->
                                    loggedEpisodes = raw.roundToInt().coerceIn(0, maxLoggableEpisodes)
                                    selectedStatus = when {
                                        loggedEpisodes >= maxEpisodes -> UserStatus.COMPLETED
                                        loggedEpisodes == 0 -> UserStatus.PLAN_TO_WATCH
                                        else -> UserStatus.WATCHING
                                    }
                                },
                                valueRange = 0f..maxLoggableEpisodes.toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = teal,
                                    activeTrackColor = teal
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            UserStatus.entries.forEach { st ->
                                val isSelected = selectedStatus == st
                                val accent = statusColor(st)
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        selectedStatus = st
                                        if (st == UserStatus.COMPLETED) {
                                            loggedEpisodes = maxLoggableEpisodes
                                            selectedSeason = maxLoggableSeasons
                                        }
                                    },
                                    label = { Text(st.displayName) },
                                    colors = sakugaFilterChipColors(selectedAccent = accent),
                                    border = sakugaFilterChipBorder(selected = isSelected, selectedBorderColor = accent)
                                )
                            }
                        }
                    }
                }
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Tracking Status",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            UserStatus.entries.forEach { st ->
                                val isSelected = selectedStatus == st
                                val accent = statusColor(st)
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        selectedStatus = st
                                        loggedEpisodes = if (st == UserStatus.COMPLETED) 1 else 0
                                    },
                                    label = { Text(st.displayName) },
                                    colors = sakugaFilterChipColors(selectedAccent = accent),
                                    border = sakugaFilterChipBorder(selected = isSelected, selectedBorderColor = accent)
                                )
                            }
                        }
                    }
                }
            }

            // Optional Quick Rating
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Personal Rating (Optional)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = gold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (rating > 0f) {
                                    String.format(Locale.US, "%.1f / 10", rating)
                                } else {
                                    "Unrated"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = gold
                            )
                        }
                    }
                    SakugaRatingSelector(
                        rating = rating,
                        onRatingChange = { rating = it },
                        testTagPrefix = "series_quick_rating_slider"
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SakugaImpactButton(
                    text = "Watchlist",
                    icon = Icons.Default.BookmarkAdd,
                    onClick = { onConfirmSelection(UserStatus.PLAN_TO_WATCH, 1, 0, rating) },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    height = 46.dp,
                    cornerRadius = UiTokens.ButtonCorner,
                    modifier = Modifier.weight(0.9f)
                )

                SakugaImpactButton(
                    text = if (promptState.isMovie) {
                        if (selectedStatus == UserStatus.COMPLETED) "Save Completed" else "Save Title"
                    } else {
                        "Save ($loggedEpisodes/$maxEpisodes)"
                    },
                    icon = Icons.Default.Check,
                    onClick = {
                        val finalEpisodes = if (promptState.isMovie) {
                            if (selectedStatus == UserStatus.COMPLETED) 1 else 0
                        } else {
                            loggedEpisodes
                        }
                        onConfirmSelection(selectedStatus, selectedSeason, finalEpisodes, rating)
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    height = 46.dp,
                    cornerRadius = UiTokens.ButtonCorner,
                    modifier = Modifier
                        .weight(1.25f)
                        .testTag("confirm_series_progress_button")
                )
            }
        }
    }
}

@Composable
internal fun SakugaStepperIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        shape = CircleShape,
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
