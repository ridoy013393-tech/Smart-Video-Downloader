package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

@Immutable
data class AppPalette(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val card: Color,
    val border: Color,
    val primary: Color,
    val primaryContainer: Color,
    val primaryContainerHighlight: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val secondaryContainer: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val error: Color,
    val errorContainer: Color,
    val onError: Color,
    val onErrorContainer: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val floatingNavBg: Color
)

val DarkAppPalette = AppPalette(
    isDark = true,
    bg = Color(0xFF0B0D14),
    surface = Color(0xFF141722),
    surfaceVariant = Color(0xFF281D4D),
    card = Color(0xFF1A1E2C),
    border = Color(0xFF282D42),
    primary = Color(0xFFB49BFF),
    primaryContainer = Color(0xFF2A1E52),
    primaryContainerHighlight = Color(0xFF3A2970),
    onPrimaryContainer = Color(0xFFE6DDFF),
    secondary = Color(0xFF38BDF8),
    secondaryContainer = Color(0xFF0E293D),
    textPrimary = Color(0xFFF3F4F8),
    textSecondary = Color(0xFF9AA3B8),
    textMuted = Color(0xFFC2C8D6),
    error = Color(0xFFFB7185),
    errorContainer = Color(0xFF3B121D),
    onError = Color(0xFF4C0519),
    onErrorContainer = Color(0xFFFFD5DC),
    success = Color(0xFF34D399),
    successContainer = Color(0xFF0A3326),
    warning = Color(0xFFFBBF24),
    floatingNavBg = Color(0xFF171B29)
)

val LightAppPalette = AppPalette(
    isDark = false,
    bg = Color(0xFFF4F6FB),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEDE9FE),
    card = Color(0xFFFFFFFF),
    border = Color(0xFFE2E8F0),
    primary = Color(0xFF5B3CE0),
    primaryContainer = Color(0xFFEDE9FE),
    primaryContainerHighlight = Color(0xFFDDD6FE),
    onPrimaryContainer = Color(0xFF311B92),
    secondary = Color(0xFF0284C7),
    secondaryContainer = Color(0xFFE0F2FE),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    textMuted = Color(0xFF64748B),
    error = Color(0xFFE11D48),
    errorContainer = Color(0xFFFFF1F2),
    onError = Color(0xFFFFFFFF),
    onErrorContainer = Color(0xFF881337),
    success = Color(0xFF059669),
    successContainer = Color(0xFFECFDF5),
    warning = Color(0xFFD97706),
    floatingNavBg = Color(0xFFFFFFFF)
)

internal var activeAppPalette by mutableStateOf(DarkAppPalette)

val isAppDarkTheme: Boolean
    get() = activeAppPalette.isDark

// Reactive semantic tokens backed by activeAppPalette so switching Dark <-> Light updates every screen live
val ElegantDarkBg: Color
    get() = activeAppPalette.bg
val ElegantDarkSurface: Color
    get() = activeAppPalette.surface
val ElegantDarkSurfaceVariant: Color
    get() = activeAppPalette.surfaceVariant
val ElegantDarkCard: Color
    get() = activeAppPalette.card
val ElegantDarkBorder: Color
    get() = activeAppPalette.border

val ElegantLavender: Color
    get() = activeAppPalette.primary
val ElegantDeepPlum: Color
    get() = activeAppPalette.primaryContainer
val ElegantPlumContainer: Color
    get() = activeAppPalette.primaryContainerHighlight
val ElegantPlumLight: Color
    get() = activeAppPalette.onPrimaryContainer

val AccentCyan: Color
    get() = activeAppPalette.secondary
val AccentCyanContainer: Color
    get() = activeAppPalette.secondaryContainer

val ElegantTextPrimary: Color
    get() = activeAppPalette.textPrimary
val ElegantTextSecondary: Color
    get() = activeAppPalette.textSecondary
val ElegantTextMuted: Color
    get() = activeAppPalette.textMuted

val ElegantError: Color
    get() = activeAppPalette.error
val ElegantErrorContainer: Color
    get() = activeAppPalette.errorContainer
val ElegantOnError: Color
    get() = activeAppPalette.onError
val ElegantOnErrorContainer: Color
    get() = activeAppPalette.onErrorContainer

val ElegantSuccess: Color
    get() = activeAppPalette.success
val ElegantSuccessContainer: Color
    get() = activeAppPalette.successContainer

val WarningAmber: Color
    get() = activeAppPalette.warning

val FloatingNavBackground: Color
    get() = activeAppPalette.floatingNavBg

// Legacy alias mappings for components
val PrimaryBlue: Color
    get() = ElegantLavender
val PrimaryBlueDark: Color
    get() = ElegantLavender
val PrimaryLight: Color
    get() = ElegantPlumContainer

val SecondaryIndigo: Color
    get() = ElegantDeepPlum
val SecondaryIndigoDark: Color
    get() = ElegantLavender

val TertiaryEmerald: Color
    get() = ElegantSuccess
val TertiaryEmeraldDark: Color
    get() = ElegantSuccess

val ErrorRed: Color
    get() = ElegantError
val ErrorRedDark: Color
    get() = ElegantError

val DarkBg = Color(0xFF0B0D14)
val DarkSurface = Color(0xFF141722)
val DarkSurfaceVariant = Color(0xFF281D4D)
val DarkCard = Color(0xFF1A1E2C)
val DarkBorder = Color(0xFF282D42)
val DarkTextPrimary = Color(0xFFF3F4F8)
val DarkTextSecondary = Color(0xFF9AA3B8)

val LightBg = Color(0xFFF4F6FB)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFEDE9FE)
val LightCard = Color(0xFFFFFFFF)
val LightBorder = Color(0xFFE2E8F0)
val LightTextPrimary = Color(0xFF0F172A)
val LightTextSecondary = Color(0xFF475569)
