package app.rakat.counter.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

val PrayedGreen = Color(0xFF2E9E66)
val MissedRed = Color(0xFFE0635A)
val Gold = Color(0xFFD9AE52)
val DeepGreen = Color(0xFF0C3326)
val HeaderBrush = Brush.linearGradient(listOf(Color(0xFF0B2E22), Color(0xFF1F6F4A)))

private val LightColors = lightColorScheme(
    primary = Color(0xFF1F6F4A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3EEDF),
    onPrimaryContainer = Color(0xFF0B3A25),
    secondary = Color(0xFFB0832B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF6E7C4),
    onSecondaryContainer = Color(0xFF3D2C05),
    background = Color(0xFFF7F4EC),
    onBackground = Color(0xFF1B1C19),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1B1C19),
    surfaceVariant = Color(0xFFEDE8DC),
    onSurfaceVariant = Color(0xFF5E5C55),
    outline = Color(0xFFCFC9BC),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7FD3A6),
    onPrimary = Color(0xFF003920),
    primaryContainer = Color(0xFF17533B),
    onPrimaryContainer = Color(0xFFD3EEDF),
    secondary = Gold,
    onSecondary = Color(0xFF2A1E05),
    secondaryContainer = Color(0xFF4A3A14),
    onSecondaryContainer = Color(0xFFF6E7C4),
    background = Color(0xFF0B1612),
    onBackground = Color(0xFFE3E8E5),
    surface = Color(0xFF13211C),
    onSurface = Color(0xFFE3E8E5),
    surfaceVariant = Color(0xFF1D2E27),
    onSurfaceVariant = Color(0xFFB4C3BB),
    outline = Color(0xFF3B5047),
)

@Composable
fun RakatTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
