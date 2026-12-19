package com.example.mediavaultapp.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mediavaultapp.R

val LightColors = lightColorScheme(
    primary = Color(0xFF6D28D9),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEDE9FE),
    onPrimaryContainer = Color(0xFF1E1048),
    secondary = Color(0xFF475569),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE6E3EE),
    onSecondaryContainer = Color(0xFF201E29),
    background = Color(0xFFFAF9FC),
    onBackground = Color(0xFF201E29),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF201E29),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF3F1F7),
    surfaceContainerHigh = Color(0xFFEFEDF5),
    surfaceContainerHighest = Color(0xFFE6E3EE),
    surfaceVariant = Color(0xFFEFEDF5),
    onSurfaceVariant = Color(0xFF625F70),
    outline = Color(0xFF94A3B8),
    outlineVariant = Color(0xFFE6E3EE),
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    scrim = Color(0xFF000000)
)

val DarkColors = darkColorScheme(
    primary = Color(0xFFA78BFA),
    onPrimary = Color(0xFF170B36),
    primaryContainer = Color(0xFF2E1A5E),
    onPrimaryContainer = Color(0xFFEDE9FE),
    secondary = Color(0xFF94A3B8),
    onSecondary = Color(0xFF201E29),
    secondaryContainer = Color(0xFF1E293B),
    onSecondaryContainer = Color(0xFFE6E3EE),
    background = Color(0xFF111016),
    onBackground = Color(0xFFF7F5FF),
    surface = Color(0xFF191820),
    onSurface = Color(0xFFEFEDF5),
    surfaceContainerLowest = Color(0xFF0D121E),
    surfaceContainerLow = Color(0xFF1D1B25),
    surfaceContainer = Color(0xFF23212C),
    surfaceContainerHigh = Color(0xFF2A2835),
    surfaceContainerHighest = Color(0xFF343140),
    surfaceVariant = Color(0xFF2A2835),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF475569),
    outlineVariant = Color(0xFF373441),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF4C1418),
    onErrorContainer = Color(0xFFFECACA),
    scrim = Color(0xFF000000)
)

val OnImage = Color(0xFFFFFFFF)

val Helvetica = FontFamily(
    Font(R.font.helvetica_light, FontWeight.Light),
    Font(R.font.helvetica, FontWeight.Normal),
    Font(R.font.helvetica_bold, FontWeight.Bold)
)

private fun TextStyle.helvetica(weight: FontWeight = fontWeight ?: FontWeight.Normal) =
    copy(fontFamily = Helvetica, fontWeight = weight)

private val baseTypography = Typography()

val AppTypography = Typography(
    displayLarge = baseTypography.displayLarge.helvetica(FontWeight.Bold).copy(letterSpacing = (-1).sp),
    displayMedium = baseTypography.displayMedium.helvetica(FontWeight.Bold).copy(letterSpacing = (-0.5).sp),
    displaySmall = baseTypography.displaySmall.helvetica(FontWeight.Bold),
    headlineLarge = baseTypography.headlineLarge.helvetica(FontWeight.Bold).copy(letterSpacing = (-0.5).sp),
    headlineMedium = baseTypography.headlineMedium.helvetica(FontWeight.Bold).copy(letterSpacing = (-0.65).sp),
    headlineSmall = baseTypography.headlineSmall.helvetica(FontWeight.Bold).copy(letterSpacing = (-0.65).sp),
    titleLarge = baseTypography.titleLarge.helvetica(FontWeight.Bold).copy(letterSpacing = (-0.65).sp),
    titleMedium = baseTypography.titleMedium.helvetica(FontWeight.Bold),
    titleSmall = baseTypography.titleSmall.helvetica(FontWeight.Bold),
    bodyLarge = baseTypography.bodyLarge.helvetica(FontWeight.Normal),
    bodyMedium = baseTypography.bodyMedium.helvetica(FontWeight.Normal),
    bodySmall = baseTypography.bodySmall.helvetica(FontWeight.Normal),
    labelLarge = baseTypography.labelLarge.helvetica(FontWeight.Bold),
    labelMedium = baseTypography.labelMedium.helvetica(FontWeight.Normal),
    labelSmall = baseTypography.labelSmall.helvetica(FontWeight.Normal)
)

object Spacing {
    val xs = 4.dp
    val small = 8.dp
    val medium = 16.dp
    val large = 24.dp
    val touchTarget = 48.dp
}

object Dimens {
    val borderWidth = 1.dp
    val cardHeight = 164.dp
    val bannerHeight = 72.dp
    val bannerThumbWidth = 96.dp
    val listIcon = 54.dp
    val profileImage = 72.dp
    val detailImage = 240.dp
}

@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentColor: AccentColor = AccentColor.PURPLE,
    content: @Composable () -> Unit
) {
    val baseColors = if (darkTheme) DarkColors else LightColors
    val primary = if (darkTheme) accentColor.darkPrimary else accentColor.lightPrimary
    val container = if (darkTheme) accentColor.darkContainer else accentColor.lightContainer
    val onPrimary = if (darkTheme) Color(0xFF111016) else Color.White
    val onContainer = if (darkTheme) Color(0xFFF3F1F7) else Color(0xFF201E29)
    MaterialTheme(
        colorScheme = baseColors.copy(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = container,
            onPrimaryContainer = onContainer
        ),
        shapes = Shapes(
            extraSmall = RoundedCornerShape(10.dp),
            small = RoundedCornerShape(14.dp),
            medium = RoundedCornerShape(18.dp),
            large = RoundedCornerShape(24.dp),
            extraLarge = RoundedCornerShape(30.dp)
        ),
        typography = AppTypography,
        content = content
    )
}
