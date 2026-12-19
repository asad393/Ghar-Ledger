package com.gharledger.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---- Palette: deep emerald (home, trust) + warm saffron (warmth, money) ----
private val Emerald900 = Color(0xFF053B30)
private val Emerald700 = Color(0xFF0A5C4B)
private val Emerald600 = Color(0xFF0E6B57)
private val Emerald300 = Color(0xFF6FD8BC)
private val Emerald100 = Color(0xFFCDEFE3)
private val Saffron600 = Color(0xFFB7791F)
private val Saffron300 = Color(0xFFF2C46D)
private val Saffron100 = Color(0xFFFCEBC7)
private val Cream = Color(0xFFFBF8F2)
private val Ink = Color(0xFF17201D)

private val LightColors = lightColorScheme(
    primary = Emerald600,
    onPrimary = Color.White,
    primaryContainer = Emerald100,
    onPrimaryContainer = Emerald900,
    secondary = Saffron600,
    onSecondary = Color.White,
    secondaryContainer = Saffron100,
    onSecondaryContainer = Color(0xFF3E2800),
    tertiary = Color(0xFF3A6EA5),
    background = Cream,
    onBackground = Ink,
    surface = Cream,
    onSurface = Ink,
    surfaceVariant = Color(0xFFE7E3DA),
    onSurfaceVariant = Color(0xFF5B635F),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF6F2EA),
    surfaceContainer = Color(0xFFF1EDE4),
    surfaceContainerHigh = Color(0xFFEBE7DE),
    surfaceContainerHighest = Color(0xFFE5E1D8),
    outline = Color(0xFF8A928E),
    outlineVariant = Color(0xFFD9D4CA),
    error = Color(0xFFB3261E),
)

private val DarkColors = darkColorScheme(
    primary = Emerald300,
    onPrimary = Color(0xFF00382C),
    primaryContainer = Emerald700,
    onPrimaryContainer = Emerald100,
    secondary = Saffron300,
    onSecondary = Color(0xFF412D00),
    secondaryContainer = Color(0xFF5C4100),
    onSecondaryContainer = Saffron100,
    tertiary = Color(0xFF9CC4F0),
    background = Color(0xFF0F1513),
    onBackground = Color(0xFFE1E5E2),
    surface = Color(0xFF0F1513),
    onSurface = Color(0xFFE1E5E2),
    surfaceVariant = Color(0xFF2B322F),
    onSurfaceVariant = Color(0xFFBEC6C1),
    surfaceContainerLowest = Color(0xFF0A0F0D),
    surfaceContainerLow = Color(0xFF161D1A),
    surfaceContainer = Color(0xFF1A221F),
    surfaceContainerHigh = Color(0xFF242C29),
    surfaceContainerHighest = Color(0xFF2F3734),
    outline = Color(0xFF88918C),
    outlineVariant = Color(0xFF3E4642),
    error = Color(0xFFF2B8B5),
)

/** Extra semantic colours used across the app. */
@Immutable
data class LedgerColors(
    val expense: Color,
    val payment: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val onHero: Color,
    val whatsapp: Color,
    val warning: Color,
)

private val LightLedger = LedgerColors(
    expense = Color(0xFFC0532E),
    payment = Color(0xFF13885F),
    heroStart = Color(0xFF0E6B57),
    heroEnd = Color(0xFF053B30),
    onHero = Color.White,
    whatsapp = Color(0xFF1FA855),
    warning = Color(0xFFB7791F),
)

private val DarkLedger = LedgerColors(
    expense = Color(0xFFFF9C7A),
    payment = Color(0xFF6FD8A6),
    heroStart = Color(0xFF12735E),
    heroEnd = Color(0xFF07332A),
    onHero = Color.White,
    whatsapp = Color(0xFF4CD07D),
    warning = Color(0xFFF2C46D),
)

val LocalLedgerColors = staticCompositionLocalOf { LightLedger }

private val AppTypography = Typography().let { t ->
    t.copy(
        displaySmall = t.displaySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
        headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = t.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
}

/** Big, tabular money figures. */
val MoneyStyle = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight.Bold,
    fontSize = 38.sp,
    letterSpacing = (-0.8).sp,
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun GharTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLedgerColors provides if (darkTheme) DarkLedger else LightLedger) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
