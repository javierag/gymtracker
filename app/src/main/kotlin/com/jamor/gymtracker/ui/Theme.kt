package com.jamor.gymtracker.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp

private val Colors = darkColorScheme(
    primary = Color(0xFFB6F27A),
    onPrimary = Color(0xFF173000),
    secondary = Color(0xFF8FD3FF),
    onSecondary = Color(0xFF00344A),
    background = Color(0xFF101410),
    onBackground = Color(0xFFE7F0E2),
    surface = Color(0xFF1A1F1A),
    onSurface = Color(0xFFE7F0E2),
    surfaceVariant = Color(0xFF2A312A),
    onSurfaceVariant = Color(0xFFC5D0C0),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF3B0000),
)

private val Type = Typography(
    bodyLarge = TextStyle(fontSize = 18.sp),
    bodyMedium = TextStyle(fontSize = 16.sp),
    titleMedium = TextStyle(fontSize = 20.sp),
    titleLarge = TextStyle(fontSize = 22.sp),
    headlineSmall = TextStyle(fontSize = 24.sp),
)

@Composable
fun GymTrackerTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, typography = Type, content = content)
}
