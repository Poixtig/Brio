package com.poixtig.brio.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.poixtig.brio.data.prefs.ThemeMode

data class BrioPalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val pink: Color,
    val blue: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val border: Color
)

val BrioLightPalette = BrioPalette(
    isDark = false,
    background = Color(0xFFF4F5F7),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFE9ECF0),
    pink = Color(0xFFFB7299),
    blue = Color(0xFF00AEEC),
    textPrimary = Color(0xFF18191C),
    textSecondary = Color(0xFF61666D),
    border = Color(0x18000000)
)

val BrioDarkPalette = BrioPalette(
    isDark = true,
    background = Color(0xFF121418),
    surface = Color(0xFF1D2129),
    surfaceElevated = Color(0xFF282E38),
    pink = Color(0xFFFB7299),
    blue = Color(0xFF00AEEC),
    textPrimary = Color(0xFFF1F2F3),
    textSecondary = Color(0xFF9499A0),
    border = Color(0x24FFFFFF)
)

val LocalBrioPalette = staticCompositionLocalOf { BrioLightPalette }

@Composable
fun BrioTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    CompositionLocalProvider(LocalBrioPalette provides if (dark) BrioDarkPalette else BrioLightPalette) {
        content()
    }
}
