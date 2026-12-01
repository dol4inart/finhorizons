package dev.finhorizons.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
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

@Composable
expect fun platformDynamicColorScheme(dark: Boolean): ColorScheme?

private val brandLight = lightColorScheme(
    primary = Color(0xFF0E8C7E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB8F2EA),
    onPrimaryContainer = Color(0xFF0C3A35),
    secondary = Color(0xFF0E8C7E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF0B3A52),
    tertiary = Color(0xFFFB7185),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD9DE),
    onTertiaryContainer = Color(0xFF5E1F2A),
    background = Color(0xFFF4F7FB),
    onBackground = Color(0xFF101826),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF101826),
    surfaceVariant = Color(0xFFE4EAF2),
    onSurfaceVariant = Color(0xFF4A5A70),
    surfaceContainerHigh = Color(0xFFE4EAF2),
    outline = Color(0xFFB7C2D2),
    outlineVariant = Color(0xFFD4DCE7),
    error = Color(0xFFC8302F),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFD9DE),
    onErrorContainer = Color(0xFF5E1F2A),
)

private val brandDark = darkColorScheme(
    primary = Color(0xFF2DD4BF),
    onPrimary = Color(0xFF04211C),
    primaryContainer = Color(0xFF134E47),
    onPrimaryContainer = Color(0xFFB8F2EA),
    secondary = Color(0xFF5EEAD4),
    onSecondary = Color(0xFF04211C),
    secondaryContainer = Color(0xFF0B3A52),
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = Color(0xFFFB7185),
    onTertiary = Color(0xFF4A0E18),
    tertiaryContainer = Color(0xFF5E1F2A),
    onTertiaryContainer = Color(0xFFFFD9DE),
    background = Color(0xFF0E1726),
    onBackground = Color(0xFFE6EDF5),
    surface = Color(0xFF16223A),
    onSurface = Color(0xFFE6EDF5),
    surfaceVariant = Color(0xFF1E2D49),
    onSurfaceVariant = Color(0xFF9FB0C4),
    surfaceContainerHigh = Color(0xFF243558),
    outline = Color(0xFF2E405E),
    outlineVariant = Color(0xFF233247),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF3A0A0A),
    errorContainer = Color(0xFF5C1A1A),
    onErrorContainer = Color(0xFFFFD9D9),
)

val BrandShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

val BrandTypography = Typography(
    displayLarge = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    displayMedium = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    headlineLarge = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    headlineMedium = TextStyle(fontSize = 21.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    titleLarge = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.1).sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.1.sp),
    titleSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.1.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.15.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.2.sp),
    bodySmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.3.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.4.sp),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp),
)

@Composable
fun FinHorizonsTheme(themeSetting: String, useDynamicColor: Boolean, content: @Composable () -> Unit) {
    val dark = when (themeSetting) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val dynamic = if (useDynamicColor) platformDynamicColorScheme(dark) else null
    val scheme = dynamic ?: if (dark) brandDark else brandLight
    MaterialTheme(colorScheme = scheme, typography = BrandTypography, shapes = BrandShapes, content = content)
}
