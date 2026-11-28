package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class MarketSemanticColors(
    val isDark: Boolean,
    val bullish: Color,
    val bullishContainer: Color,
    val onBullish: Color,
    val bearish: Color,
    val bearishContainer: Color,
    val onBearish: Color,
    val amber: Color,
    val cyan: Color,
    val violet: Color,
    val indigo: Color,
    val surfaceElevated: Color,
    val cardBorder: Color,
    val chartGrid: Color,
    val mutedText: Color
)

private val DarkMarketColors = MarketSemanticColors(
    isDark = true,
    bullish = BullishEmerald,
    bullishContainer = BullishContainerDark,
    onBullish = Color(0xFF00241B),
    bearish = BearishCrimson,
    bearishContainer = BearishContainerDark,
    onBearish = Color(0xFF3A0611),
    amber = SignalAmber,
    cyan = IndicatorCyan,
    violet = IndicatorViolet,
    indigo = IndicatorIndigo,
    surfaceElevated = ObsidianSurfaceElevated,
    cardBorder = ObsidianBorder,
    chartGrid = Color(0xFF1D283A),
    mutedText = TextSecondaryDark
)

private val LightMarketColors = MarketSemanticColors(
    isDark = false,
    bullish = BullishEmeraldDark,
    bullishContainer = BullishContainerLight,
    onBullish = Color.White,
    bearish = BearishCrimsonDark,
    bearishContainer = BearishContainerLight,
    onBearish = Color.White,
    amber = SignalAmberDark,
    cyan = Color(0xFF0284C7),
    violet = Color(0xFF7C3AED),
    indigo = Color(0xFF4F46E5),
    surfaceElevated = PaperSurfaceElevated,
    cardBorder = PaperBorder,
    chartGrid = Color(0xFFE2E8F0),
    mutedText = TextSecondaryLight
)

val LocalMarketColors = staticCompositionLocalOf { DarkMarketColors }

private val DarkColorScheme = darkColorScheme(
    primary = BullishEmerald,
    onPrimary = Color(0xFF042219),
    primaryContainer = BullishContainerDark,
    onPrimaryContainer = BullishEmerald,
    secondary = IndicatorCyan,
    onSecondary = Color(0xFF052230),
    secondaryContainer = Color(0xFF0F2B42),
    onSecondaryContainer = IndicatorCyan,
    tertiary = IndicatorViolet,
    onTertiary = Color(0xFF1F123E),
    tertiaryContainer = Color(0xFF2B1D4E),
    onTertiaryContainer = IndicatorViolet,
    background = ObsidianBackground,
    onBackground = TextPrimaryDark,
    surface = ObsidianSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    outline = ObsidianBorder,
    error = BearishCrimson,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = BullishEmeraldDark,
    onPrimary = Color.White,
    primaryContainer = BullishContainerLight,
    onPrimaryContainer = Color(0xFF003B2A),
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF075985),
    tertiary = Color(0xFF7C3AED),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEDE9FE),
    onTertiaryContainer = Color(0xFF4C1D95),
    background = PaperBackground,
    onBackground = TextPrimaryLight,
    surface = PaperSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = PaperSurfaceElevated,
    onSurfaceVariant = TextSecondaryLight,
    outline = PaperBorder,
    error = BearishCrimsonDark,
    onError = Color.White
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MyMarketSceneTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkMarketColors else LightMarketColors

    CompositionLocalProvider(LocalMarketColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
