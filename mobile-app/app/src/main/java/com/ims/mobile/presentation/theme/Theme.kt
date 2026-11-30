package com.ims.mobile.presentation.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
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
import com.ims.mobile.data.local.datastore.AppThemeMode
import com.ims.mobile.data.local.datastore.AppThemePalette

// =============================================================================
// 1. THEME 1: ROSE BLUSH  [CB7087, EDBECA, FFD6DC, FFF1E4]
// =============================================================================
private val RoseBlushLightColorScheme = lightColorScheme(
    primary = Rose1_Deep,                       // #CB7087
    onPrimary = Color.White,
    primaryContainer = Rose3_Mist,              // #FFD6DC
    onPrimaryContainer = Color(0xFF5A1E2E),
    secondary = Rose2_Medium,                   // #EDBECA
    onSecondary = Color(0xFF4A1525),
    secondaryContainer = Rose4_Cream,           // #FFF1E4
    onSecondaryContainer = Color(0xFF4A1525),
    background = Rose4_Cream,                   // #FFF1E4 (Canvas)
    onBackground = Color(0xFF2C1018),
    surface = Color.White,
    onSurface = Color(0xFF2C1018),
    surfaceVariant = Rose3_Mist,                // #FFD6DC
    onSurfaceVariant = Color(0xFF7A4250),
    surfaceContainerHighest = Rose2_Medium,
    outline = Color(0xFFE8CAD1),
    outlineVariant = Color(0xFFF5E4E8),
    error = LightError,
    onError = Color.White
)

private val RoseBlushDarkColorScheme = darkColorScheme(
    primary = Rose1_Deep,                       // #CB7087
    onPrimary = Color(0xFF1E0A10),
    primaryContainer = Color(0xFF441824),
    onPrimaryContainer = Rose2_Medium,
    secondary = Rose2_Medium,                   // #EDBECA
    onSecondary = Color(0xFF1E0A10),
    secondaryContainer = Color(0xFF33141D),
    onSecondaryContainer = Rose4_Cream,
    background = Color(0xFF1B0A10),
    onBackground = Rose4_Cream,                 // #FFF1E4
    surface = Color(0xFF261017),
    onSurface = Rose4_Cream,
    surfaceVariant = Color(0xFF361822),
    onSurfaceVariant = Rose2_Medium,
    surfaceContainerHighest = Color(0xFF48202E),
    outline = Color(0xFF5A2B3A),
    outlineVariant = Color(0xFF3B1A25),
    error = DarkError,
    onError = Color(0xFF1B0A10)
)

// =============================================================================
// 2. THEME 2: PLUM SAGE  [774D78, AF8EB1, B7D0CC, F1E3C4]
// =============================================================================
private val PlumSageLightColorScheme = lightColorScheme(
    primary = Plum1_Deep,                       // #774D78
    onPrimary = Color.White,
    primaryContainer = Plum3_Sage,              // #B7D0CC
    onPrimaryContainer = Color(0xFF263D39),
    secondary = Plum2_Medium,                   // #AF8EB1
    onSecondary = Color.White,
    secondaryContainer = Plum4_Almond,          // #F1E3C4
    onSecondaryContainer = Color(0xFF341E34),
    background = Plum4_Almond,                  // #F1E3C4 (Canvas)
    onBackground = Color(0xFF2B162B),
    surface = Color.White,
    onSurface = Color(0xFF2B162B),
    surfaceVariant = Color(0xFFE4DAC0),
    onSurfaceVariant = Color(0xFF5E4B5F),
    surfaceContainerHighest = Plum3_Sage,
    outline = Color(0xFFD4C8AE),
    outlineVariant = Color(0xFFE8E0CE),
    error = LightError,
    onError = Color.White
)

private val PlumSageDarkColorScheme = darkColorScheme(
    primary = Plum2_Medium,                     // #AF8EB1
    onPrimary = Color(0xFF1E111E),
    primaryContainer = Color(0xFF3D233E),
    onPrimaryContainer = Plum3_Sage,
    secondary = Plum3_Sage,                     // #B7D0CC
    onSecondary = Color(0xFF1E111E),
    secondaryContainer = Color(0xFF2E1C2E),
    onSecondaryContainer = Plum4_Almond,
    background = Color(0xFF160E18),
    onBackground = Plum4_Almond,
    surface = Color(0xFF241626),
    onSurface = Plum4_Almond,
    surfaceVariant = Color(0xFF321E35),
    onSurfaceVariant = Color(0xFFB7A5B9),
    surfaceContainerHighest = Color(0xFF442B47),
    outline = Color(0xFF57395B),
    outlineVariant = Color(0xFF362039),
    error = DarkError,
    onError = Color(0xFF160E18)
)

// =============================================================================
// 3. THEME 3: MIDNIGHT TEAL  [0B132B, 1C2541, 3A506B, 5BC0BE]
// =============================================================================
private val MidnightTealLightColorScheme = lightColorScheme(
    primary = Color(0xFF0F766E),                // Crisp Teal
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCCFBF1),
    onPrimaryContainer = Color(0xFF115E59),
    secondary = Midnight3_Ocean,                // #3A506B
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF1F5F9),
    onSecondaryContainer = Midnight1_Dark,
    background = Color(0xFFF8FAFC),
    onBackground = Midnight1_Dark,
    surface = Color.White,
    onSurface = Midnight1_Dark,
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF475569),
    surfaceContainerHighest = Color(0xFFE2E8F0),
    outline = Color(0xFFE2E8F0),
    outlineVariant = Color(0xFFF1F5F9),
    error = LightError,
    onError = Color.White
)

