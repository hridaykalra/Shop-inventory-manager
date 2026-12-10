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
    secondary = Color(0xFF516656),
    primaryContainer = Color(0xFFC4EBD4),
    onPrimaryContainer = Color(0xFF103A28),
    secondaryContainer = Color(0xFFDDEBDF),
    onSecondaryContainer = Color(0xFF24392B),
    surfaceVariant = Color(0xFFE7EEE8),
    surfaceContainer = Color(0xFFF0F4EF),
    surfaceContainerHighest = Color(0xFFE3EAE3),
    background = Color(0xFFF7F8F5),
    surface = Color.White,
    onSurface = Color(0xFF1D2922),
)
private val Dark = darkColorScheme(
    primary = Color(0xFF83D2A9),
    onPrimary = Color(0xFF003922),
    primaryContainer = Color(0xFF24503B),
    onPrimaryContainer = Color(0xFFC4EBD4),
    secondary = Saffron,
    secondaryContainer = Color(0xFF344B3D),
    onSecondaryContainer = Color(0xFFDDEBDF),
    background = Color(0xFF101612),
    surface = Color(0xFF151D18),
    surfaceVariant = Color(0xFF29362D),
    surfaceContainer = Color(0xFF1D2821),
    surfaceContainerHighest = Color(0xFF303E34),
)

@Composable
fun DukanDostTheme(mode: AppThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
}
