package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.core.model.ThemeMode

private val DarkColorScheme = darkColorScheme(
    primary = MyTubeRed,
    onPrimary = ObsidianTextPrimary,
    primaryContainer = MyTubeRedContainerDark,
    onPrimaryContainer = MyTubeRedBright,
    secondary = ObsidianTextSecondary,
    onSecondary = ObsidianBackground,
    secondaryContainer = ObsidianSurfaceHigh,
    onSecondaryContainer = ObsidianTextPrimary,
    tertiary = VerifiedBlue,
    onTertiary = ObsidianBackground,
    background = ObsidianBackground,
    onBackground = ObsidianTextPrimary,
    surface = ObsidianSurface,
    onSurface = ObsidianTextPrimary,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = ObsidianTextSecondary,
    surfaceContainerLowest = ObsidianBackground,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = Color(0xFF282833),
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
    error = Color(0xFFFF453A),
    onError = ObsidianTextPrimary
)

private val LightColorScheme = lightColorScheme(
    primary = MyTubeRedDeep,
    onPrimary = StudioSurface,
    primaryContainer = MyTubeRedContainerLight,
    onPrimaryContainer = MyTubeRedDeep,
    secondary = StudioTextSecondary,
    onSecondary = StudioSurface,
    secondaryContainer = StudioSurfaceElevated,
    onSecondaryContainer = StudioTextPrimary,
    tertiary = Color(0xFF0A66C2),
    onTertiary = StudioSurface,
    background = StudioBackground,
    onBackground = StudioTextPrimary,
    surface = StudioSurface,
    onSurface = StudioTextPrimary,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = StudioTextSecondary,
    surfaceContainerLowest = StudioSurface,
    surfaceContainerLow = Color(0xFFF3F3F7),
    surfaceContainer = StudioSurfaceElevated,
    surfaceContainerHigh = StudioSurfaceHigh,
    surfaceContainerHighest = Color(0xFFDADAE4),
    outline = StudioOutline,
    outlineVariant = Color(0xFFE6E6EE),
    error = Color(0xFFD70015),
    onError = StudioSurface
)

val MyTubeShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

val LocalReducedMotion = staticCompositionLocalOf { false }

@Composable
fun MyTubeTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colors = if (useDark) DarkColorScheme else LightColorScheme
    CompositionLocalProvider(LocalReducedMotion provides reducedMotion) {
        MaterialTheme(
            colorScheme = colors,
            typography = MyTubeTypography,
            shapes = MyTubeShapes,
            content = content
        )
    }
}
