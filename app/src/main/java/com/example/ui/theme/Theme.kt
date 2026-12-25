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
import com.example.data.ShiftCode

@Immutable
data class GlassPalette(
    val isDark: Boolean,
    val canvasBase: Color,
    val aurora1: Color,
    val aurora2: Color,
    val aurora3: Color,
    val aurora4: Color,
    val glassSurface: Color,
    val glassAiSurface: Color,
    val glassNavSurface: Color,
    val glassBorder: Color,
    val glassDivider: Color,
    val accentPrimary: Color,
    val accentSecondary: Color,
    val accentWarm: Color,
    val textPrimary: Color,
    val textSecondary: Color
) {
    fun shiftColors(code: ShiftCode): Pair<Color, Color> = when (code) {
        ShiftCode.P -> ShiftPagiBg to ShiftPagiText
        ShiftCode.S -> ShiftSiangBg to ShiftSiangText
        ShiftCode.M -> ShiftMalamBg to ShiftMalamText
        ShiftCode.L -> ShiftLiburBg to ShiftLiburText
        ShiftCode.NONE -> (if (isDark) Color(0x33FFFFFF) else Color(0x66FFFFFF)) to textSecondary
    }
}

private val LightGlassPalette = GlassPalette(
    isDark = false,
    canvasBase = LightCanvasBase,
    aurora1 = LightAurora1,
    aurora2 = LightAurora2,
    aurora3 = LightAurora3,
    aurora4 = LightAurora4,
    glassSurface = LightGlassSurface,
    glassAiSurface = LightGlassAiSurface,
    glassNavSurface = LightGlassNavSurface,
    glassBorder = LightGlassBorder,
    glassDivider = LightGlassDivider,
    accentPrimary = LightAccentPrimary,
    accentSecondary = LightAccentSecondary,
    accentWarm = LightAccentWarm,
    textPrimary = LightTextPrimary,
    textSecondary = LightTextSecondary
)

private val DarkGlassPalette = GlassPalette(
    isDark = true,
    canvasBase = DarkCanvasBase,
    aurora1 = DarkAurora1,
    aurora2 = DarkAurora2,
    aurora3 = DarkAurora3,
    aurora4 = DarkAurora4,
    glassSurface = DarkGlassSurface,
    glassAiSurface = DarkGlassAiSurface,
    glassNavSurface = DarkGlassNavSurface,
    glassBorder = DarkGlassBorder,
    glassDivider = DarkGlassDivider,
    accentPrimary = DarkAccentPrimary,
    accentSecondary = DarkAccentSecondary,
    accentWarm = DarkAccentWarm,
    textPrimary = DarkTextPrimary,
    textSecondary = DarkTextSecondary
)

val LocalGlassPalette = staticCompositionLocalOf { LightGlassPalette }

private val LightColors = lightColorScheme(
    primary = LightAccentPrimary,
    onPrimary = Color.White,
    primaryContainer = ShiftMalamBg,
    onPrimaryContainer = ShiftMalamText,
    secondary = LightAccentSecondary,
    onSecondary = Color.White,
    secondaryContainer = ShiftLiburBg,
    onSecondaryContainer = ShiftLiburText,
    tertiary = LightAccentWarm,
    onTertiary = Color.White,
    tertiaryContainer = ShiftPagiBg,
    onTertiaryContainer = ShiftPagiText,
    background = LightCanvasBase,
    onBackground = LightTextPrimary,
    surface = LightGlassSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = Color(0xFFEBEDF8),
    onSurfaceVariant = LightTextSecondary,
    error = LightDanger,
    onError = Color.White,
    outline = LightGlassDivider
)

private val DarkColors = darkColorScheme(
    primary = DarkAccentPrimary,
    onPrimary = Color(0xFF101538),
    primaryContainer = Color(0xFF2B3573),
    onPrimaryContainer = ShiftMalamBg,
    secondary = DarkAccentSecondary,
    onSecondary = Color(0xFF0A2A16),
    secondaryContainer = Color(0xFF1C462A),
    onSecondaryContainer = ShiftLiburBg,
    tertiary = DarkAccentWarm,
    onTertiary = Color(0xFF3E1F05),
    tertiaryContainer = Color(0xFF5A3B12),
    onTertiaryContainer = ShiftPagiBg,
    background = DarkCanvasBase,
    onBackground = DarkTextPrimary,
    surface = DarkGlassSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = Color(0xFF23294D),
    onSurfaceVariant = DarkTextSecondary,
    error = DarkDanger,
    onError = Color(0xFF3E0A10),
    outline = DarkGlassDivider
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun JagaHarianTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkGlassPalette else LightGlassPalette
    val colors = if (darkTheme) DarkColors else LightColors

    CompositionLocalProvider(LocalGlassPalette provides palette) {
        MaterialTheme(
            colorScheme = colors,
            typography = JagaHarianTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
