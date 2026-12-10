package com.yuchoi.sleeptime.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Scheme = darkColorScheme(
    primary = Color(0xFFFFD86B),
    onPrimary = Color(0xFF1B1B2F),
    secondary = Color(0xFF9FA8FF),
    onSecondary = Color(0xFF14172E),
    background = Color(0xFF14172E),
    onBackground = Color(0xFFE8EAFF),
    surface = Color(0xFF1E2246),
    onSurface = Color(0xFFE8EAFF),
    surfaceVariant = Color(0xFF2A2F5E),
    onSurfaceVariant = Color(0xFFC3C7F0),
    secondaryContainer = Color(0xFF3A4180),
    onSecondaryContainer = Color(0xFFFFFFFF),
    error = Color(0xFFFF8A80),
)

@Composable
fun SleepTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, content = content)
}
