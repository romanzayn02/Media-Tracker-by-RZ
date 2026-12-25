package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.local.MediaType
import com.example.data.local.UserStatus
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.MediaStatsUiState
import java.util.Locale

@Composable
fun StatsScreen(
    stats: MediaStatsUiState,
    topContentPadding: Dp = 88.dp,
    modifier: Modifier = Modifier
) {
    val violet = sakugaViolet()
    val pink = sakugaPink()
    val gold = sakugaGold()
    val teal = sakugaTeal()
    val emerald = sakugaEmerald()

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = UiTokens.PagePadding).testTag("stats_lazy_column"),
        contentPadding = PaddingValues(top = topContentPadding, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(UiTokens.SectionSpacing)
    ) {
        item(key = "stats_hours") {
            val totalMins = stats.totalMinutesWatched
            val days = totalMins / (24 * 60)
            val remHours = (totalMins % (24 * 60)) / 60
            val remMins = totalMins % 60
            val formattedHours = if (stats.totalHoursWatched >= 100f) {
                String.format(Locale.US, "%,.0f", stats.totalHoursWatched)
            } else {
                String.format(Locale.US, "%.1f", stats.totalHoursWatched)
            }
            val daysSummary = buildString {
                if (days > 0) append("${days}d ")
                if (remHours > 0 || days > 0) append("${remHours}h ")
                append("${remMins}m total logged time")
            }

            Surface(
                shape = UiTokens.CardShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth().testTag("stat_total_hours_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(listOf(violet.copy(alpha = 0.14f), gold.copy(alpha = 0.06f), Color.Transparent))
                        )
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.AccessTime, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Text("TOTAL LOGGED TIME", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = MaterialTheme.colorScheme.primary)
                    }
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(formattedHours, style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("stat_hours_watched_value"))
                        Text("hrs", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(bottom = 6.dp))
                    }
                    Text(daysSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.SpaceBetween) {
                        StatsHoursColumn("TV SERIES", stats.tvHoursWatched, violet, Modifier.weight(1f))
                        StatsHoursColumn("ANIME", stats.animeHoursWatched, pink, Modifier.weight(1f))
                        StatsHoursColumn("MOVIES", stats.movieHoursWatched, gold, Modifier.weight(1f))
                    }
                }
            }
        }

        item(key = "stats_kpis") {
            Surface(shape = UiTokens.CardShape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatsKpiCell("TRACKED", stats.totalItems.toString(), "titles", violet, Modifier.weight(1f).testTag("stat_total_items"))
                    Box(modifier = Modifier.width(1.dp).fillMaxHeight(0.65f).background(MaterialTheme.colorScheme.outlineVariant))
                    StatsKpiCell("EPISODES", stats.totalEpisodesWatched.toString(), "of ${stats.totalEpisodesPlanned}", teal, Modifier.weight(1f).testTag("stat_episodes_watched"))
                    Box(modifier = Modifier.width(1.dp).fillMaxHeight(0.65f).background(MaterialTheme.colorScheme.outlineVariant))
                    StatsKpiCell("AVG SCORE", if (stats.meanRating > 0f) String.format(Locale.US, "%.1f", stats.meanRating) else "—", "${stats.ratedCount} rated", gold, Modifier.weight(1f).testTag("stat_mean_rating"))
                }
            }
        }

        item(key = "stats_formats") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FormatTile("TV Series", stats.mediaTypeCounts[MediaType.TV] ?: 0, Icons.Default.Tv, violet, Modifier.weight(1f))
                FormatTile("Anime", stats.mediaTypeCounts[MediaType.ANIME] ?: 0, Icons.Default.Animation, pink, Modifier.weight(1f))
                FormatTile("Movies", stats.mediaTypeCounts[MediaType.MOVIE] ?: 0, Icons.Default.Movie, gold, Modifier.weight(1f))
            }
        }

        item(key = "stats_status") {
            Surface(shape = UiTokens.CardShape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Breakdown by Status", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    val total = stats.totalItems.coerceAtLeast(1)
                    UserStatus.entries.forEach { status ->
                        val count = stats.statusCounts[status] ?: 0
                        BreakdownRow(status.displayName, count, count.toFloat() / total.toFloat(), statusColor(status))
                    }
                }
            }
        }

        item(key = "stats_genres") {
            Surface(shape = UiTokens.CardShape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Top Genres", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (stats.genreBreakdown.isEmpty()) {
                        Text("Log titles to see your genre profile.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        val maxCount = stats.genreBreakdown.maxOf { it.second }.coerceAtLeast(1)
                        val palette = listOf(violet, gold, teal, pink, emerald)
                        stats.genreBreakdown.forEachIndexed { idx, (genre, count) ->
                            BreakdownRow(genre, count, count.toFloat() / maxCount.toFloat(), palette[idx % palette.size])
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsHoursColumn(label: String, hours: Float, accent: Color, modifier: Modifier = Modifier) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Text(String.format(Locale.US, "%.1fh", hours), style = MaterialTheme.typography.titleMedium, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = accent)
    }
}

@Composable
private fun StatsKpiCell(label: String, value: String, subtitle: String, accent: Color, modifier: Modifier = Modifier) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp), modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = accent)
        Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun FormatTile(label: String, count: Int, icon: ImageVector, color: Color, modifier: Modifier = Modifier) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = UiTokens.CardShape, modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, label, tint = color, modifier = Modifier.size(20.dp))
            Text(count.toString(), style = MaterialTheme.typography.headlineSmall, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun BreakdownRow(label: String, count: Int, fraction: Float, barColor: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text("$count", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, color = barColor)
        }
        SakugaProgressBar(progress = fraction, fillColor = barColor, height = 6.dp)
    }
}
