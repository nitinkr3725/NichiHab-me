package com.nichihab.app.ui.theme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF00E5FF), onPrimary = Color(0xFF041016),
    primaryContainer = Color(0xFF0E2A38), onPrimaryContainer = Color(0xFF8EF4FF),
    secondary = Color(0xFFA855F7), onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF261742), onSecondaryContainer = Color(0xFFE9D5FF),
    tertiary = Color(0xFF22C55E), onTertiary = Color(0xFF03140A),
    tertiaryContainer = Color(0xFF0E291B), onTertiaryContainer = Color(0xFF86EFAC),
    error = Color(0xFFFF4D6D), onError = Color(0xFFFFFFFF),
    background = Color(0xFF07070D), onBackground = Color(0xFFF4F6FB),
    surface = Color(0xFF0C0C16), onSurface = Color(0xFFF4F6FB),
    surfaceVariant = Color(0xFF18182E), onSurfaceVariant = Color(0xFF9CA3C7),
    surfaceContainer = Color(0xFF131324), surfaceContainerHigh = Color(0xFF1B1B33),
    outline = Color(0xFF2B2B4B), outlineVariant = Color(0xFF1F1F38)
)
val LightColorScheme = DarkColorScheme
val ThresholdShapes = Shapes(small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(18.dp), large = RoundedCornerShape(24.dp), extraLarge = RoundedCornerShape(28.dp))

@Composable
fun NichiHabTheme(darkTheme: Boolean = true, dynamicColor: Boolean = false, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DarkColorScheme, typography = NichiHabTypography, shapes = ThresholdShapes, content = content)
}
