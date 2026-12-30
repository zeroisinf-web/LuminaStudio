package com.lumina.media.core.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF262626),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFFE0E0E0),
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFF1F1F1F),
    onSecondaryContainer = Color(0xFFFFFFFF),
    tertiary = Color(0xFFB3B3B3),
    onTertiary = Color(0xFF000000),
    background = ObsidianBg,
    onBackground = InkLight,
    surface = ObsidianSurface,
    onSurface = InkLight,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = InkLightMuted,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = Color(0xFF2A2A2A),
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineStrong,
    error = Color(0xFFF0F0F0),
    onError = Color(0xFF000000)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF000000),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE5E5E5),
    onPrimaryContainer = Color(0xFF000000),
    secondary = Color(0xFF262626),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFECECEC),
    onSecondaryContainer = Color(0xFF000000),
    tertiary = Color(0xFF525252),
    onTertiary = Color(0xFFFFFFFF),
    background = CloudBg,
    onBackground = InkDark,
    surface = CloudSurface,
    onSurface = InkDark,
    surfaceVariant = CloudSurfaceElevated,
    onSurfaceVariant = InkDarkMuted,
    surfaceContainerLowest = CloudSurface,
    surfaceContainerLow = CloudBg,
    surfaceContainer = CloudSurfaceElevated,
    surfaceContainerHigh = CloudSurfaceHigh,
    surfaceContainerHighest = Color(0xFFD4D4D4),
    outline = CloudOutline,
    outlineVariant = Color(0x38000000),
    error = Color(0xFF171717),
    onError = Color(0xFFFFFFFF)
)

val LuminaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun LuminaTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    appFont: AppFont = AppFont.GOOGLE_SANS,
    fontScale: Float = 1f,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val typography = androidx.compose.runtime.remember(appFont, fontScale) {
        buildTypography(appFont, fontScale)
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        shapes = LuminaShapes
    ) {
        // CRITICAL FIX: MaterialTheme alone leaves LocalContentColor = Color.Black!
        // Always bind LocalContentColor to onBackground so text & icons never vanish on black!
        CompositionLocalProvider(LocalContentColor provides colorScheme.onBackground) {
            content()
        }
    }
}
