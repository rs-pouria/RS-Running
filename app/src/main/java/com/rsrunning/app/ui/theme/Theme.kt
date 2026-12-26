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
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.rsrunning.app.R
import com.rsrunning.app.domain.GlassTheme
import com.rsrunning.app.domain.PerfMode

val VazirmatnFamily = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_semibold, FontWeight.SemiBold),
    Font(R.font.vazirmatn_bold, FontWeight.Bold)
)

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
    bgTop = Color(0xFF5E6570),
    bgMid = Color(0xFF454B54),
    bgBottom = Color(0xFF252930),
    orbA = Color(0xFF7D8592),
    orbB = Color(0xFF1C1F25),
    glassFillTop = Color(0x30FFFFFF),
    glassFillBottom = Color(0x14FFFFFF),
    glassRimBright = Color(0x88FFFFFF),
    glassRimSoft = Color(0x28FFFFFF),
    obsidian = Color(0xFF14161A),
    textPrimary = Color(0xFFF6F8FB),
    textSecondary = Color(0xFFD2D8E2),
    textMuted = Color(0xFFA5AEBC),
    accentGold = Color(0xFFE8C468),
    accentEmerald = Color(0xFF7AE5B5),
    accentCoral = Color(0xFFFF6B6B),
    mapBase = Color(0xFF3E444D),
    mapRoad = Color(0xFF636A76),
    mapRoute = Color(0xFFE8C468)
)

val MidnightObsidianPalette = RsPalette(
    bgTop = Color(0xFF242830),
    bgMid = Color(0xFF171A20),
    bgBottom = Color(0xFF0C0E12),
    orbA = Color(0xFF3F4654),
    orbB = Color(0xFF08090C),
    glassFillTop = Color(0x24FFFFFF),
    glassFillBottom = Color(0x0DFFFFFF),
    glassRimBright = Color(0x66FFFFFF),
    glassRimSoft = Color(0x20FFFFFF),
    obsidian = Color(0xFF0C0D10),
    textPrimary = Color(0xFFF7F8FA),
    textSecondary = Color(0xFFC8CED8),
    textMuted = Color(0xFF8F97A5),
    accentGold = Color(0xFFF0CB70),
    accentEmerald = Color(0xFF6CE5B1),
    accentCoral = Color(0xFFFF6E6E),
    mapBase = Color(0xFF1C2026),
    mapRoad = Color(0xFF333A46),
    mapRoute = Color(0xFFF5F7FA)
)

val AlpineFrostPalette = RsPalette(
    bgTop = Color(0xFF6B798A),
    bgMid = Color(0xFF495768),
    bgBottom = Color(0xFF26303C),
    orbA = Color(0xFF9EB0C4),
    orbB = Color(0xFF1A222D),
    glassFillTop = Color(0x3AFFFFFF),
    glassFillBottom = Color(0x18FFFFFF),
    glassRimBright = Color(0x9AFFFFFF),
    glassRimSoft = Color(0x34FFFFFF),
    obsidian = Color(0xFF131921),
    textPrimary = Color(0xFFF9FBFF),
    textSecondary = Color(0xFFD8E2EE),
    textMuted = Color(0xFFAAB8CA),
    accentGold = Color(0xFFF1CA6C),
    accentEmerald = Color(0xFF7BE8C6),
    accentCoral = Color(0xFFFF7A7A),
    mapBase = Color(0xFF4C596B),
    mapRoad = Color(0xFF73849A),
    mapRoute = Color(0xFFF1CA6C)
)

val LocalRsPalette = staticCompositionLocalOf { SlateQuartzPalette }
val LocalPerfMode = staticCompositionLocalOf { PerfMode.AUTO }

private val RsTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = VazirmatnFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 48.sp,
        letterSpacing = (-1.2).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = VazirmatnFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 29.sp,
        lineHeight = 38.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = VazirmatnFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 30.sp
    ),
    titleLarge = TextStyle(
        fontFamily = VazirmatnFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp
    ),
    titleMedium = TextStyle(
        fontFamily = VazirmatnFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = VazirmatnFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = VazirmatnFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = VazirmatnFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp
    ),
    labelSmall = TextStyle(
        fontFamily = VazirmatnFamily,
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
        surface = palette.bgBottom,
        surfaceVariant = palette.bgMid,
        onBackground = palette.textPrimary,
        onSurface = palette.textPrimary,
        onSurfaceVariant = palette.textSecondary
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

fun headlineAccentStyle(isFa: Boolean): TextStyle = TextStyle(
    fontFamily = VazirmatnFamily,
    fontWeight = FontWeight.Bold,
    fontStyle = if (isFa) FontStyle.Normal else FontStyle.Italic,
    fontSize = 29.sp,
    lineHeight = 38.sp
)
