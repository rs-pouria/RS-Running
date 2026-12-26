package com.rsrunning.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.rsrunning.app.domain.GlassTheme
import com.rsrunning.app.domain.PerfMode

data class RsPalette(
    val bgTop: Color,
    val bgMid: Color,
    val bgBottom: Color,
    val orbA: Color,
    val orbB: Color,
    val glassFillTop: Color,
    val glassFillBottom: Color,
    val glassRimBright: Color,
    val glassRimSoft: Color,
    val obsidian: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accentGold: Color,
    val accentEmerald: Color,
    val accentCoral: Color,
    val mapBase: Color,
    val mapRoad: Color,
    val mapRoute: Color
)

val SlateQuartzPalette = RsPalette(
    bgTop = Color(0xFF606670),
    bgMid = Color(0xFF494F58),
    bgBottom = Color(0xFF2B2F36),
    orbA = Color(0xFF7D8490),
    orbB = Color(0xFF202329),
    glassFillTop = Color(0x30FFFFFF),
    glassFillBottom = Color(0x13FFFFFF),
    glassRimBright = Color(0x88FFFFFF),
    glassRimSoft = Color(0x28FFFFFF),
    obsidian = Color(0xFF14161A),
    textPrimary = Color(0xFFF6F8FB),
    textSecondary = Color(0xFFD0D6DF),
    textMuted = Color(0xFFA2ABB8),
    accentGold = Color(0xFFE8C468),
    accentEmerald = Color(0xFF7AE5B5),
    accentCoral = Color(0xFFFF6B6B),
    mapBase = Color(0xFF4F545D),
    mapRoad = Color(0xFF646A75),
    mapRoute = Color(0xFF16181C)
)

val MidnightObsidianPalette = RsPalette(
    bgTop = Color(0xFF252930),
    bgMid = Color(0xFF181B20),
    bgBottom = Color(0xFF0E1014),
    orbA = Color(0xFF3F4654),
    orbB = Color(0xFF0A0B0E),
    glassFillTop = Color(0x24FFFFFF),
    glassFillBottom = Color(0x0CFFFFFF),
    glassRimBright = Color(0x66FFFFFF),
    glassRimSoft = Color(0x1FFFFFFF),
    obsidian = Color(0xFF0C0D10),
    textPrimary = Color(0xFFF7F8FA),
    textSecondary = Color(0xFFC5CBD4),
    textMuted = Color(0xFF8C94A1),
    accentGold = Color(0xFFF0CB70),
    accentEmerald = Color(0xFF6CE5B1),
    accentCoral = Color(0xFFFF6E6E),
    mapBase = Color(0xFF1E2228),
    mapRoad = Color(0xFF333944),
    mapRoute = Color(0xFFF5F7FA)
)

val AlpineFrostPalette = RsPalette(
    bgTop = Color(0xFF6D7A8A),
    bgMid = Color(0xFF4B5868),
    bgBottom = Color(0xFF2A3440),
    orbA = Color(0xFF9EB0C4),
    orbB = Color(0xFF1E2732),
    glassFillTop = Color(0x3AFFFFFF),
    glassFillBottom = Color(0x18FFFFFF),
    glassRimBright = Color(0x9AFFFFFF),
    glassRimSoft = Color(0x34FFFFFF),
    obsidian = Color(0xFF131921),
    textPrimary = Color(0xFFF9FBFF),
    textSecondary = Color(0xFFD6E0EC),
    textMuted = Color(0xFFA6B4C6),
    accentGold = Color(0xFFF1CA6C),
    accentEmerald = Color(0xFF7BE8C6),
    accentCoral = Color(0xFFFF7A7A),
    mapBase = Color(0xFF566374),
    mapRoad = Color(0xFF738294),
    mapRoute = Color(0xFF121820)
)

val LocalRsPalette = staticCompositionLocalOf { SlateQuartzPalette }
val LocalPerfMode = staticCompositionLocalOf { PerfMode.AUTO }

private val RsTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 48.sp,
        letterSpacing = (-1.5).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 30.sp,
        lineHeight = 35.sp,
        letterSpacing = (-0.6).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 10.sp
    )
)

@Composable
fun RsRunningTheme(
    glassTheme: GlassTheme = GlassTheme.SLATE_QUARTZ,
    perfMode: PerfMode = PerfMode.AUTO,
    isRtl: Boolean = false,
    content: @Composable () -> Unit
) {
    val palette = when (glassTheme) {
        GlassTheme.SLATE_QUARTZ -> SlateQuartzPalette
        GlassTheme.MIDNIGHT_OBSIDIAN -> MidnightObsidianPalette
        GlassTheme.ALPINE_FROST -> AlpineFrostPalette
    }
    val colors = darkColorScheme(
        primary = palette.textPrimary,
        onPrimary = palette.obsidian,
        secondary = palette.accentGold,
        background = palette.bgMid,
        surface = palette.bgMid,
        onBackground = palette.textPrimary,
        onSurface = palette.textPrimary
    )
    CompositionLocalProvider(
        LocalRsPalette provides palette,
        LocalPerfMode provides perfMode,
        LocalLayoutDirection provides if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        MaterialTheme(
            colorScheme = colors,
            typography = RsTypography,
            content = content
        )
    }
}

val HeadlineItalicStyle: TextStyle
    get() = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontStyle = FontStyle.Italic,
        fontSize = 29.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp
    )
