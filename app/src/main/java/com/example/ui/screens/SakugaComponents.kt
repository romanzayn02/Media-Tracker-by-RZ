package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AmberWarningLight
import com.example.ui.theme.AnimeRose
import com.example.ui.theme.AnimeRoseLight
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaGoldLight
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.CoralDangerLight
import com.example.ui.theme.CyberTeal
import com.example.ui.theme.CyberTealLight
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessLight
import com.example.ui.theme.ExpressiveIndigo
import com.example.ui.theme.ExpressiveIndigoLight
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalIsSakugaDark
import kotlin.math.roundToInt

// ============================================================================
// Material 3 Expressive Theme-Safe Semantic Color Helpers
// ============================================================================

@Composable
fun sakugaInkColor(): Color = MaterialTheme.colorScheme.outlineVariant

@Composable
fun sakugaShadowColor(): Color = Color.Transparent

@Composable
fun sakugaGold(): Color = if (LocalIsSakugaDark.current) CinemaGold else CinemaGoldLight

@Composable
fun sakugaTeal(): Color = if (LocalIsSakugaDark.current) CyberTeal else CyberTealLight

@Composable
fun sakugaEmerald(): Color = if (LocalIsSakugaDark.current) EmeraldSuccess else EmeraldSuccessLight

@Composable
fun sakugaAmber(): Color = if (LocalIsSakugaDark.current) AmberWarning else AmberWarningLight

@Composable
fun sakugaCoral(): Color = if (LocalIsSakugaDark.current) CoralDanger else CoralDangerLight

@Composable
fun sakugaViolet(): Color = if (LocalIsSakugaDark.current) ExpressiveIndigo else ExpressiveIndigoLight

@Composable
fun sakugaPink(): Color = if (LocalIsSakugaDark.current) AnimeRose else AnimeRoseLight

@Composable
fun sakugaTintedSurface(
    accentColor: Color,
    alpha: Float = 0.14f,
    baseColor: Color = MaterialTheme.colorScheme.surfaceContainer
): Color = accentColor.copy(alpha = alpha).compositeOver(baseColor)

@Composable
fun sakugaFilterChipColors(
    selectedAccent: Color = MaterialTheme.colorScheme.primary,
    selectedTintAlpha: Float = 0.18f
): SelectableChipColors {
    val selectedBg = sakugaTintedSurface(
        accentColor = selectedAccent,
        alpha = selectedTintAlpha,
        baseColor = MaterialTheme.colorScheme.surfaceContainerHigh
    )
    return FilterChipDefaults.filterChipColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        selectedContainerColor = selectedBg,
        selectedLabelColor = selectedAccent,
        selectedLeadingIconColor = selectedAccent,
        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
    )
}

@Composable
fun sakugaFilterChipBorder(
    selected: Boolean,
    enabled: Boolean = true,
    selectedBorderColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
): BorderStroke = FilterChipDefaults.filterChipBorder(
    enabled = enabled,
    selected = selected,
    borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
    selectedBorderColor = selectedBorderColor.copy(alpha = 0.5f),
    disabledBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
    borderWidth = 1.dp,
    selectedBorderWidth = 1.dp
)

/**
 * No-op modifier kept only for compatibility; Material 3 Expressive uses tonal elevation
 * instead of comic hard-offset shadows.
 */
fun Modifier.sakugaHardShadow(
    cornerRadius: Dp = 14.dp,
    offsetX: Dp = 0.dp,
    offsetY: Dp = 0.dp,
    shadowColor: Color = Color.Transparent
): Modifier = this

/**
 * Clean Material 3 Expressive Rating Gauge (0.0 to 10.0 in 0.5 increments).
 */
