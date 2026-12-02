package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

enum class ThemePreference(val label: String) {
    DARK("Studio Dark"),
    LIGHT("Clean White"),
    SYSTEM("Follow System");

    companion object {
        fun fromName(name: String?): ThemePreference =
            entries.firstOrNull { it.name == name } ?: DARK
    }
}

private val StudioDarkColorScheme = darkColorScheme(
    primary = ElectricBlueBright,
    onPrimary = PureWhite,
    primaryContainer = ElectricBlueContainerDark,
    onPrimaryContainer = ElectricBlueGlow,
    secondary = CyanAccent,
    onSecondary = PureWhite,
    secondaryContainer = StudioSurfaceHighlight,
    onSecondaryContainer = PureWhite,
    tertiary = PureWhite,
    onTertiary = ObsidianBlack,
    background = StudioBlack,
    onBackground = PureWhite,
    surface = StudioSurface,
    onSurface = PureWhite,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = SlateLight,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = StudioSurface,
    surfaceContainer = StudioSurfaceElevated,
    surfaceContainerHigh = StudioSurfaceHighlight,
    outline = StudioBorderDark,
    outlineVariant = StudioSurfaceHighlight,
    error = CrimsonError,
    onError = PureWhite
)

private val StudioLightColorScheme = lightColorScheme(
    primary = ElectricBlue,
    onPrimary = PureWhite,
    primaryContainer = ElectricBlueContainerLight,
    onPrimaryContainer = ElectricBlueDeep,
    secondary = CyanAccent,
    onSecondary = PureWhite,
    secondaryContainer = LightSurface,
    onSecondaryContainer = StudioBlack,
    tertiary = StudioBlack,
    onTertiary = PureWhite,
    background = CrispPaper,
    onBackground = StudioBlack,
    surface = PureWhite,
    onSurface = StudioBlack,
    surfaceVariant = LightSurface,
    onSurfaceVariant = SlateMuted,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = CrispPaper,
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightBorder,
    outline = LightBorder,
    outlineVariant = LightBorder,
    error = CrimsonError,
    onError = PureWhite
)

val StudioShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun ZChiLucxsTheme(
    themePreference: ThemePreference = ThemePreference.DARK,
    content: @Composable () -> Unit
) {
    val isDark = when (themePreference) {
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (isDark) StudioDarkColorScheme else StudioLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = StudioTypography,
        shapes = StudioShapes,
        content = content
    )
}
