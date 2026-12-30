package com.example.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.AppTheme

private val ElegantDarkColorScheme = darkColorScheme(
    primary = DarkAppPalette.primary,
    onPrimary = DarkAppPalette.primaryContainer,
    primaryContainer = DarkAppPalette.primaryContainer,
    onPrimaryContainer = DarkAppPalette.onPrimaryContainer,
    secondary = DarkAppPalette.secondary,
    onSecondary = Color(0xFF042030),
    secondaryContainer = DarkAppPalette.primaryContainerHighlight,
    onSecondaryContainer = DarkAppPalette.onPrimaryContainer,
    tertiary = DarkAppPalette.success,
    onTertiary = Color(0xFF022C22),
    tertiaryContainer = DarkAppPalette.successContainer,
    onTertiaryContainer = DarkAppPalette.success,
    error = DarkAppPalette.error,
    onError = DarkAppPalette.onError,
    errorContainer = DarkAppPalette.errorContainer,
    onErrorContainer = DarkAppPalette.onErrorContainer,
    background = DarkAppPalette.bg,
    onBackground = DarkAppPalette.textPrimary,
    surface = DarkAppPalette.surface,
    onSurface = DarkAppPalette.textPrimary,
    surfaceVariant = DarkAppPalette.card,
    onSurfaceVariant = DarkAppPalette.textSecondary,
    outline = DarkAppPalette.border
)

private val ElegantLightColorScheme = lightColorScheme(
    primary = LightAppPalette.primary,
    onPrimary = Color.White,
    primaryContainer = LightAppPalette.primaryContainer,
    onPrimaryContainer = LightAppPalette.onPrimaryContainer,
    secondary = LightAppPalette.secondary,
    onSecondary = Color.White,
    secondaryContainer = LightAppPalette.secondaryContainer,
    onSecondaryContainer = Color(0xFF0C4A6E),
    tertiary = LightAppPalette.success,
    onTertiary = Color.White,
    tertiaryContainer = LightAppPalette.successContainer,
    onTertiaryContainer = Color(0xFF064E3B),
    error = LightAppPalette.error,
    onError = Color.White,
    errorContainer = LightAppPalette.errorContainer,
    onErrorContainer = LightAppPalette.onErrorContainer,
    background = LightAppPalette.bg,
    onBackground = LightAppPalette.textPrimary,
    surface = LightAppPalette.surface,
    onSurface = LightAppPalette.textPrimary,
    surfaceVariant = LightAppPalette.surfaceVariant,
    onSurfaceVariant = LightAppPalette.textSecondary,
    outline = LightAppPalette.border
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MyApplicationTheme(
    appTheme: AppTheme = AppTheme.SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (appTheme) {
        AppTheme.SYSTEM -> systemDark
        AppTheme.DARK -> true
        AppTheme.LIGHT -> false
    }

    // Update the reactive global palette immediately before composing children
    val targetPalette = if (darkTheme) DarkAppPalette else LightAppPalette
    if (activeAppPalette != targetPalette) {
        activeAppPalette = targetPalette
    }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> ElegantDarkColorScheme
        else -> ElegantLightColorScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = Color.Transparent.toArgb()
                window.navigationBarColor = Color.Transparent.toArgb()
                val windowInsetsController = WindowCompat.getInsetsController(window, view)
                windowInsetsController.isAppearanceLightStatusBars = !darkTheme
                windowInsetsController.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
