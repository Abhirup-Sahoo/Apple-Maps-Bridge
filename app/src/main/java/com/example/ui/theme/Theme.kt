package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import com.example.data.ThemeMode

private val LightColorScheme = lightColorScheme(
    primary = BridgeBlue,
    onPrimary = WarmSurfaceLight,
    primaryContainer = BridgeBlueContainerLight,
    onPrimaryContainer = BridgeBlue,
    background = WarmBackgroundLight,
    onBackground = WarmTextPrimaryLight,
    surface = WarmSurfaceLight,
    onSurface = WarmTextPrimaryLight,
    surfaceVariant = WarmSurfaceVariantLight,
    onSurfaceVariant = WarmTextSecondaryLight,
    outlineVariant = WarmOutlineLight,
    error = ErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

private val DarkColorScheme = darkColorScheme(
    primary = BridgeBlueDark,
    onPrimary = CharcoalBackgroundDark,
    primaryContainer = BridgeBlueContainerDark,
    onPrimaryContainer = BridgeBlueDark,
    background = CharcoalBackgroundDark,
    onBackground = CharcoalTextPrimaryDark,
    surface = CharcoalSurfaceDark,
    onSurface = CharcoalTextPrimaryDark,
    surfaceVariant = CharcoalSurfaceVariantDark,
    onSurfaceVariant = CharcoalTextSecondaryDark,
    outlineVariant = CharcoalOutlineDark,
    error = ErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark
)

@Composable
fun AppleMapsBridgeTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    MaterialTheme(
        colorScheme = if (useDark) DarkColorScheme else LightColorScheme,
        typography = BridgeTypography,
        content = content
    )
}
