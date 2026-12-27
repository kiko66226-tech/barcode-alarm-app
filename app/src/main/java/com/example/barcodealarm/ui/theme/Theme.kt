package com.example.barcodealarm.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val AlarmBackground = Color(0xFF0D0F14)
val AlarmSurface = Color(0xFF161B26)
val AlarmSurfaceVariant = Color(0xFF202736)
val AlarmRed = Color(0xFFFF5252)
val AlarmRedDark = Color(0xFFB71C1C)
val AlarmGreen = Color(0xFF22C55E)
val AlarmAmber = Color(0xFFF59E0B)
val AlarmTextPrimary = Color(0xFFF8FAFC)
val AlarmTextSecondary = Color(0xFF94A3B8)

private val DarkColors = darkColorScheme(
    primary = AlarmRed,
    onPrimary = Color.White,
    secondary = AlarmGreen,
    onSecondary = Color(0xFF062812),
    background = AlarmBackground,
    onBackground = AlarmTextPrimary,
    surface = AlarmSurface,
    onSurface = AlarmTextPrimary,
    surfaceVariant = AlarmSurfaceVariant,
    onSurfaceVariant = AlarmTextSecondary,
    error = AlarmRed
)

@Composable
fun BarcodeAlarmTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        content = content
    )
}
