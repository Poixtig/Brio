package com.poixtig.onda.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.poixtig.onda.data.prefs.ThemeMode

data class OndaPalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val glassNav: Color,
    /** Dynamic primary brand accent: Sky Blue (#00AEEC) in Light Mode, Sakura Pink (#FB7299) in Dark Mode. */
    val pink: Color,
    val blue: Color,
    val accent: Color,
    val accentText: Color,
    val warning: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val border: Color,
    val focusFill: Color,
    val focusText: Color
)

val OndaLightPalette = OndaPalette(
    isDark = false,
    background = Color(0xFFF2F5FA),
    surface = Color(0xFFFAFAFD),
    surfaceElevated = Color(0xFFE7EEF6),
    glassNav = Color(0xEBFFFFFF),
    pink = Color(0xFF00AEEC),
    blue = Color(0xFF00AEEC),
    accent = Color(0xFF00AEEC),
    accentText = Color(0xFF008AC5),
    warning = Color(0xFFD97706),
    textPrimary = Color(0xFF14171D),
    textSecondary = Color(0xFF4B5563),
    border = Color(0x16000000),
    focusFill = Color(0xFF00AEEC),
    focusText = Color(0xFFFFFFFF)
)

val OndaDarkPalette = OndaPalette(
    isDark = true,
    background = Color(0xFF0C0D10),
    surface = Color(0xFF181A20),
    surfaceElevated = Color(0xFF252832),
    glassNav = Color(0xD81B1E26),
    pink = Color(0xFFFB7299),
    blue = Color(0xFF00AEEC),
    accent = Color(0xFFFB7299),
    accentText = Color(0xFFFB7299),
    warning = Color(0xFFF59E0B),
    textPrimary = Color(0xFFF5F6F8),
    textSecondary = Color(0xFF98A0AE),
    border = Color(0x1EFFFFFF),
    focusFill = Color(0xFFEBEBF0),
    focusText = Color(0xFF111216)
)

val LocalOndaPalette = staticCompositionLocalOf { OndaLightPalette }
val LocalOndaGlassMode = staticCompositionLocalOf { com.poixtig.onda.data.prefs.LiquidGlassMode.BALANCED }
val LocalOndaReduceMotion = staticCompositionLocalOf { false }

@Composable
fun OndaTheme(
    mode: ThemeMode,
    glassMode: com.poixtig.onda.data.prefs.LiquidGlassMode = com.poixtig.onda.data.prefs.LiquidGlassMode.BALANCED,
    reduceMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val dark = when (mode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    CompositionLocalProvider(
        LocalOndaPalette provides if (dark) OndaDarkPalette else OndaLightPalette,
        LocalOndaGlassMode provides glassMode,
        LocalOndaReduceMotion provides reduceMotion
    ) {
        content()
    }
}
