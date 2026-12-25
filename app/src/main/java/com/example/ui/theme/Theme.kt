package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

val LocalIsSakugaDark = staticCompositionLocalOf { true }

private val ObsidianDarkColorScheme = darkColorScheme(
    primary = ExpressiveIndigo,
    onPrimary = Color(0xFF0E1438),
    primaryContainer = ExpressiveIndigoContainer,
    onPrimaryContainer = OnExpressiveIndigoContainer,
    secondary = CinemaGold,
    onSecondary = Color(0xFF281A00),
    secondaryContainer = CinemaGoldContainer,
    onSecondaryContainer = OnCinemaGoldContainer,
    tertiary = AnimeRose,
    onTertiary = Color(0xFF3A0620),
    tertiaryContainer = AnimeRoseContainer,
    onTertiaryContainer = OnAnimeRoseContainer,
    background = ObsidianNight,
    onBackground = TextPrimaryDark,
    surface = MidnightSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = ElevatedCardDark,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = ObsidianNight,
    surfaceContainerLow = MidnightSurface,
    surfaceContainer = ElevatedCardDark,
    surfaceContainerHigh = ElevatedCardHighlight,
    surfaceContainerHighest = SurfaceHighestDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    error = CoralDanger,
    onError = Color(0xFF3B050C)
)

private val DaylightLightColorScheme = lightColorScheme(
    primary = ExpressiveIndigoLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E5FF),
    onPrimaryContainer = Color(0xFF151E66),
    secondary = CinemaGoldLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFECC2),
    onSecondaryContainer = Color(0xFF3A2200),
    tertiary = AnimeRoseLight,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFD8E8),
    onTertiaryContainer = Color(0xFF470422),
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceHigh,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurfaceLow,
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightSurfaceHigh,
    surfaceContainerHighest = LightSurfaceHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = CoralDangerLight,
    onError = Color.White
)

val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MediaTrackerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> ObsidianDarkColorScheme
        else -> DaylightLightColorScheme
    }

    CompositionLocalProvider(
        LocalIsSakugaDark provides darkTheme,
        LocalContentColor provides colorScheme.onBackground
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = ExpressiveShapes,
            content = content
        )
    }
}
