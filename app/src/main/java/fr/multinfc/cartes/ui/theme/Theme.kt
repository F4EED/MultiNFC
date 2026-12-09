package fr.multinfc.cartes.ui.theme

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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.multinfc.cartes.data.CardCategory

val PersonalColor = Color(0xFF1F6F62)
val ProfessionalColor = Color(0xFF1E3A5F)
val AssociativeColor = Color(0xFF8E4B32)

fun CardCategory.accent(): Color = when (this) {
    CardCategory.PERSONAL -> PersonalColor
    CardCategory.PROFESSIONAL -> ProfessionalColor
    CardCategory.ASSOCIATIVE -> AssociativeColor
}

private val LightColors = lightColorScheme(
    primary = Color(0xFF102033),
    onPrimary = Color(0xFFF7F9FB),
    primaryContainer = Color(0xFFE4EAF1),
    onPrimaryContainer = Color(0xFF102033),
    secondary = Color(0xFF4E6278),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE7EDF3),
    onSecondaryContainer = Color(0xFF1C2C3D),
    tertiary = PersonalColor,
    background = Color(0xFFF4F6F8),
    onBackground = Color(0xFF17202A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF17202A),
    surfaceVariant = Color(0xFFE8EDF2),
    onSurfaceVariant = Color(0xFF5C6B7A),
    outline = Color(0xFFD5DCE3),
    error = Color(0xFF8E2F2F),
    onError = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFE7EEF5),
    onPrimary = Color(0xFF102033),
    primaryContainer = Color(0xFF243446),
    onPrimaryContainer = Color(0xFFE7EEF5),
    secondary = Color(0xFFB7C5D4),
    onSecondary = Color(0xFF1A2836),
    tertiary = Color(0xFF8FCFC2),
    background = Color(0xFF0E141B),
    onBackground = Color(0xFFE7EEF5),
    surface = Color(0xFF17202A),
    onSurface = Color(0xFFE7EEF5),
    surfaceVariant = Color(0xFF24303C),
    onSurfaceVariant = Color(0xFFB7C3CE),
    outline = Color(0xFF3A4856),
    error = Color(0xFFFFB4AB),
)

private val AppTypography = Typography(
    headlineSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 13.sp, letterSpacing = 0.2.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, letterSpacing = 0.4.sp),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

val NameStyle = TextStyle(
    fontFamily = FontFamily.Serif,
    fontWeight = FontWeight.SemiBold,
    fontSize = 22.sp,
    lineHeight = 28.sp,
)

@Composable
fun CartesTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
