package com.dnex.manager.ui.theme

import android.app.Activity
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
import com.dnex.manager.domain.model.ThemePreset

@Immutable
data class DnexExtras(
    val hairline: Color,
    val surfaceElevated: Color,
    val surfaceSubtle: Color,
    val frostedCard: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accentTint: Color,
    val focusRing: Color,
    val goldAccent: Color,
    val success: Color,
    val successTint: Color,
    val warning: Color,
    val warningTint: Color,
    val danger: Color,
    val dangerTint: Color,
    val isDark: Boolean,
    val preset: ThemePreset
)

private val ExecutiveSlateExtras = DnexExtras(
    hairline = Slate200,
    surfaceElevated = Color.White,
    surfaceSubtle = Slate100,
    frostedCard = Color.White.copy(alpha = 0.96f),
    textPrimary = NavySlate,
    textSecondary = Slate600,
    textTertiary = Slate400,
    accentTint = ElectricBlueTintLight,
    focusRing = ElectricBlue,
    goldAccent = ChampagneGold,
    success = Emerald,
    successTint = EmeraldSoft,
    warning = Amber,
    warningTint = AmberSoft,
    danger = Crimson,
    dangerTint = CrimsonSoft,
    isDark = false,
    preset = ThemePreset.EXECUTIVE_SLATE
)

private val ObsidianGoldExtras = DnexExtras(
    hairline = ObsidianBorder,
    surfaceElevated = ObsidianSurface,
    surfaceSubtle = ObsidianSurfaceHigh,
    frostedCard = ObsidianSurface.copy(alpha = 0.92f),
    textPrimary = Color(0xFFF5F3ED),
    textSecondary = Color(0xFFA6AAB6),
    textTertiary = Color(0xFF6B7280),
    accentTint = ChampagneGoldSoft,
    focusRing = ChampagneGoldBright,
    goldAccent = ChampagneGold,
    success = Color(0xFF34D399),
    successTint = EmeraldDarkSoft,
    warning = Color(0xFFFBBF24),
    warningTint = AmberDarkSoft,
    danger = Color(0xFFF87171),
    dangerTint = CrimsonDarkSoft,
    isDark = true,
    preset = ThemePreset.OBSIDIAN_GOLD
)

private val PearlLightExtras = DnexExtras(
    hairline = PearlBorder,
    surfaceElevated = PearlSurface,
    surfaceSubtle = PearlSurfaceSubtle,
    frostedCard = Color.White.copy(alpha = 0.98f),
    textPrimary = PearlText,
    textSecondary = Color(0xFF4B5563),
    textTertiary = Color(0xFF9CA3AF),
    accentTint = Color(0xFFEEF2FF),
    focusRing = ElectricBlueDark,
    goldAccent = Color(0xFFB48A1E),
    success = Emerald,
    successTint = EmeraldSoft,
    warning = Amber,
    warningTint = AmberSoft,
    danger = Crimson,
    dangerTint = CrimsonSoft,
    isDark = false,
    preset = ThemePreset.PEARL_LIGHT
)

private val AmoledMidnightExtras = DnexExtras(
    hairline = AmoledBorder,
    surfaceElevated = AmoledSurface,
    surfaceSubtle = AmoledSurfaceHigh,
    frostedCard = AmoledSurface.copy(alpha = 0.95f),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Slate400,
    textTertiary = Slate500,
    accentTint = ElectricBlueTintDark,
    focusRing = Color(0xFF60A5FA),
    goldAccent = ChampagneGold,
    success = Color(0xFF34D399),
    successTint = EmeraldDarkSoft,
    warning = Color(0xFFFBBF24),
    warningTint = AmberDarkSoft,
    danger = Color(0xFFF87171),
    dangerTint = CrimsonDarkSoft,
    isDark = true,
    preset = ThemePreset.AMOLED_MIDNIGHT
)

val LocalDnexExtras = staticCompositionLocalOf { ExecutiveSlateExtras }

private val ExecutiveSlateScheme = lightColorScheme(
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

private val ObsidianGoldScheme = darkColorScheme(
    primary = ChampagneGold,
    onPrimary = ObsidianBg,
    primaryContainer = ChampagneGoldSoft,
    onPrimaryContainer = ChampagneGoldBright,
    secondary = Color(0xFFE5E7EB),
    onSecondary = ObsidianBg,
    secondaryContainer = ObsidianSurfaceHigh,
    onSecondaryContainer = Color(0xFFF5F3ED),
    tertiary = Color(0xFF60A5FA),
    background = ObsidianBg,
    onBackground = Color(0xFFF5F3ED),
    surface = ObsidianSurface,
    onSurface = Color(0xFFF5F3ED),
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = Color(0xFFA6AAB6),
    outline = Color(0xFF3A4256),
    outlineVariant = ObsidianBorder,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = CrimsonDarkSoft,
    onErrorContainer = Color(0xFFFCA5A5)
)

private val PearlLightScheme = lightColorScheme(
    primary = ElectricBlueDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEEF2FF),
    onPrimaryContainer = PearlText,
    secondary = Color(0xFF374151),
    onSecondary = Color.White,
    secondaryContainer = PearlSurfaceSubtle,
    onSecondaryContainer = PearlText,
    tertiary = Cyan,
    background = PearlBg,
    onBackground = PearlText,
    surface = PearlSurface,
    onSurface = PearlText,
    surfaceVariant = PearlSurfaceSubtle,
    onSurfaceVariant = Color(0xFF4B5563),
    outline = Color(0xFFD1D5DB),
    outlineVariant = PearlBorder,
    error = Crimson,
    onError = Color.White,
    errorContainer = CrimsonSoft,
    onErrorContainer = Crimson
)

private val AmoledMidnightScheme = darkColorScheme(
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

object DnexTheme {
    val extras: DnexExtras
        @Composable get() = LocalDnexExtras.current
}

@Composable
fun DnexTheme(
    preset: ThemePreset = ThemePreset.EXECUTIVE_SLATE,
    content: @Composable () -> Unit
) {
    val colorScheme = when (preset) {
        ThemePreset.EXECUTIVE_SLATE -> ExecutiveSlateScheme
        ThemePreset.OBSIDIAN_GOLD -> ObsidianGoldScheme
        ThemePreset.PEARL_LIGHT -> PearlLightScheme
        ThemePreset.AMOLED_MIDNIGHT -> AmoledMidnightScheme
    }
    val extras = when (preset) {
        ThemePreset.EXECUTIVE_SLATE -> ExecutiveSlateExtras
        ThemePreset.OBSIDIAN_GOLD -> ObsidianGoldExtras
        ThemePreset.PEARL_LIGHT -> PearlLightExtras
        ThemePreset.AMOLED_MIDNIGHT -> AmoledMidnightExtras
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = colorScheme.background.toArgb()
                window.navigationBarColor = colorScheme.background.toArgb()
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !extras.isDark
                controller.isAppearanceLightNavigationBars = !extras.isDark
            }
        }
    }

    CompositionLocalProvider(LocalDnexExtras provides extras) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = DnexTypography,
            shapes = DnexShapes,
            content = content
        )
    }
}
