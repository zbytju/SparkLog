package com.sparklog.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.sparklog.app.data.model.AppThemeMode

@Immutable
data class SparkExtendedColors(
    val paperCard: Color,
    val hairline: Color,
    val inkMuted: Color,
    val amber: Color,
    val amberContainer: Color,
    val onAmberContainer: Color,
    val heatmapScale: List<Color>,
    val isDark: Boolean
)

val LocalSparkColors = staticCompositionLocalOf {
    SparkExtendedColors(
        paperCard = PaperCardLight,
        hairline = PaperBorderLight,
        inkMuted = InkMutedLight,
        amber = AmberAccentLight,
        amberContainer = AmberContainerLight,
        onAmberContainer = OnAmberContainerLight,
        heatmapScale = HeatmapLight,
        isDark = false
    )
}

private val LightColors = lightColorScheme(
    primary = CeladonPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = CeladonContainerLight,
    onPrimaryContainer = OnCeladonContainerLight,
    secondary = AmberAccentLight,
    onSecondary = Color.White,
    secondaryContainer = AmberContainerLight,
    onSecondaryContainer = OnAmberContainerLight,
    background = PaperBgLight,
    onBackground = InkPrimaryLight,
    surface = PaperCardLight,
    onSurface = InkPrimaryLight,
    surfaceVariant = PaperSurfaceVariantLight,
    onSurfaceVariant = InkSecondaryLight,
    outline = PaperBorderLight,
    outlineVariant = PaperBorderLight,
    error = TerracottaDangerLight,
    errorContainer = TerracottaContainerLight
)

private val DarkColors = darkColorScheme(
    primary = CeladonPrimaryDark,
    onPrimary = Color(0xFF0F2621),
    primaryContainer = CeladonContainerDark,
    onPrimaryContainer = OnCeladonContainerDark,
    secondary = AmberAccentDark,
    onSecondary = Color(0xFF2B1B09),
    secondaryContainer = AmberContainerDark,
    onSecondaryContainer = OnAmberContainerDark,
    background = PaperBgDark,
    onBackground = InkPrimaryDark,
    surface = PaperCardDark,
    onSurface = InkPrimaryDark,
    surfaceVariant = PaperSurfaceVariantDark,
    onSurfaceVariant = InkSecondaryDark,
    outline = PaperBorderDark,
    outlineVariant = PaperBorderDark,
    error = TerracottaDangerDark,
    errorContainer = TerracottaContainerDark
)

@Composable
fun SparkLogTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val extended = if (useDark) {
        SparkExtendedColors(
            paperCard = PaperCardDark,
            hairline = PaperBorderDark,
            inkMuted = InkMutedDark,
            amber = AmberAccentDark,
            amberContainer = AmberContainerDark,
            onAmberContainer = OnAmberContainerDark,
            heatmapScale = HeatmapDark,
            isDark = true
        )
    } else {
        SparkExtendedColors(
            paperCard = PaperCardLight,
            hairline = PaperBorderLight,
            inkMuted = InkMutedLight,
            amber = AmberAccentLight,
            amberContainer = AmberContainerLight,
            onAmberContainer = OnAmberContainerLight,
            heatmapScale = HeatmapLight,
            isDark = false
        )
    }

    CompositionLocalProvider(LocalSparkColors provides extended) {
        MaterialTheme(
            colorScheme = if (useDark) DarkColors else LightColors,
            typography = SparkTypography,
            content = content
        )
    }
}
