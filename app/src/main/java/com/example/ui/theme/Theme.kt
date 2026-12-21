package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class LedgerExtendedColors(
    val heroStart: Color,
    val heroEnd: Color,
    val heroInk: Color,
    val heroMuted: Color,
    val moneyIn: Color,
    val moneyOut: Color,
    val moneyOwe: Color,
    val line: Color,
    val surfaceMuted: Color,
    val textMuted: Color,
)

private val LightExtendedColors = LedgerExtendedColors(
    heroStart = LightHeroBg,
    heroEnd = LightHeroBgEnd,
    heroInk = LightHeroInk,
    heroMuted = LightHeroMuted,
    moneyIn = LightIn,
    moneyOut = LightOut,
    moneyOwe = LightOwe,
    line = LightLine,
    surfaceMuted = LightSurface2,
    textMuted = LightMuted,
)

private val DarkExtendedColors = LedgerExtendedColors(
    heroStart = DarkHeroBg,
    heroEnd = DarkHeroBgEnd,
    heroInk = DarkHeroInk,
    heroMuted = DarkHeroMuted,
    moneyIn = DarkIn,
    moneyOut = DarkOut,
    moneyOwe = DarkOwe,
    line = DarkLine,
    surfaceMuted = DarkSurface2,
    textMuted = DarkMuted,
)

val LocalLedgerColors = staticCompositionLocalOf { LightExtendedColors }

private val LightColorScheme = lightColorScheme(
    primary = LightAccent,
    onPrimary = LightAccentInk,
    primaryContainer = LightAccentContainer,
    onPrimaryContainer = LightOnAccentContainer,
    secondary = LightHeroBg,
    onSecondary = LightHeroInk,
    secondaryContainer = LightSurface2,
    onSecondaryContainer = LightInk,
    background = LightBg,
    onBackground = LightInk,
    surface = LightSurface,
    onSurface = LightInk,
    surfaceVariant = LightSurface2,
    onSurfaceVariant = LightMuted,
    outline = LightLine,
    outlineVariant = LightLine,
    error = LightOut,
    onError = Color.White,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkAccent,
    onPrimary = DarkAccentInk,
    primaryContainer = DarkAccentContainer,
    onPrimaryContainer = DarkOnAccentContainer,
    secondary = DarkHeroBg,
    onSecondary = DarkHeroInk,
    secondaryContainer = DarkSurface2,
    onSecondaryContainer = DarkInk,
    background = DarkBg,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurface2,
    onSurfaceVariant = DarkMuted,
    outline = DarkLine,
    outlineVariant = DarkLine,
    error = DarkOut,
    onError = Color(0xFF2B0A04),
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
)

val LedgerShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun HisaabKitaabTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalLedgerColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = LedgerShapes,
            content = content,
        )
    }
}

val MaterialTheme.ledgerColors: LedgerExtendedColors
    @Composable get() = LocalLedgerColors.current
