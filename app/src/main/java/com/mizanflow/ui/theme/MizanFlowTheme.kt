package com.mizanflow.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val MizanLightColors = lightColorScheme(
    primary = Color(0xFF24564B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD9EEE5),
    onPrimaryContainer = Color(0xFF103B32),
    secondary = Color(0xFF8A6739),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF2E4CD),
    onSecondaryContainer = Color(0xFF30200A),
    background = Color(0xFFF5F8F6),
    onBackground = Color(0xFF17211D),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF17211D),
    surfaceVariant = Color(0xFFE8EFEB),
    onSurfaceVariant = Color(0xFF46544D),
    outline = Color(0xFF77857D),
    error = Color(0xFFB3261E)
)

private val MizanDarkColors = darkColorScheme(
    primary = Color(0xFFA3D2C0),
    onPrimary = Color(0xFF07382F),
    primaryContainer = Color(0xFF1C4D41),
    onPrimaryContainer = Color(0xFFD9EEE5),
    secondary = Color(0xFFE2C18E),
    onSecondary = Color(0xFF38270F),
    secondaryContainer = Color(0xFF574323),
    onSecondaryContainer = Color(0xFFF2E4CD),
    background = Color(0xFF101714),
    onBackground = Color(0xFFE1E9E4),
    surface = Color(0xFF17211D),
    onSurface = Color(0xFFE1E9E4),
    surfaceVariant = Color(0xFF293630),
    onSurfaceVariant = Color(0xFFC0CBC4),
    outline = Color(0xFF89968E),
    error = Color(0xFFFFB4AB)
)

@Composable
fun MizanFlowTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) MizanDarkColors else MizanLightColors
    MaterialTheme(
        colorScheme = colors,
        content = content
    )
}
