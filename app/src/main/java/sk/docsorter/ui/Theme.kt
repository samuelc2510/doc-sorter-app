package sk.docsorter.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFFE65100),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE0B2),
    onPrimaryContainer = Color(0xFF3E1A00),
    secondary = Color(0xFFFF8F00),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDDB8),
    onSecondaryContainer = Color(0xFF3E1A00),
    background = Color(0xFFFFF8F1),
    onBackground = Color(0xFF2A1B10),
    surface = Color.White,
    onSurface = Color(0xFF2A1B10),
    surfaceVariant = Color(0xFFFFEBD6),
    onSurfaceVariant = Color(0xFF5D4A3A),
    outline = Color(0xFFD1B49A),
    outlineVariant = Color(0xFFEBD5C0),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFFF4E8),
    surfaceContainer = Color(0xFFFFF0E0),
    surfaceContainerHigh = Color(0xFFFFEBD6),
    surfaceContainerHighest = Color(0xFFFFE5CC),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFB74D),
    onPrimary = Color(0xFF4A2800),
    primaryContainer = Color(0xFF7A3E00),
    onPrimaryContainer = Color(0xFFFFDDB8),
    secondary = Color(0xFFFFA726),
    onSecondary = Color(0xFF4A2800),
    secondaryContainer = Color(0xFF5C3A00),
    onSecondaryContainer = Color(0xFFFFDDB8),
    background = Color(0xFF17110B),
    onBackground = Color(0xFFF1E0D0),
    surface = Color(0xFF211810),
    onSurface = Color(0xFFF1E0D0),
    surfaceVariant = Color(0xFF3A2D20),
    onSurfaceVariant = Color(0xFFD9C3AE),
    outline = Color(0xFF9C8470),
    outlineVariant = Color(0xFF4F4032),
    surfaceContainerLowest = Color(0xFF120C07),
    surfaceContainerLow = Color(0xFF1C140D),
    surfaceContainer = Color(0xFF261C13),
    surfaceContainerHigh = Color(0xFF30251A),
    surfaceContainerHighest = Color(0xFF3B2F22),
)

@Composable
fun AppTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) DarkColors else LightColors, content = content)
}
