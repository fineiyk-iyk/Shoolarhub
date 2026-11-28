package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = OxfordNavy,
    onPrimary = Color.White,
    primaryContainer = NavyContainerLight,
    onPrimaryContainer = OxfordNavy,
    secondary = AcademicGold,
    onSecondary = OxfordNavy,
    secondaryContainer = GoldContainerLight,
    onSecondaryContainer = Color(0xFF433203),
    tertiary = RoyalNavy,
    onTertiary = Color.White,
    background = ParchmentWhite,
    onBackground = OxfordNavy,
    surface = SurfaceWhite,
    onSurface = OxfordNavy,
    surfaceVariant = Color(0xFFEEF2F8),
    onSurfaceVariant = SlateText,
    outline = SlateBorder,
    error = CrimsonError,
    onError = Color.White,
    errorContainer = CrimsonContainer,
    onErrorContainer = CrimsonError
)

private val DarkColors = darkColorScheme(
    primary = NavyLightAccent,
    onPrimary = OxfordNavy,
    primaryContainer = RoyalNavy,
    onPrimaryContainer = Color.White,
    secondary = BrightGold,
    onSecondary = OxfordNavy,
    secondaryContainer = GoldContainerDark,
    onSecondaryContainer = GoldContainerLight,
    tertiary = Color(0xFF7FA6E8),
    onTertiary = OxfordNavy,
    background = MidnightBackground,
    onBackground = Color(0xFFF1F5F9),
    surface = MidnightSurface,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = MidnightSurfaceVariant,
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = MidnightOutline,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2)
)

val ScholarShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ScholarHubTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = ScholarTypography,
        shapes = ScholarShapes,
        content = content
    )
}