private val MidnightTealDarkColorScheme = darkColorScheme(
    primary = Midnight4_Teal,                   // #5BC0BE (Swatch 4)
    onPrimary = Midnight1_Dark,
    primaryContainer = Color(0xFF133842),
    onPrimaryContainer = Color(0xFF99F6E4),
    secondary = Midnight3_Ocean,                // #3A506B (Swatch 3)
    onSecondary = Color.White,
    secondaryContainer = Midnight2_Slate,       // #1C2541 (Swatch 2)
    onSecondaryContainer = Color(0xFFF8FAFC),
    background = Midnight1_Dark,                // #0B132B (Swatch 1)
    onBackground = Color(0xFFF8FAFC),
    surface = Midnight2_Slate,                  // #1C2541 (Cards)
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF223152),
    onSurfaceVariant = Color(0xFF94A3B8),
    surfaceContainerHighest = Midnight3_Ocean,  // #3A506B
    outline = Color(0xFF2C3E61),
    outlineVariant = Color(0xFF18233C),
    error = DarkError,
    onError = Midnight1_Dark
)

@Immutable
data class AppSemanticColors(
    val background: Color,
    val surface: Color,
    val secondarySurface: Color,
    val cardSurface: Color,
    val elevatedSurface: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val mutedText: Color,
    val border: Color,
    val subtleBorder: Color,
    val accent: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val error: Color,
    val onError: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val info: Color,
    val onInfo: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
    val isDark: Boolean
)

val LocalAppSemanticColors = staticCompositionLocalOf {
    AppSemanticColors(
        background = Color(0xFFF8FAFC),
        surface = Color.White,
        secondarySurface = Color(0xFFF1F5F9),
        cardSurface = Color.White,
        elevatedSurface = Color(0xFFE2E8F0),
        primaryText = Midnight1_Dark,
        secondaryText = Color(0xFF475569),
        mutedText = Color(0xFF94A3B8),
        border = Color(0xFFE2E8F0),
        subtleBorder = Color(0xFFF1F5F9),
        accent = Color(0xFF0F766E),
        onAccent = Color.White,
        accentContainer = Color(0xFFCCFBF1),
        onAccentContainer = Color(0xFF115E59),
        success = LightSuccess,
        onSuccess = Color.White,
        successContainer = LightSuccessContainer,
        onSuccessContainer = LightOnSuccessContainer,
        warning = LightWarning,
        onWarning = Color.White,
        warningContainer = LightWarningContainer,
        onWarningContainer = LightOnWarningContainer,
        error = LightError,
        onError = Color.White,
        errorContainer = LightErrorContainer,
        onErrorContainer = LightOnErrorContainer,
        info = LightInfo,
        onInfo = Color.White,
        infoContainer = LightInfoContainer,
        onInfoContainer = LightOnInfoContainer,
        isDark = false
    )
}

object AppColors {
    val current: AppSemanticColors
        @Composable
        get() = LocalAppSemanticColors.current
}

@Composable
fun IMSTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    themePalette: AppThemePalette = AppThemePalette.MIDNIGHT_TEAL,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme: ColorScheme = when (themePalette) {
        AppThemePalette.ROSE_BLUSH -> if (isDark) RoseBlushDarkColorScheme else RoseBlushLightColorScheme
        AppThemePalette.PLUM_SAGE -> if (isDark) PlumSageDarkColorScheme else PlumSageLightColorScheme
        AppThemePalette.MIDNIGHT_TEAL -> if (isDark) MidnightTealDarkColorScheme else MidnightTealLightColorScheme
    }

    val semanticColors = AppSemanticColors(
        background = colorScheme.background,
        surface = colorScheme.surface,
        secondarySurface = colorScheme.secondaryContainer,
        cardSurface = colorScheme.surface,
        elevatedSurface = colorScheme.surfaceContainerHighest,
        primaryText = colorScheme.onSurface,
        secondaryText = colorScheme.onSurfaceVariant,
        mutedText = if (isDark) Color(0xFF8C98A8) else Color(0xFF6B7280),
        border = colorScheme.outline,
        subtleBorder = colorScheme.outlineVariant,
        accent = colorScheme.primary,
        onAccent = colorScheme.onPrimary,
        accentContainer = colorScheme.primaryContainer,
        onAccentContainer = colorScheme.onPrimaryContainer,
        success = if (isDark) DarkSuccess else LightSuccess,
        onSuccess = if (isDark) Color.Black else Color.White,
        successContainer = if (isDark) DarkSuccessContainer else LightSuccessContainer,
        onSuccessContainer = if (isDark) DarkOnSuccessContainer else LightOnSuccessContainer,
        warning = if (isDark) DarkWarning else LightWarning,
        onWarning = if (isDark) Color.Black else Color.White,
        warningContainer = if (isDark) DarkWarningContainer else LightWarningContainer,
        onWarningContainer = if (isDark) DarkOnWarningContainer else LightOnWarningContainer,
        error = if (isDark) DarkError else LightError,
        onError = if (isDark) Color.Black else Color.White,
        errorContainer = if (isDark) DarkErrorContainer else LightErrorContainer,
        onErrorContainer = if (isDark) DarkOnErrorContainer else LightOnErrorContainer,
        info = if (isDark) DarkInfo else LightInfo,
        onInfo = if (isDark) Color.Black else Color.White,
        infoContainer = if (isDark) DarkInfoContainer else LightInfoContainer,
        onInfoContainer = if (isDark) DarkOnInfoContainer else LightOnInfoContainer,
        isDark = isDark
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                @Suppress("DEPRECATION")
                if (android.os.Build.VERSION.SDK_INT < 35) {
                    window.statusBarColor = colorScheme.background.toArgb()
                    window.navigationBarColor = colorScheme.surface.toArgb()
                }
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = !isDark
                insetsController.isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    CompositionLocalProvider(LocalAppSemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
