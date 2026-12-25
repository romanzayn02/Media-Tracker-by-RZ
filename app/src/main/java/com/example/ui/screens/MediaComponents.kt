package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.MediaEntity
import com.example.data.local.MediaType
import com.example.data.local.UserStatus
import com.example.data.remote.TmdbSeasonDto
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalIsSakugaDark
import java.util.Locale

object UiTokens {
    val PagePadding = 16.dp
    val CardPadding = 14.dp
    val SectionSpacing = 12.dp
    val CardCorner = 16.dp
    val PosterCorner = 12.dp
    val ChipCorner = 10.dp
    val ButtonCorner = 12.dp

    val CardShape = RoundedCornerShape(CardCorner)
    val PosterShape = RoundedCornerShape(PosterCorner)
    val ChipShape = RoundedCornerShape(ChipCorner)
    val ButtonShape = RoundedCornerShape(ButtonCorner)
}

/**
 * In-window full-screen sheet host (no separate Android Dialog window).
 * Guarantees native edge-to-edge statusBarsPadding + navigationBarsPadding + imePadding
 * across all Android OEMs (Xiaomi HyperOS, Samsung, Pixel) with zero window-creation jank.
 */
@Composable
fun NonSwipeableModalSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.background,
    content: @Composable ColumnScope.() -> Unit
) {
    BackHandler(onBack = onDismissRequest)
    Surface(
        color = containerColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            content = content
        )
    }
}

@Composable
fun ExpressiveSheetTopBar(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    onClose: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (onClose != null) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
    }
}

