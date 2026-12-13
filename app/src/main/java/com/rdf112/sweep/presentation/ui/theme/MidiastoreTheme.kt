package com.rdf112.sweep.presentation.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Material 3 Expressive 1.5.0 Design System tokens for Midiastore v3.1 (Section 14.1):
 * - Light surfaces: background #F8FAFC, card #FFFFFF, primary #0B57D0, green #146C2E, amber #B06000, error #B3261E.
 * - Dark surfaces: background #0F1419, card #1A2129, primary #A8C7FA, green #6DD58C, amber #FDD663, error #F2B8B5.
 */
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
        @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
    val AccentBlue: Color
        @Composable get() = MaterialTheme.colorScheme.primary
    val AccentBlueSoft: Color
        @Composable get() = MaterialTheme.colorScheme.primaryContainer
    val DangerRed: Color
        @Composable get() = MaterialTheme.colorScheme.error
    val GreenSegment: Color
        @Composable get() = if (isSystemInDarkTheme()) Color(0xFF6DD58C) else Color(0xFF146C2E)
    val GreenSoft: Color
        @Composable get() = MaterialTheme.colorScheme.tertiaryContainer
    val PurpleSegment: Color
        @Composable get() = if (isSystemInDarkTheme()) Color(0xFFD0BCFF) else Color(0xFF6750A4)
    val AmberSegment: Color
        @Composable get() = if (isSystemInDarkTheme()) Color(0xFFFDD663) else Color(0xFFB06000)
    val HeroSurface: Color
        @Composable get() = if (isSystemInDarkTheme()) Color(0xFF1A2129) else Color(0xFF0F172A)
    val HeroText: Color
        @Composable get() = Color.White
    val HeroMuted: Color
        @Composable get() = if (isSystemInDarkTheme()) Color(0xFFC5CFD9) else Color(0xFFE2E8F0)
}

private val MidiastoreDarkColorScheme = darkColorScheme(
    primary = Color(0xFFA8C7FA),
    onPrimary = Color(0xFF062E6F),
    primaryContainer = Color(0xFF0842A0),
    onPrimaryContainer = Color(0xFFD3E3FD),
    secondary = Color(0xFFBFC8D5),
    onSecondary = Color(0xFF29323D),
    background = Color(0xFF0F1419),
    onBackground = Color(0xFFE6ECF2),
    surface = Color(0xFF1A2129),
    onSurface = Color(0xFFE6ECF2),
    surfaceVariant = Color(0xFF242E3A),
    onSurfaceVariant = Color(0xFFB8C3CF),
    outline = Color(0xFF8692A0),
    outlineVariant = Color(0xFF2B3644),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
    tertiary = Color(0xFF6DD58C),
    tertiaryContainer = Color(0xFF0F5223),
)

private val MidiastoreLightColorScheme = lightColorScheme(
    primary = Color(0xFF0B57D0),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3E3FD),
    onPrimaryContainer = Color(0xFF041E49),
    secondary = Color(0xFF475569),
    onSecondary = Color.White,
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFEFF3F8),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFF64748B),
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    tertiary = Color(0xFF146C2E),
    tertiaryContainer = Color(0xFFC4EED0),
)

private fun buildMidiastoreTypography(fontScaleMultiplier: Float): Typography {
    fun scale(value: Float) = (value * fontScaleMultiplier).sp
    return Typography(
        headlineLarge = TextStyle(
            fontSize = scale(28f),
            lineHeight = scale(34f),
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.4).sp,
        ),
        headlineSmall = TextStyle(
            fontSize = scale(22f),
            lineHeight = scale(28f),
            fontWeight = FontWeight.ExtraBold,
        ),
        titleLarge = TextStyle(
            fontSize = scale(20f),
            lineHeight = scale(25f),
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.2).sp,
        ),
        titleMedium = TextStyle(
            fontSize = scale(15f),
            lineHeight = scale(21f),
            fontWeight = FontWeight.SemiBold,
        ),
        bodyMedium = TextStyle(
            fontSize = scale(13.5f),
            lineHeight = scale(19f),
            fontWeight = FontWeight.Normal,
        ),
        labelMedium = TextStyle(
            fontSize = scale(12f),
            lineHeight = scale(16f),
            fontWeight = FontWeight.SemiBold,
        ),
    )
}

private val MidiastoreShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun MidiastoreTheme(
    momPhoneMode: Boolean = false,
    content: @Composable () -> Unit,
) {
    val darkTheme = isSystemInDarkTheme()
    val colorScheme = if (darkTheme) MidiastoreDarkColorScheme else MidiastoreLightColorScheme
    val baseDensity = LocalDensity.current
    val fontScale = if (momPhoneMode) 1.25f else 1f
    val appDensity = remember(baseDensity, fontScale) {
        Density(baseDensity.density, baseDensity.fontScale * fontScale)
    }
    CompositionLocalProvider(LocalDensity provides appDensity) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildMidiastoreTypography(1f),
            shapes = MidiastoreShapes,
            content = content,
        )
    }
}
