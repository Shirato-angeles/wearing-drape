package com.wearingdrape.app.ui.theme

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

private val LightColors = lightColorScheme(
    primary = Color(0xFF1F1D1B),
    onPrimary = Color(0xFFFAF8F5),
    primaryContainer = Color(0xFFEBE4DA),
    onPrimaryContainer = Color(0xFF1F1D1B),
    secondary = Color(0xFFB55D3D),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF7E2D9),
    onSecondaryContainer = Color(0xFF5D2714),
    tertiary = Color(0xFF476258),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDCE8E2),
    onTertiaryContainer = Color(0xFF1A3129),
    background = Color(0xFFFAF8F5),
    onBackground = Color(0xFF1A1816),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A1816),
    surfaceVariant = Color(0xFFF1ECE4),
    onSurfaceVariant = Color(0xFF625B53),
    surfaceContainerLow = Color(0xFFF6F3EE),
    surfaceContainer = Color(0xFFF1ECE4),
    surfaceContainerHigh = Color(0xFFEAE3D8),
    outline = Color(0xFFD7CFC4),
    outlineVariant = Color(0xFFE7E0D6),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFF2ECE4),
    onPrimary = Color(0xFF1B1917),
    primaryContainer = Color(0xFF342F2A),
    onPrimaryContainer = Color(0xFFF2ECE4),
    secondary = Color(0xFFE29578),
    onSecondary = Color(0xFF3E180A),
    secondaryContainer = Color(0xFF552A1B),
    onSecondaryContainer = Color(0xFFFCE2D7),
    tertiary = Color(0xFF9ABCB0),
    onTertiary = Color(0xFF102820),
    tertiaryContainer = Color(0xFF284239),
    onTertiaryContainer = Color(0xFFDCE8E2),
    background = Color(0xFF141311),
    onBackground = Color(0xFFF2ECE4),
    surface = Color(0xFF1D1B19),
    onSurface = Color(0xFFF2ECE4),
    surfaceVariant = Color(0xFF2B2724),
    onSurfaceVariant = Color(0xFFBDB4AA),
    surfaceContainerLow = Color(0xFF1A1816),
    surfaceContainer = Color(0xFF24211E),
    surfaceContainerHigh = Color(0xFF2E2A27),
    outline = Color(0xFF4B443E),
    outlineVariant = Color(0xFF37322D),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
)

private val DrapeTypography = Typography(
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
    ),
)

private val DrapeShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun WearingDrapeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = DrapeTypography,
        shapes = DrapeShapes,
        content = content,
    )
}
