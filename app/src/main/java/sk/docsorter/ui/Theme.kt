package sk.docsorter.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Moderná architektonická paleta: hlboký smaragd/petrolej, teplý papier, jantárové upozornenia
private val LightColors = lightColorScheme(
    primary = Color(0xFF0F6B5E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC8EFE7),
    onPrimaryContainer = Color(0xFF042621),
    secondary = Color(0xFF3E5C57),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDCEBE7),
    onSecondaryContainer = Color(0xFF0E201D),
    tertiary = Color(0xFFB45309),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF451A03),
    background = Color(0xFFF4F7F6),
    onBackground = Color(0xFF101918),
    surface = Color(0xFFFAFDFC),
    onSurface = Color(0xFF101918),
    surfaceVariant = Color(0xFFE5ECEA),
    onSurfaceVariant = Color(0xFF42514E),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2F6F5),
    surfaceContainer = Color(0xFFECF2F0),
    surfaceContainerHigh = Color(0xFFE3ECE9),
    surfaceContainerHighest = Color(0xFFD9E5E1),
    outline = Color(0xFF6E7E7A),
    outlineVariant = Color(0xFFC4D1CD),
    error = Color(0xFFB91C1C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF450A0A),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF5CE0CB),
    onPrimary = Color(0xFF02362E),
    primaryContainer = Color(0xFF095046),
    onPrimaryContainer = Color(0xFFC8EFE7),
    secondary = Color(0xFF9AC4BC),
    onSecondary = Color(0xFF0A2A25),
    secondaryContainer = Color(0xFF23413C),
    onSecondaryContainer = Color(0xFFDCEBE7),
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF3A1F00),
    tertiaryContainer = Color(0xFF5C3400),
    onTertiaryContainer = Color(0xFFFEF3C7),
    background = Color(0xFF0B1110),
    onBackground = Color(0xFFE6EFEC),
    surface = Color(0xFF101817),
    onSurface = Color(0xFFE6EFEC),
    surfaceVariant = Color(0xFF1D2A28),
    onSurfaceVariant = Color(0xFFA7B8B4),
    surfaceContainerLowest = Color(0xFF080D0C),
    surfaceContainerLow = Color(0xFF121B1A),
    surfaceContainer = Color(0xFF162120),
    surfaceContainerHigh = Color(0xFF1E2B29),
    surfaceContainerHighest = Color(0xFF263634),
    outline = Color(0xFF6B7D79),
    outlineVariant = Color(0xFF2C3E3B),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
)

private val AppTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.4).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        letterSpacing = 0.1.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.3.sp,
    ),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val scheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
