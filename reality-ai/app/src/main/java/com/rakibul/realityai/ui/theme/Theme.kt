package com.rakibul.realityai.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkScheme = darkColorScheme(
    primary = AccentTeal,
    secondary = AccentCyan,
    tertiary = AccentTealDim,
    background = InkBackground,
    surface = InkSurface,
    surfaceVariant = InkSurfaceElevated,
    onBackground = InkText,
    onSurface = InkText,
    onSurfaceVariant = InkTextSecondary,
    outline = InkBorder,
    error = ErrorRed,
)

private val LightScheme = lightColorScheme(
    primary = AccentTealDim,
    secondary = AccentCyan,
    tertiary = AccentTeal,
    background = LightBackground,
    surface = LightSurface,
    surfaceVariant = LightSurfaceElevated,
    onBackground = LightText,
    onSurface = LightText,
    onSurfaceVariant = LightTextSecondary,
    outline = LightBorder,
    error = Color(0xFFDC2626),
)

/**
 * Reality AI theme. Dark is the default premium look; light follows the
 * system setting so the app stays usable in bright environments.
 */
@Composable
fun RealityAiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkScheme else LightScheme,
        typography = RealityAiTypography,
        content = content,
    )
}
