package com.nexvault.files.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.nexvault.files.domain.model.ThemeMode

@Immutable
data class NexVaultExtras(
    val hairline: Color,
    val surfaceElevated: Color,
    val surfaceSubtle: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accentTint: Color,
    val success: Color,
    val successTint: Color,
    val warning: Color,
    val warningTint: Color,
    val danger: Color,
    val dangerTint: Color,
    val isDark: Boolean
)

private val LightExtras = NexVaultExtras(
    hairline = Slate200,
    surfaceElevated = Color.White,
    surfaceSubtle = Slate100,
    textPrimary = NavySlate,
    textSecondary = Slate600,
    textTertiary = Slate400,
    accentTint = ElectricBlueTintLight,
    success = Emerald,
    successTint = EmeraldSoft,
    warning = Amber,
    warningTint = AmberSoft,
    danger = Crimson,
    dangerTint = CrimsonSoft,
    isDark = false
)

private val DarkExtras = NexVaultExtras(
    hairline = AmoledBorder,
    surfaceElevated = AmoledSurface,
    surfaceSubtle = AmoledSurfaceHigh,
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Slate400,
    textTertiary = Slate500,
    accentTint = ElectricBlueTintDark,
    success = Color(0xFF34D399),
    successTint = EmeraldDarkSoft,
    warning = Color(0xFFFBBF24),
    warningTint = AmberDarkSoft,
    danger = Color(0xFFF87171),
    dangerTint = CrimsonDarkSoft,
    isDark = true
)

val LocalNexVaultExtras = staticCompositionLocalOf { LightExtras }

private val LightColorScheme = lightColorScheme(
    primary = ElectricBlue,
    onPrimary = Color.White,
    primaryContainer = ElectricBlueTintLight,
    onPrimaryContainer = NavySlate,
    secondary = NavySlate,
    onSecondary = Color.White,
    secondaryContainer = Slate100,
    onSecondaryContainer = NavySlate,
    tertiary = Cyan,
    background = Slate50,
    onBackground = NavySlate,
    surface = Color.White,
    onSurface = NavySlate,
    surfaceVariant = Slate100,
    onSurfaceVariant = Slate600,
    outline = Slate300,
    outlineVariant = Slate200,
    error = Crimson,
    onError = Color.White,
    errorContainer = CrimsonSoft,
    onErrorContainer = Crimson
)

private val AmoledDarkColorScheme = darkColorScheme(
    primary = ElectricBlueLight,
    onPrimary = Color.White,
    primaryContainer = ElectricBlueTintDark,
    onPrimaryContainer = Color(0xFFBFDBFE),
    secondary = Color(0xFFE2E8F0),
    onSecondary = NavySlate,
    secondaryContainer = AmoledSurfaceHigh,
    onSecondaryContainer = Color(0xFFE2E8F0),
    tertiary = Color(0xFF22D3EE),
    background = AmoledBlack,
    onBackground = Color(0xFFF8FAFC),
    surface = AmoledSurface,
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = AmoledSurfaceHigh,
    onSurfaceVariant = Slate400,
    outline = Slate700,
    outlineVariant = AmoledBorder,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = CrimsonDarkSoft,
    onErrorContainer = Color(0xFFFCA5A5)
)

object NexVaultTheme {
    val extras: NexVaultExtras
        @Composable get() = LocalNexVaultExtras.current
}

@Composable
fun NexVaultTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.AMOLED_DARK -> true
    }

    val colorScheme = if (darkTheme) AmoledDarkColorScheme else LightColorScheme
    val extras = if (darkTheme) DarkExtras else LightExtras

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = colorScheme.background.toArgb()
                window.navigationBarColor = colorScheme.background.toArgb()
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalNexVaultExtras provides extras) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NexVaultTypography,
            shapes = NexVaultShapes,
            content = content
        )
    }
}
