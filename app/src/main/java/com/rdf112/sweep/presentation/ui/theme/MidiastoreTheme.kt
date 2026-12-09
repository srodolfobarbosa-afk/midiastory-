package com.rdf112.sweep.presentation.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Semantic palette used by the Compose screens; every value follows the active Material scheme. */
object MidiastoreColors {
    val OledBlack: Color
        @Composable get() = MaterialTheme.colorScheme.background
    val ElevatedBg: Color
        @Composable get() = MaterialTheme.colorScheme.background
    val CardSurface: Color
        @Composable get() = MaterialTheme.colorScheme.surface
    val CardSurfaceAlt: Color
        @Composable get() = MaterialTheme.colorScheme.surfaceVariant
    val CardStroke: Color
        @Composable get() = MaterialTheme.colorScheme.outlineVariant
    val TextPrimary: Color
        @Composable get() = MaterialTheme.colorScheme.onBackground
    val TextMuted: Color
        @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
    val TextSubtle: Color
        @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
    val AccentBlue: Color
        @Composable get() = MaterialTheme.colorScheme.primary
    val AccentBlueSoft: Color
        @Composable get() = MaterialTheme.colorScheme.primaryContainer
    val DangerRed: Color
        @Composable get() = MaterialTheme.colorScheme.error
    val GreenSegment: Color
        @Composable get() = if (isSystemInDarkTheme()) Color(0xFF30D158) else Color(0xFF188038)
    val GreenSoft: Color
        @Composable get() = MaterialTheme.colorScheme.tertiaryContainer
    val PurpleSegment: Color
        @Composable get() = if (isSystemInDarkTheme()) Color(0xFFBF5AF2) else Color(0xFF7B1FA2)
    val AmberSegment: Color
        @Composable get() = if (isSystemInDarkTheme()) Color(0xFFFF9F0A) else Color(0xFF9A5700)
    val HeroSurface: Color
        @Composable get() = if (isSystemInDarkTheme()) Color(0xFF191A1E) else Color(0xFF111318)
    val HeroText: Color
        @Composable get() = Color.White
    val HeroMuted: Color
        @Composable get() = if (isSystemInDarkTheme()) Color(0xFFC2C6CE) else Color(0xFFE2E6EE)
}

private val MidiastoreDarkFallback = darkColorScheme(
    primary = Color(0xFF75B7FF),
    onPrimary = Color(0xFF003258),
    primaryContainer = Color(0xFF164A78),
    onPrimaryContainer = Color(0xFFD1E4FF),
    secondary = Color(0xFFB8C8DA),
    onSecondary = Color(0xFF233240),
    background = Color(0xFF101114),
    onBackground = Color(0xFFF1F0F5),
    surface = Color(0xFF191A1E),
    onSurface = Color(0xFFF1F0F5),
    surfaceVariant = Color(0xFF292B30),
    onSurfaceVariant = Color(0xFFC2C6CE),
    outline = Color(0xFF8C9199),
    outlineVariant = Color(0xFF45484E),
    error = Color(0xFFFFB4AB),
    tertiary = Color(0xFF91D6A3),
    tertiaryContainer = Color(0xFF174D2B),
)

private val MidiastoreLightFallback = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1E4FF),
    onPrimaryContainer = Color(0xFF001D36),
    secondary = Color(0xFF525B6C),
    onSecondary = Color.White,
    background = Color(0xFFF4F6F9),
    onBackground = Color(0xFF111318),
    surface = Color.White,
    onSurface = Color(0xFF111318),
    surfaceVariant = Color(0xFFE9EDF3),
    onSurfaceVariant = Color(0xFF525B6C),
    outline = Color(0xFF737D8D),
    outlineVariant = Color(0xFFE2E6EE),
    error = Color(0xFFBA1A1A),
    tertiary = Color(0xFF10B981),
    tertiaryContainer = Color(0xFFD1FAE5),
)

private val MidiastoreTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 28.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.5).sp,
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyMedium = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
    ),
)

@Composable
fun MidiastoreTheme(content: @Composable () -> Unit) {
    val darkTheme = isSystemInDarkTheme()
    val colorScheme = if (darkTheme) MidiastoreDarkFallback else MidiastoreLightFallback
    MaterialTheme(
        colorScheme = colorScheme,
        typography = MidiastoreTypography,
        content = content,
    )
}
