package sk.docsorter.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Papierové pozadie, atramentový text, jedna tlmená zelenomodrá. `tertiary` sa používa ako farba upozornení.
private val LightColors = lightColorScheme(
    primary = Color(0xFF1E5B53),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD5E6E1),
    onPrimaryContainer = Color(0xFF0A2B26),
    secondary = Color(0xFF4A635E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE3EAE7),
    onSecondaryContainer = Color(0xFF16231F),
    tertiary = Color(0xFF8F5A00),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF6E3C1),
    onTertiaryContainer = Color(0xFF2E1B00),
    background = Color(0xFFF7F6F2),
    onBackground = Color(0xFF1B1C1A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1B1C1A),
    surfaceVariant = Color(0xFFECEBE5),
    onSurfaceVariant = Color(0xFF595B56),
    outline = Color(0xFFB9B7AE),
    outlineVariant = Color(0xFFDEDCD4),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF9F8F5),
    surfaceContainer = Color(0xFFF2F1EC),
    surfaceContainerHigh = Color(0xFFECEBE5),
    surfaceContainerHighest = Color(0xFFE6E5DF),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7FC4B7),
    onPrimary = Color(0xFF00201C),
    primaryContainer = Color(0xFF1E4640),
    onPrimaryContainer = Color(0xFFBDE8DF),
    secondary = Color(0xFFA9C4BD),
    onSecondary = Color(0xFF13302B),
    secondaryContainer = Color(0xFF2A3D39),
    onSecondaryContainer = Color(0xFFD1E5E0),
    tertiary = Color(0xFFE0A84A),
    onTertiary = Color(0xFF3A2400),
    tertiaryContainer = Color(0xFF574000),
    onTertiaryContainer = Color(0xFFFFDEA3),
    background = Color(0xFF141614),
    onBackground = Color(0xFFE4E3DD),
    surface = Color(0xFF1B1D1B),
    onSurface = Color(0xFFE4E3DD),
    surfaceVariant = Color(0xFF282B28),
    onSurfaceVariant = Color(0xFFB0B2AB),
    outline = Color(0xFF6F716B),
    outlineVariant = Color(0xFF363935),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    surfaceContainerLowest = Color(0xFF0F110F),
    surfaceContainerLow = Color(0xFF181A18),
    surfaceContainer = Color(0xFF1F221F),
    surfaceContainerHigh = Color(0xFF292C29),
    surfaceContainerHighest = Color(0xFF343734),
)

private val AppTypography = Typography(
    headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.8.sp),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(10.dp),
    extraLarge = RoundedCornerShape(14.dp),
)

@Composable
fun AppTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
