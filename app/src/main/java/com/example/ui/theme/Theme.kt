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
data class HrmsSemanticColors(
    val positive: Color,
    val positiveContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val info: Color,
    val infoContainer: Color
)

private val LightSemanticColors = HrmsSemanticColors(
    positive = StatusPositiveLight,
    positiveContainer = StatusPositiveContainerLight,
    warning = StatusWarningLight,
    warningContainer = StatusWarningContainerLight,
    danger = StatusDangerLight,
    dangerContainer = StatusDangerContainerLight,
    info = StatusInfoLight,
    infoContainer = StatusInfoContainerLight
)

private val DarkSemanticColors = HrmsSemanticColors(
    positive = StatusPositiveDark,
    positiveContainer = StatusPositiveContainerDark,
    warning = StatusWarningDark,
    warningContainer = StatusWarningContainerDark,
    danger = StatusDangerDark,
    dangerContainer = StatusDangerContainerDark,
    info = StatusInfoDark,
    infoContainer = StatusInfoContainerDark
)

val LocalHrmsSemanticColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme = lightColorScheme(
    primary = TealPrimary,
    onPrimary = TealOnPrimary,
    primaryContainer = TealPrimaryContainer,
    onPrimaryContainer = TealOnPrimaryContainer,
    secondary = TerracottaSecondary,
    onSecondary = TerracottaOnSecondary,
    secondaryContainer = TerracottaSecondaryContainer,
    onSecondaryContainer = TerracottaOnSecondaryContainer,
    tertiary = AmberTertiary,
    onTertiary = AmberOnTertiary,
    tertiaryContainer = AmberTertiaryContainer,
    onTertiaryContainer = AmberOnTertiaryContainer,
    background = AlabasterBackground,
    onBackground = InkOnSurface,
    surface = AlabasterSurface,
    onSurface = InkOnSurface,
    surfaceVariant = AlabasterSurfaceContainer,
    onSurfaceVariant = InkOnSurfaceVariant,
    surfaceContainerLowest = AlabasterSurfaceContainerLowest,
    surfaceContainerLow = AlabasterSurfaceContainerLow,
    surfaceContainer = AlabasterSurfaceContainer,
    surfaceContainerHigh = AlabasterSurfaceContainerHigh,
    surfaceContainerHighest = AlabasterSurfaceContainerHighest,
    outline = HairlineOutline,
    outlineVariant = HairlineOutlineVariant,
    error = StatusDangerLight,
    onError = Color.White,
    errorContainer = StatusDangerContainerLight,
    onErrorContainer = Color(0xFF410E0B)
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkTealPrimary,
    onPrimary = DarkTealOnPrimary,
    primaryContainer = DarkTealPrimaryContainer,
    onPrimaryContainer = DarkTealOnPrimaryContainer,
    secondary = DarkTerracottaSecondary,
    onSecondary = DarkTerracottaOnSecondary,
    secondaryContainer = DarkTerracottaSecondaryContainer,
    onSecondaryContainer = DarkTerracottaOnSecondaryContainer,
    tertiary = DarkAmberTertiary,
    onTertiary = DarkAmberOnTertiary,
    tertiaryContainer = DarkAmberTertiaryContainer,
    onTertiaryContainer = DarkAmberOnTertiaryContainer,
    background = ObsidianBackground,
    onBackground = IvoryOnSurface,
    surface = ObsidianSurface,
    onSurface = IvoryOnSurface,
    surfaceVariant = ObsidianSurfaceContainer,
    onSurfaceVariant = IvoryOnSurfaceVariant,
    surfaceContainerLowest = ObsidianSurfaceContainerLowest,
    surfaceContainerLow = ObsidianSurfaceContainerLow,
    surfaceContainer = ObsidianSurfaceContainer,
    surfaceContainerHigh = ObsidianSurfaceContainerHigh,
    surfaceContainerHighest = ObsidianSurfaceContainerHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = StatusDangerDark,
    onError = Color(0xFF601410),
    errorContainer = StatusDangerContainerDark,
    onErrorContainer = Color(0xFFF9DEDC)
)

private val PeopleDeskShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

object PeopleDeskThemeTokens {
    val semantic: HrmsSemanticColors
        @Composable get() = LocalHrmsSemanticColors.current
}

@Composable
fun PeopleDeskTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalHrmsSemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = PeopleDeskShapes,
            content = content
        )
    }
}