@Composable
fun ExpressiveSectionHeader(
    title: String,
    trailingText: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (!trailingText.isNullOrBlank()) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = JetBrainsMonoFontFamily,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (!actionLabel.isNullOrBlank() && onActionClick != null) {
            TextButton(onClick = onActionClick) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun UnreleasedBadge(
    year: String = "",
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val amber = sakugaAmber()
    val label = if (year.isNotBlank() && year != "TBA") "UNRELEASED · $year" else "UNRELEASED"
    Surface(
        color = sakugaTintedSurface(amber, 0.14f),
        shape = RoundedCornerShape(if (compact) 8.dp else 12.dp),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(
                horizontal = if (compact) 8.dp else 12.dp,
                vertical = if (compact) 4.dp else 8.dp
            )
        ) {
            Icon(
                imageVector = Icons.Default.Schedule,
                contentDescription = label,
                tint = amber,
                modifier = Modifier.size(if (compact) 12.dp else 15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = amber,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

fun formatWatchedHoursShort(minutes: Int): String {
    if (minutes <= 0) return "0h"
    val hours = minutes / 60f
    return when {
        hours >= 10f -> String.format(Locale.US, "%.0fh", hours)
        hours >= 1f -> String.format(Locale.US, "%.1fh", hours)
        else -> "${minutes}m"
    }
}

@Composable
fun MediaTypeBadge(
    mediaType: MediaType,
    modifier: Modifier = Modifier
) {
    val accent = when (mediaType) {
        MediaType.ANIME -> sakugaPink()
        MediaType.MOVIE -> sakugaGold()
        MediaType.TV -> sakugaViolet()
    }
    val icon = when (mediaType) {
        MediaType.ANIME -> Icons.Default.Animation
        MediaType.MOVIE -> Icons.Default.Movie
        MediaType.TV -> Icons.Default.Tv
    }
    Surface(
        color = sakugaTintedSurface(accent, 0.18f),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = mediaType.displayName,
                tint = accent,
                modifier = Modifier.size(11.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = mediaType.name,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}

@Composable
fun UserStatusBadge(status: UserStatus, modifier: Modifier = Modifier) {
    val color = statusColor(status)
    Surface(color = sakugaTintedSurface(color, 0.16f), shape = RoundedCornerShape(8.dp), modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)) {
            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(color))
            Spacer(modifier = Modifier.width(5.dp))
            Text(text = status.displayName, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = color)
        }
    }
}

@Composable
fun RatingBadge(rating: Float, modifier: Modifier = Modifier) {
    val gold = sakugaGold()
    val formatted = if (rating > 0f) String.format(Locale.US, "%.1f", rating) else "Unrated"
    Surface(color = sakugaTintedSurface(gold, 0.16f), shape = RoundedCornerShape(8.dp), modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)) {
            Icon(Icons.Default.Star, "Rating", tint = gold, modifier = Modifier.size(12.dp))
            Spacer(modifier = Modifier.width(3.dp))
            Text(text = formatted, style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, color = gold)
        }
    }
}

@Composable
fun statusColor(status: UserStatus): Color = when (status) {
    UserStatus.WATCHING -> sakugaTeal()
    UserStatus.COMPLETED -> sakugaEmerald()
    UserStatus.PLAN_TO_WATCH -> sakugaViolet()
    UserStatus.ON_HOLD -> sakugaAmber()
    UserStatus.DROPPED -> sakugaCoral()
}

@Composable
fun ExpressiveLibraryCard(
    media: MediaEntity,
    compact: Boolean = false,
    onCardClick: () -> Unit,
    onIncrementEpisode: () -> Unit,
    onMarkMovieWatched: () -> Unit = onIncrementEpisode,
    modifier: Modifier = Modifier
) {
    val progressFraction = media.progressFraction
    val isMovie = media.isMovie
    val canIncrement = !isMovie && (media.totalEpisodes <= 0 || media.watchedEpisodes < media.totalEpisodes)
    val posterWidth = if (compact) 64.dp else 82.dp
    val posterHeight = if (compact) 96.dp else 122.dp
    val statusAccent = statusColor(media.parsedUserStatus)
    val gold = sakugaGold()
    val emerald = sakugaEmerald()

    Surface(
        shape = UiTokens.CardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(UiTokens.CardShape)
            .clickable(onClick = onCardClick)
            .testTag("library_media_card_${media.mediaKey}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (compact) 10.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(posterWidth)
                    .height(posterHeight)
                    .clip(UiTokens.PosterShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                if (media.fullPosterUrl != null) {
                    AsyncImage(
                        model = media.fullPosterUrl,
                        contentDescription = "${media.title} Poster",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    PosterFallbackGraphic(title = media.title, mediaType = media.parsedMediaType)
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(statusAccent))
                        val typeLabel = if (isMovie && media.parsedMediaType == MediaType.ANIME) "ANIME FILM" else media.parsedMediaType.name
                        val eyebrow = buildString {
                            append(typeLabel)
                            if (isMovie) {
                                media.releaseDate.take(4).takeIf { it.isNotBlank() }?.let { append(" · $it") }
                            } else {
                                append(" · S${media.currentSeason}/${media.totalSeasons.coerceAtLeast(1)}")
                            }
                            append(" · ${media.parsedUserStatus.displayName}")
                        }
                        Text(
                            text = eyebrow,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (media.userRating > 0f) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 6.dp)) {
                            Icon(Icons.Default.Star, "Rating", tint = gold, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = String.format(Locale.US, "%.1f", media.userRating),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = gold
                            )
                        }
                    }
                }

                Text(
                    text = media.title,
                    style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = if (compact) 1 else 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (media.genres.isNotBlank() && !compact) {
                    Text(
                        text = media.genreList.take(3).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val watchedMins = media.totalWatchedMinutes
                            val hrsTag = if (watchedMins > 0) " · ${formatWatchedHoursShort(watchedMins)}" else ""
                            Text(
                                text = if (isMovie) {
                                    if (media.watchedEpisodes >= 1 || media.parsedUserStatus == UserStatus.COMPLETED) {
                                        "Completed$hrsTag"
                                    } else {
                                        formatWatchedHoursShort(media.effectiveRuntimeMinutes)
                                    }
                                } else {
                                    "Ep ${media.watchedEpisodes}/${media.totalEpisodes.coerceAtLeast(1)}$hrsTag"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${(progressFraction * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = statusAccent
                            )
                        }
                        SakugaProgressBar(progress = progressFraction, fillColor = statusAccent, height = 5.dp)
                    }

                    if (media.isUnreleased) {
                        UnreleasedBadge(year = media.releaseDate.take(4), compact = true)
                    } else if (media.parsedUserStatus == UserStatus.COMPLETED || (isMovie && media.watchedEpisodes >= 1)) {
                        Surface(
                            color = sakugaTintedSurface(emerald, 0.16f),
                            shape = CircleShape,
                            modifier = Modifier.height(34.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, "Completed", tint = emerald, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Done",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = emerald
                                )
                            }
                        }
                    } else if (isMovie) {
                        SakugaImpactButton(
                            text = "Done",
                            icon = Icons.Default.Add,
                            onClick = onMarkMovieWatched,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            height = 34.dp,
                            cornerRadius = UiTokens.ButtonCorner,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("quick_movie_watched_${media.mediaKey}")
                        )
                    } else if (canIncrement) {
                        SakugaImpactButton(
                            text = "+1 Ep",
                            onClick = onIncrementEpisode,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            height = 34.dp,
                            cornerRadius = 17.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("quick_increment_ep_${media.mediaKey}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PosterFallbackGraphic(
    title: String,
    mediaType: MediaType,
    modifier: Modifier = Modifier
) {
    val accent = when (mediaType) {
        MediaType.ANIME -> sakugaPink()
        MediaType.MOVIE -> sakugaGold()
        MediaType.TV -> sakugaViolet()
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(accent.copy(alpha = 0.24f), MaterialTheme.colorScheme.surfaceContainerHighest)
                )
            )
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(
                imageVector = when (mediaType) {
                    MediaType.ANIME -> Icons.Default.Animation
                    MediaType.MOVIE -> Icons.Default.Movie
                    MediaType.TV -> Icons.Default.Tv
                },
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title.take(20),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun CinemaVaultHeroIllustration(modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val gold = sakugaGold()
    val rose = sakugaPink()
    Canvas(modifier = modifier.size(120.dp)) {
        val w = size.width
        val h = size.height
        drawCircle(
            brush = Brush.radialGradient(colors = listOf(primary.copy(alpha = 0.28f), rose.copy(alpha = 0.08f), Color.Transparent)),
            radius = w * 0.5f,
            center = Offset(w / 2f, h / 2f)
        )
        val cw = w * 0.58f
        val ch = h * 0.48f
        val left = (w - cw) / 2f
        val top = (h - ch) / 2f
        drawRoundRect(
            brush = Brush.linearGradient(colors = listOf(primary, rose)),
            topLeft = Offset(left, top),
            size = Size(cw, ch),
            cornerRadius = CornerRadius(22f, 22f),
            style = Stroke(width = 5f)
        )
        drawCircle(color = gold.copy(alpha = 0.22f), radius = ch * 0.26f, center = Offset(w / 2f, h / 2f))
        drawCircle(color = gold, radius = ch * 0.13f, center = Offset(w / 2f, h / 2f))
    }
}

data class SeasonBreakdown(
    val seasonNumber: Int,
    val name: String,
    val episodeCount: Int,
    val startEpisode: Int,
    val endEpisode: Int,
    val isReleased: Boolean = true,
    val airYear: String = ""
) {
    val isUnreleased: Boolean get() = !isReleased
    fun isFullyWatched(watchedEpisodes: Int): Boolean = isReleased && watchedEpisodes >= endEpisode
    fun isPartiallyWatched(watchedEpisodes: Int): Boolean = isReleased && watchedEpisodes in startEpisode until endEpisode
    fun watchedEpisodesInSeason(watchedEpisodes: Int): Int {
        if (!isReleased || watchedEpisodes < startEpisode) return 0
        if (watchedEpisodes >= endEpisode) return episodeCount
        return watchedEpisodes - startEpisode + 1
    }
}

fun computeSeasonBreakdown(
    totalSeasons: Int,
    totalEpisodes: Int,
    seasonsDto: List<TmdbSeasonDto>? = null
): List<SeasonBreakdown> {
    val seasonsCount = totalSeasons.coerceAtLeast(1)
    val validDtoSeasons = seasonsDto?.filter { it.seasonNumber > 0 && it.episodeCount > 0 }
    if (!validDtoSeasons.isNullOrEmpty()) {
        var running = 0
        return validDtoSeasons.sortedBy { it.seasonNumber }.take(seasonsCount).map { s ->
            val count = s.episodeCount
            val start = running + 1
            running += count
            SeasonBreakdown(
                seasonNumber = s.seasonNumber,
                name = s.name?.takeIf { it.isNotBlank() } ?: "Season ${s.seasonNumber}",
                episodeCount = count,
                startEpisode = start,
                endEpisode = running,
                isReleased = s.isReleased,
                airYear = s.airYear
            )
        }
    }
    val eps = totalEpisodes.coerceAtLeast(seasonsCount)
    val base = eps / seasonsCount
    val rem = eps % seasonsCount
    var running = 0
    return (1..seasonsCount).map { sNum ->
        val count = base + (if (sNum == seasonsCount) rem else 0)
        val start = running + 1
        running += count
        SeasonBreakdown(
            seasonNumber = sNum,
            name = "Season $sNum",
            episodeCount = count,
            startEpisode = start,
            endEpisode = running
        )
    }
}

@Composable
fun SeasonSelectionView(
    seasons: List<SeasonBreakdown>,
    watchedEpisodes: Int,
    onSeasonToggled: (season: SeasonBreakdown, markAsWatched: Boolean) -> Unit,
    onWatchedThroughSeason: (season: SeasonBreakdown) -> Unit,
    modifier: Modifier = Modifier
) {
    if (seasons.isEmpty()) return
    val amber = sakugaAmber()
    val emerald = sakugaEmerald()
    val teal = sakugaTeal()

    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        seasons.forEach { s ->
            val isUnrel = s.isUnreleased
            val isDone = s.isFullyWatched(watchedEpisodes)
            val isPartial = s.isPartiallyWatched(watchedEpisodes)
            val bg = when {
                isUnrel -> sakugaTintedSurface(amber, 0.12f)
                isDone -> sakugaTintedSurface(emerald, 0.16f)
                isPartial -> sakugaTintedSurface(teal, 0.14f)
                else -> MaterialTheme.colorScheme.surfaceContainerHigh
            }
            val fg = when {
                isUnrel -> amber
                isDone -> emerald
                isPartial -> teal
                else -> MaterialTheme.colorScheme.onSurface
            }
            Surface(
                color = bg,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = !isUnrel) {
                        if (isDone) onSeasonToggled(s, false) else onWatchedThroughSeason(s)
                    }
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(
                            imageVector = when {
                                isUnrel -> Icons.Default.Lock
                                isDone -> Icons.Default.CheckCircle
                                else -> Icons.Default.RadioButtonUnchecked
                            },
                            contentDescription = null,
                            tint = fg,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(s.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = fg)
                    }
                    Text(
                        text = if (isUnrel) "Unreleased" else "${s.watchedEpisodesInSeason(watchedEpisodes)}/${s.episodeCount} logged",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = fg.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}
