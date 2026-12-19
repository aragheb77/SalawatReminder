package app.salahreminder.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val AdultLight = lightColorScheme(
    primary = Color(0xFF0F5C4D), onPrimary = Color.White, primaryContainer = Color(0xFFE3EFEA), onPrimaryContainer = Color(0xFF0B4A3D),
    secondaryContainer = Color(0xFFE3EFEA), tertiaryContainer = Color(0xFFFBEFD9), onTertiaryContainer = Color(0xFF7A4A06),
    background = Color(0xFFF7F5F0), surface = Color.White, onBackground = Color(0xFF1B1F1D), onSurface = Color(0xFF1B1F1D),
    outline = Color(0xFFC9C4B5), error = Color(0xFFB3261E))
private val AdultDark = darkColorScheme(
    primary = Color(0xFF6FD2BC), onPrimary = Color(0xFF00201A), primaryContainer = Color(0xFF0B4A3D), onPrimaryContainer = Color(0xFFBFEFE2),
    secondaryContainer = Color(0xFF1F3A33), tertiaryContainer = Color(0xFF4A3410), onTertiaryContainer = Color(0xFFFFDDB0),
    background = Color(0xFF121614), surface = Color(0xFF1B201E), onBackground = Color(0xFFE6E9E7), onSurface = Color(0xFFE6E9E7))
private val KidsLight = lightColorScheme(
    primary = Color(0xFF1E6FE0), onPrimary = Color.White, primaryContainer = Color(0xFFBCD6FF), onPrimaryContainer = Color(0xFF0B2F66),
    secondary = Color(0xFFFFC93C), onSecondary = Color(0xFF1B2A41), tertiary = Color(0xFF3DBE8B), onTertiary = Color(0xFF06291D),
    tertiaryContainer = Color(0xFFDFF7EC), onTertiaryContainer = Color(0xFF06291D),
    background = Color(0xFFEAF6FF), surface = Color.White, onBackground = Color(0xFF1B2A41), onSurface = Color(0xFF1B2A41),
    outline = Color(0xFFBFD9EE))

private fun typo(s: Float) = Typography(
    headlineMedium = TextStyle(fontSize = (28 * s).sp, fontWeight = FontWeight.Bold),
    headlineSmall = TextStyle(fontSize = (24 * s).sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = (22 * s).sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = (18 * s).sp, fontWeight = FontWeight.Bold),
    titleSmall = TextStyle(fontSize = (15 * s).sp, fontWeight = FontWeight.Bold),
    bodyLarge = TextStyle(fontSize = (17 * s).sp), bodyMedium = TextStyle(fontSize = (16 * s).sp), bodySmall = TextStyle(fontSize = (14 * s).sp),
    labelLarge = TextStyle(fontSize = (16 * s).sp, fontWeight = FontWeight.Bold))

/** Adult theme (calm green) and Kids theme (bright, rounder, larger). Values come from the approved design board. */
@Composable
fun SalawatTheme(kids: Boolean, content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    MaterialTheme(
        colorScheme = if (kids) KidsLight else if (dark) AdultDark else AdultLight,
        typography = typo(if (kids) 1.15f else 1f),
        shapes = if (kids) Shapes(medium = RoundedCornerShape(24.dp), large = RoundedCornerShape(28.dp), extraLarge = RoundedCornerShape(36.dp))
        else Shapes(medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(20.dp), extraLarge = RoundedCornerShape(28.dp)),
        content = content)
}
