package app.droneweather.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import app.droneweather.core.Level

private val Light = lightColorScheme(
    primary = Color(0xFF1F5C6B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDE6EC),
    onPrimaryContainer = Color(0xFF0A2F38),
    secondary = Color(0xFF1F5C6B),
    secondaryContainer = Color(0xFFD5E5E9),
    onSecondaryContainer = Color(0xFF122B32),
    tertiary = Color(0xFF6A4B7C),
    tertiaryContainer = Color(0xFFF1DAFF),
    onTertiaryContainer = Color(0xFF250935),
    background = Color(0xFFF5F8F8),
    onBackground = Color(0xFF152023),
    surface = Color(0xFFF5F8F8),
    onSurface = Color(0xFF152023),
    onSurfaceVariant = Color(0xFF4A5A5F),
    surfaceContainerLow = Color(0xFFECF1F2),
    surfaceContainer = Color(0xFFE6EDEE),
    surfaceContainerHigh = Color(0xFFE0E8EA),
    surfaceContainerHighest = Color(0xFFDAE3E5),
    surfaceContainerLowest = Color.White,
    surfaceBright = Color(0xFFF5F8F8),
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
    tertiary = Color(0xFFD9BBEC),
    tertiaryContainer = Color(0xFF513463),
    onTertiaryContainer = Color(0xFFF1DAFF),
    background = Color(0xFF0E1517),
    onBackground = Color(0xFFDFE7E9),
    surface = Color(0xFF0E1517),
    onSurface = Color(0xFFDFE7E9),
    onSurfaceVariant = Color(0xFFA9B8BC),
    surfaceContainerLow = Color(0xFF162023),
    surfaceContainer = Color(0xFF1A2528),
    surfaceContainerHigh = Color(0xFF223034),
    surfaceContainerHighest = Color(0xFF2D3B3F),
    surfaceContainerLowest = Color(0xFF091012),
    surfaceBright = Color(0xFF343F42),
    outlineVariant = Color(0xFF34454A),
)

@Composable
fun AppTheme(dynamicColor: Boolean = true, content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val colors = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val context = LocalContext.current
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (dark) Dark else Light
    }
    MaterialExpressiveTheme(colorScheme = colors, motionScheme = MotionScheme.expressive(), content = content)
}

/** Кольори вердикту не залежать від шпалер: червоний має лишатися червоним. */
val Level.color: Color
    get() = when (this) {
        Level.GREEN -> Color(0xFF26734A)
        Level.UNKNOWN -> Color(0xFF5F6D73)
        Level.YELLOW -> Color(0xFFF2B927)
        Level.RED -> Color(0xFFBF2C2C)
    }

val Level.onColor: Color
    get() = if (this == Level.YELLOW) Color(0xFF241A00) else Color.White
