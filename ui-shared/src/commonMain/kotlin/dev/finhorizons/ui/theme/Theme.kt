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
    primary = Color(0xFF0F766E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCCFBF1),
    onPrimaryContainer = Color(0xFF134E4A),
    secondary = Color(0xFF2DD4BF),
    onSecondary = Color(0xFF06251F),
    secondaryContainer = Color(0xFFD8F5F0),
    onSecondaryContainer = Color(0xFF0B3B34),
    tertiary = Color(0xFFFB7185),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF6F9FB),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1E293B),
    surfaceVariant = Color(0xFFE8EEF5),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFC3CEDC),
    error = Color(0xFFB00020),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFDE8EC),
    onErrorContainer = Color(0xFF7A0016),
)

private val brandDark = darkColorScheme(
    primary = Color(0xFF2DD4BF),
    onPrimary = Color(0xFF06251F),
    primaryContainer = Color(0xFF134E4A),
    onPrimaryContainer = Color(0xFFA9F2E7),
    secondary = Color(0xFF2DD4BF),
    onSecondary = Color(0xFF06251F),
    secondaryContainer = Color(0xFF1B4A44),
    onSecondaryContainer = Color(0xFFB8F1E9),
    tertiary = Color(0xFFFB7185),
    onTertiary = Color(0xFF4A0E18),
    background = Color(0xFF0E1726),
    onBackground = Color(0xFFE2E8F0),
    surface = Color(0xFF16223A),
    onSurface = Color(0xFFE2E8F0),
    surfaceVariant = Color(0xFF1E2C47),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF33415C),
    error = Color(0xFFFB7185),
    onError = Color(0xFF4A0E18),
    errorContainer = Color(0xFF5A1622),
    onErrorContainer = Color(0xFFFDA4B4),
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
