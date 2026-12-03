package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

private val DarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = ObsidianBg,
    primaryContainer = Color(0xFF0E3347),
    onPrimaryContainer = Color(0xFFCFFAFE),
    secondary = EmeraldPulse,
    onSecondary = ObsidianBg,
    secondaryContainer = Color(0xFF0D332B),
    onSecondaryContainer = Color(0xFFA7F3D0),
    tertiary = AmberPreMarket,
    onTertiary = ObsidianBg,
    tertiaryContainer = Color(0xFF3E2907),
    onTertiaryContainer = Color(0xFFFDE68A),
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = ObsidianSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    outline = ObsidianBorder,
    outlineVariant = Color(0xFF1B2842),
    error = Color(0xFFF87171),
    onError = ObsidianBg
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF0284C7),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = Color(0xFF059669),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF064E3B),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    background = LightBg,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = TextSecondaryLight,
    outline = LightBorder,
    error = Color(0xFFDC2626),
    onError = Color.White
)

val StockPulseShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

data class MarketPalette(
    val rise: Color,
    val fall: Color,
    val neutral: Color,
    val preMarket: Color,
    val regularMarket: Color,
    val afterHours: Color
)

val LocalMarketPalette = staticCompositionLocalOf {
    MarketPalette(
        rise = KrRiseRed,
        fall = KrFallBlue,
        neutral = TextSecondaryDark,
        preMarket = AmberPreMarket,
        regularMarket = EmeraldPulse,
        afterHours = IndigoAfterHours
    )
}

@Composable
fun StockPulseTheme(
    darkTheme: Boolean = true,
    koreanColorMode: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val marketPalette = MarketPalette(
        rise = if (koreanColorMode) KrRiseRed else UsRiseGreen,
        fall = if (koreanColorMode) KrFallBlue else UsFallRed,
        neutral = if (darkTheme) TextSecondaryDark else TextSecondaryLight,
        preMarket = AmberPreMarket,
        regularMarket = EmeraldPulse,
        afterHours = IndigoAfterHours
    )

    CompositionLocalProvider(LocalMarketPalette provides marketPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = StockPulseShapes,
            content = content
        )
    }
}
