package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color

enum class ThemePreference(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

private val StudioDarkColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1E3A8A),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = StudioCyan,
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = Color(0xFF164E63),
    onSecondaryContainer = Color(0xFFCFFAFE),
    tertiary = StudioViolet,
    onTertiary = Color.White,
    background = ObsidianBg,
    onBackground = DarkOnSurface,
    surface = DarkroomSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkroomSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkroomOutline,
    outlineVariant = DarkroomOutlineVariant,
    error = StudioRose,
    onError = Color.White
)

private val StudioLightColorScheme = lightColorScheme(
    primary = ElectricBlueDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = Color(0xFF0891B2),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFFAFE),
    onSecondaryContainer = Color(0xFF164E63),
    tertiary = Color(0xFF7C3AED),
    onTertiary = Color.White,
    background = DaylightBg,
    onBackground = LightOnSurface,
    surface = DaylightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = DaylightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = DaylightOutline,
    outlineVariant = DaylightOutlineVariant,
    error = Color(0xFFE11D48),
    onError = Color.White
)

@Composable
fun PhotoStudioProTheme(
    themePreference: ThemePreference = ThemePreference.DARK,
    language: AppLanguage = AppLanguage.ENGLISH,
    textScale: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val isDark = when (themePreference) {
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (isDark) StudioDarkColorScheme else StudioLightColorScheme
    val typography = remember(textScale) { buildStudioTypography(textScale) }
    val strings = remember(language) { stringsFor(language) }

    CompositionLocalProvider(LocalStudioStrings provides strings) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}
