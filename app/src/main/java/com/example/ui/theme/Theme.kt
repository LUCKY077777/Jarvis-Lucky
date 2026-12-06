package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val JarvisDarkColorScheme = darkColorScheme(
    primary = JarvisCyan,
    onPrimary = JarvisBackground,
    primaryContainer = JarvisCyanDim.copy(alpha = 0.22f),
    onPrimaryContainer = JarvisCyan,
    secondary = JarvisElectricBlue,
    onSecondary = JarvisTextPrimary,
    secondaryContainer = JarvisElectricBlue.copy(alpha = 0.20f),
    onSecondaryContainer = JarvisTextPrimary,
    tertiary = JarvisPurple,
    onTertiary = JarvisTextPrimary,
    tertiaryContainer = JarvisPurple.copy(alpha = 0.22f),
    onTertiaryContainer = JarvisTextPrimary,
    background = JarvisBackground,
    onBackground = JarvisTextPrimary,
    surface = JarvisSecondaryBackground,
    onSurface = JarvisTextPrimary,
    surfaceVariant = JarvisSurfaceElevated,
    onSurfaceVariant = JarvisTextSecondary,
    outline = JarvisSurfaceBorder,
    outlineVariant = JarvisCyan.copy(alpha = 0.24f),
    error = JarvisRed,
    onError = Color.White,
    errorContainer = JarvisRed.copy(alpha = 0.18f),
    onErrorContainer = JarvisRed,
)

private val JarvisLightColorScheme = lightColorScheme(
    primary = JarvisObsidian,
    onPrimary = Color.White,
    primaryContainer = JarvisLightSurface,
    onPrimaryContainer = JarvisLightTextPrimary,
    secondary = JarvisElectricBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8F0FE),
    onSecondaryContainer = JarvisLightTextPrimary,
    tertiary = JarvisPurple,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF3E8FF),
    onTertiaryContainer = JarvisLightTextPrimary,
    background = JarvisLightBackground,
    onBackground = JarvisLightTextPrimary,
    surface = JarvisLightSurface,
    onSurface = JarvisLightTextPrimary,
    surfaceVariant = JarvisLightSurface,
    onSurfaceVariant = JarvisLightTextSecondary,
    outline = JarvisLightBorder,
    outlineVariant = Color(0xFFD1D5DB),
    error = Color(0xFFD93025),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF991B1B),
)

val JarvisShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun JarvisTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = if (darkTheme) JarvisDarkColorScheme else JarvisLightColorScheme,
        typography = JarvisTypography,
        shapes = JarvisShapes,
        content = content,
    )
}

@Composable
fun MyApplicationTheme(content: @Composable () -> Unit) {
    JarvisTheme(darkTheme = false, content = content)
}
