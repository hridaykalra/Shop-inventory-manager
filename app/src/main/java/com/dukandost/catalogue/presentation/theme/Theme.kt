package com.dukandost.catalogue.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.graphics.Color

private val Leaf = Color(0xFF237A57)
private val Saffron = Color(0xFFF4B942)
private val Light = lightColorScheme(
    primary = Leaf,
    onPrimary = Color.White,
    secondary = Saffron,
    background = Color(0xFFF7F8F5),
    surface = Color.White,
    onSurface = Color(0xFF1D2922),
)
private val Dark = darkColorScheme(primary = Color(0xFF83D2A9), secondary = Saffron)

@Composable
fun DukanDostTheme(mode: AppThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
}
