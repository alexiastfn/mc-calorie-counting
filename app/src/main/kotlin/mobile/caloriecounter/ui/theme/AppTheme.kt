package mobile.caloriecounter.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object AppColors {
    val Background = Color(0xFF0E0F0D)
    val Card = Color(0xFF1B1C1A)
    val CardRaised = Color(0xFF242522)
    val Outline = Color(0xFF34352F)
    val TextPrimary = Color(0xFFF5F6F0)
    val TextSecondary = Color(0xFF9C9D96)
    val Lime = Color(0xFFD4F53C)
    val Green = Color(0xFF3EE27A)
    val Purple = Color(0xFFD98BF2)
    val Red = Color(0xFFFF6B6B)
    val OnAccent = Color(0xFF111210)
}

private val colorScheme = darkColorScheme(
    primary = AppColors.Lime,
    onPrimary = AppColors.OnAccent,
    primaryContainer = Color(0xFF2E3517),
    onPrimaryContainer = AppColors.Lime,
    secondary = AppColors.Green,
    onSecondary = AppColors.OnAccent,
    secondaryContainer = Color(0xFF173524),
    onSecondaryContainer = AppColors.Green,
    tertiary = AppColors.Purple,
    onTertiary = AppColors.OnAccent,
    tertiaryContainer = Color(0xFF3A2742),
    onTertiaryContainer = AppColors.Purple,
    background = AppColors.Background,
    onBackground = AppColors.TextPrimary,
    surface = AppColors.Background,
    onSurface = AppColors.TextPrimary,
    surfaceVariant = AppColors.CardRaised,
    onSurfaceVariant = AppColors.TextSecondary,
    surfaceContainerLowest = AppColors.Background,
    surfaceContainerLow = AppColors.Card,
    surfaceContainer = AppColors.Card,
    surfaceContainerHigh = AppColors.CardRaised,
    surfaceContainerHighest = AppColors.CardRaised,
    outline = AppColors.Outline,
    outlineVariant = AppColors.Outline,
    error = AppColors.Red,
    onError = AppColors.OnAccent,
    errorContainer = Color(0xFF4A1F22),
    onErrorContainer = AppColors.Red,
)

private val base = Typography()

private val typography = Typography(
    headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.SemiBold),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 26.sp),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    titleSmall = base.titleSmall.copy(fontWeight = FontWeight.Medium),
    bodyLarge = base.bodyLarge,
    bodyMedium = base.bodyMedium,
    bodySmall = base.bodySmall.copy(color = AppColors.TextSecondary),
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    labelMedium = base.labelMedium,
    labelSmall = base.labelSmall.copy(fontWeight = FontWeight.Medium),
    displaySmall = TextStyle(fontSize = 40.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
)

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        shapes = shapes,
        content = content,
    )
}
