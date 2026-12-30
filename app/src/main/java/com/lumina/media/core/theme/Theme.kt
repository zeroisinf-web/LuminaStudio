package com.lumina.media.core.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val DarkColors = darkColorScheme(
    primary = IndigoPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF28245C),
    onPrimaryContainer = Color(0xFFDCD8FF),
    secondary = CyanAccent,
    onSecondary = Color(0xFF06252B),
    secondaryContainer = Color(0xFF0E343C),
    onSecondaryContainer = Color(0xFFB3F3FC),
    tertiary = RoseAccent,
    onTertiary = Color.White,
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
    surfaceContainerHighest = Color(0xFF2C2C3A),
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineStrong,
    error = RoseAccent,
    onError = Color.White
)

private val LightColors = lightColorScheme(
    primary = IndigoDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE8E6FF),
    onPrimaryContainer = Color(0xFF1E1966),
    secondary = Color(0xFF0891B2),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFFAFE),
    onSecondaryContainer = Color(0xFF0E414E),
    tertiary = RoseAccent,
    onTertiary = Color.White,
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
    surfaceContainerHighest = Color(0xFFD8DCE8),
    outline = CloudOutline,
    outlineVariant = Color(0x22000000),
    error = RoseAccent,
    onError = Color.White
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
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) {
                dynamicDarkColorScheme(context).copy(
                    background = ObsidianBg,
                    surface = ObsidianSurface,
                    surfaceContainerLowest = ObsidianBg,
                    surfaceContainerLow = ObsidianSurface
                )
            } else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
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
        typography = LuminaTypography,
        shapes = LuminaShapes,
        content = content
    )
}
