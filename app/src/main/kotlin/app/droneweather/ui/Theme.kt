package app.droneweather.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import app.droneweather.core.Level

private val Light = lightColorScheme(
    primary = Color(0xFF1F5C6B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDE6EC),
    onPrimaryContainer = Color(0xFF0A2F38),
    secondary = Color(0xFF1F5C6B),
    secondaryContainer = Color(0xFFD5E5E9),
    onSecondaryContainer = Color(0xFF122B32),
    background = Color(0xFFF5F8F8),
    onBackground = Color(0xFF152023),
    surface = Color(0xFFF5F8F8),
    onSurface = Color(0xFF152023),
    onSurfaceVariant = Color(0xFF4A5A5F),
    surfaceContainerLow = Color(0xFFECF1F2),
    surfaceContainer = Color(0xFFE6EDEE),
    surfaceContainerHigh = Color(0xFFE0E8EA),
    outlineVariant = Color(0xFFC6D2D5),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF8FCDDD),
    onPrimary = Color(0xFF07343F),
    primaryContainer = Color(0xFF1F4C58),
    onPrimaryContainer = Color(0xFFCDE6EC),
    secondary = Color(0xFF8FCDDD),
    secondaryContainer = Color(0xFF2A4148),
    onSecondaryContainer = Color(0xFFD5E5E9),
    background = Color(0xFF0E1517),
    onBackground = Color(0xFFDFE7E9),
    surface = Color(0xFF0E1517),
    onSurface = Color(0xFFDFE7E9),
    onSurfaceVariant = Color(0xFFA9B8BC),
    surfaceContainerLow = Color(0xFF162023),
    surfaceContainer = Color(0xFF1A2528),
    surfaceContainerHigh = Color(0xFF223034),
    outlineVariant = Color(0xFF34454A),
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}

val Level.color: Color
    get() = when (this) {
        Level.GREEN -> Color(0xFF26734A)
        Level.UNKNOWN -> Color(0xFF5F6D73)
        Level.YELLOW -> Color(0xFFF2B927)
        Level.RED -> Color(0xFFBF2C2C)
    }

val Level.onColor: Color
    get() = if (this == Level.YELLOW) Color(0xFF241A00) else Color.White
