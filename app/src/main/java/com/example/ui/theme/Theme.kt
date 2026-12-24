package com.example.ui.theme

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

enum class ArenaThemeMode {
    NOIR,
    PAPER,
}

@Immutable
data class ArenaPalette(
    val mode: ArenaThemeMode,
    val bg: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val hudScrim: Color,
    val grid: Color,
    val heroInk: Color,
    val heroOutline: Color,
    val scarf: Color,
    val platformTop: Color,
    val platformBody: Color,
    val platformEdge: Color,
    val crateFill: Color,
    val crateEdge: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accentPrimary: Color,
    val accentCyan: Color,
    val accentGold: Color,
    val enemyRunner: Color,
    val enemyTrooper: Color,
    val enemyHeavy: Color,
    val enemySniper: Color,
    val enemyDrone: Color,
    val enemyBoss: Color,
    val healthGood: Color,
    val healthLow: Color,
    val controlBg: Color,
    val controlStroke: Color,
    val controlThumb: Color,
    val isDark: Boolean,
)

val NoirArenaPalette = ArenaPalette(
    mode = ArenaThemeMode.NOIR,
    bg = NoirBg,
    surface = NoirSurface,
    surfaceElevated = NoirSurfaceElevated,
    hudScrim = Color(0xCC0F131A),
    grid = NoirGrid,
    heroInk = NoirHeroInk,
    heroOutline = Color(0xFF0F131A),
    scarf = VermilionScarf,
    platformTop = NoirPlatformTop,
    platformBody = NoirPlatformBody,
    platformEdge = NoirPlatformEdge,
    crateFill = Color(0xFF283446),
    crateEdge = Color(0xFF64748B),
    textPrimary = NoirHeroInk,
    textSecondary = SlateMuted,
    accentPrimary = VermilionScarf,
    accentCyan = ElectricCyan,
    accentGold = TacticalGold,
    enemyRunner = VermilionScarf,
    enemyTrooper = AmberTrooper,
    enemyHeavy = VioletHeavy,
    enemySniper = MagentaSniper,
    enemyDrone = TealDrone,
    enemyBoss = Color(0xFFFF2E63),
    healthGood = EmeraldCrate,
    healthLow = VermilionScarf,
    controlBg = Color(0x381E293B),
    controlStroke = Color(0x8094A3B8),
    controlThumb = Color(0xCCF7F5EE),
    isDark = true,
)

val PaperArenaPalette = ArenaPalette(
    mode = ArenaThemeMode.PAPER,
    bg = PaperBg,
    surface = PaperSurface,
    surfaceElevated = PaperSurfaceElevated,
    hudScrim = Color(0xCCF4EFE6),
    grid = PaperGrid,
    heroInk = PaperHeroInk,
    heroOutline = PaperBg,
    scarf = VermilionDark,
    platformTop = PaperPlatformTop,
    platformBody = PaperPlatformBody,
    platformEdge = PaperPlatformEdge,
    crateFill = Color(0xFFD6CBB8),
    crateEdge = Color(0xFF5D5346),
    textPrimary = InkDarkText,
    textSecondary = Color(0xFF5C5549),
    accentPrimary = VermilionDark,
    accentCyan = Color(0xFF0891B2),
    accentGold = Color(0xFFD97706),
    enemyRunner = Color(0xFFDC2626),
    enemyTrooper = Color(0xFFD97706),
    enemyHeavy = Color(0xFF6D28D9),
    enemySniper = Color(0xFFBE185D),
    enemyDrone = Color(0xFF0F766E),
    enemyBoss = Color(0xFF9F1239),
    healthGood = Color(0xFF059669),
    healthLow = Color(0xFFDC2626),
    controlBg = Color(0x38232B36),
    controlStroke = Color(0x80334155),
    controlThumb = Color(0xCC181B20),
    isDark = false,
)

val LocalArenaPalette = staticCompositionLocalOf { NoirArenaPalette }

private val NoirColorScheme = darkColorScheme(
    primary = VermilionScarf,
    onPrimary = Color.White,
    secondary = ElectricCyan,
    onSecondary = InkDarkText,
    tertiary = TacticalGold,
    onTertiary = InkDarkText,
    background = NoirBg,
    onBackground = NoirHeroInk,
    surface = NoirSurface,
    onSurface = NoirHeroInk,
    surfaceVariant = NoirSurfaceElevated,
    onSurfaceVariant = SlateMuted,
    outline = NoirOutline,
    error = VermilionScarf,
    onError = Color.White,
)

private val PaperColorScheme = lightColorScheme(
    primary = VermilionDark,
    onPrimary = Color.White,
    secondary = Color(0xFF0891B2),
    onSecondary = Color.White,
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    background = PaperBg,
    onBackground = InkDarkText,
    surface = PaperSurfaceElevated,
    onSurface = InkDarkText,
    surfaceVariant = PaperSurface,
    onSurfaceVariant = Color(0xFF5C5549),
    outline = PaperOutline,
    error = Color(0xFFDC2626),
    onError = Color.White,
)

private val InkfireShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(16.dp),
)

@Composable
fun InkfireTheme(
    themeMode: ArenaThemeMode = ArenaThemeMode.NOIR,
    content: @Composable () -> Unit,
) {
    val palette = when (themeMode) {
        ArenaThemeMode.NOIR -> NoirArenaPalette
        ArenaThemeMode.PAPER -> PaperArenaPalette
    }
    val colorScheme = when (themeMode) {
        ArenaThemeMode.NOIR -> NoirColorScheme
        ArenaThemeMode.PAPER -> PaperColorScheme
    }

    CompositionLocalProvider(LocalArenaPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = InkfireShapes,
            content = content,
        )
    }
}