@Composable
fun SakugaRatingSelector(
    rating: Float,
    onRatingChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "rating_slider"
) {
    val goldColor = sakugaGold()
    val trackBg = MaterialTheme.colorScheme.surfaceContainerHighest
    var barWidthPx by remember { mutableFloatStateOf(1f) }

    fun updateFromX(xPx: Float) {
        val fraction = (xPx / barWidthPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val snapped = (fraction * 20f).roundToInt() / 2f
        if (snapped != rating) onRatingChange(snapped)
    }

    val animatedFraction by animateFloatAsState(
        targetValue = (rating / 10f).coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "expressive_rating_fill"
    )

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .onSizeChanged { barWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(Unit) { detectTapGestures { offset -> updateFromX(offset.x) } }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        updateFromX(change.position.x)
                    }
                }
                .testTag(testTagPrefix),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxWidth().height(12.dp)) {
                val h = size.height
                val w = size.width
                val rad = h / 2f
                drawRoundRect(
                    color = trackBg,
                    topLeft = Offset.Zero,
                    size = Size(w, h),
                    cornerRadius = CornerRadius(rad, rad)
                )
                val fillW = (w * animatedFraction).coerceIn(0f, w)
                if (fillW > 1f) {
                    drawRoundRect(
                        color = goldColor,
                        topLeft = Offset.Zero,
                        size = Size(fillW, h),
                        cornerRadius = CornerRadius(rad, rad)
                    )
                }
                val thumbX = fillW.coerceIn(9.dp.toPx(), w - 9.dp.toPx())
                drawCircle(color = Color.White, radius = 9.dp.toPx(), center = Offset(thumbX, h / 2f))
                drawCircle(color = goldColor, radius = 5.dp.toPx(), center = Offset(thumbX, h / 2f))
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = CircleShape,
                    onClick = { onRatingChange(((rating - 0.5f).coerceAtLeast(0f) * 2f).roundToInt() / 2f) },
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Remove, "Decrease rating", Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurface)
                    }
                }
                Surface(
                    color = sakugaTintedSurface(goldColor, 0.16f),
                    shape = CircleShape,
                    onClick = { onRatingChange(((rating + 0.5f).coerceAtMost(10f) * 2f).roundToInt() / 2f) },
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Add, "Increase rating", Modifier.size(16.dp), tint = goldColor)
                    }
                }
            }

            Text(
                text = when {
                    rating <= 0f -> "Tap or slide to rate"
                    rating >= 9.5f -> "Masterpiece"
                    rating >= 8.5f -> "Outstanding"
                    rating >= 7.0f -> "Strong"
                    rating >= 5.5f -> "Mixed"
                    else -> "Weak"
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (rating > 0f) goldColor else MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (rating > 0f) {
                Text(
                    text = "Clear",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onRatingChange(0f) }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            } else {
                Text(
                    text = "0–10",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Clean, zero-jank Material 3 button with unified 12.dp corner radius.
 */
@Composable
fun SakugaImpactButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    burstColor: Color = Color.Transparent,
    sfxText: String = "",
    enabled: Boolean = true,
    isLoading: Boolean = false,
    height: Dp = 42.dp,
    cornerRadius: Dp = UiTokens.ButtonCorner,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "m3_expressive_btn_scale"
    )
    val bg = if (enabled) containerColor else containerColor.copy(alpha = 0.4f).compositeOver(MaterialTheme.colorScheme.surfaceContainer)
    val fg = if (enabled) contentColor else contentColor.copy(alpha = 0.6f)

    Box(
        modifier = modifier
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(cornerRadius))
            .background(bg)
            .clickable(
                enabled = enabled && !isLoading,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = fg)
                Spacer(modifier = Modifier.width(6.dp))
            } else if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Clean Material 3 Expressive rounded linear progress indicator.
 */
@Composable
fun SakugaProgressBar(
    progress: Float,
    fillColor: Color,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp
) {
    val clamped = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "expressive_progress"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val rad = size.height / 2f
        drawRoundRect(
            color = trackColor,
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = CornerRadius(rad, rad)
        )
        val fillW = (size.width * animatedProgress).coerceAtLeast(0f)
        if (fillW > 0.5f) {
            drawRoundRect(
                color = fillColor,
                topLeft = Offset.Zero,
                size = Size(fillW, size.height),
                cornerRadius = CornerRadius(rad, rad)
            )
        }
    }
}

@Composable
fun SakugaTagChip(
    text: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = sakugaTintedSurface(accentColor, 0.14f),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            color = accentColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}
