package com.rsrunning.app.ui.theme

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rsrunning.app.domain.PerfMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeChild
import dev.chrisbanes.haze.materials.CupertinoMaterials
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi

val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

/**
 * Clean, zero-artifact Liquid Glass card surface powered by optical multi-stop frosting,
 * clipped top-left radial caustic sheen, and diagonal luminous hairline meniscus border.
 *
 * Intentionally avoids `Modifier.shadow()` on translucent surfaces to eliminate dark inner
 * square shadow bleed on Android hardware layers.
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(26.dp),
    cornerRadius: Dp = 26.dp,
    tintAlphaBoost: Float = 0f,
    elevation: Dp = 0.dp,
    borderWidth: Dp = 1.dp,
    enableShader: Boolean = true
): Modifier {
    val palette = LocalRsPalette.current
    val perfMode = LocalPerfMode.current

    val fillBrush = remember(palette, tintAlphaBoost) {
        val topAlpha = (palette.glassFillTop.alpha + tintAlphaBoost).coerceIn(0.08f, 0.50f)
        val midAlpha = (palette.glassFillBottom.alpha * 0.80f + tintAlphaBoost * 0.35f).coerceIn(0.04f, 0.32f)
        val botAlpha = (palette.glassFillBottom.alpha + tintAlphaBoost * 0.50f).coerceIn(0.06f, 0.38f)
        Brush.linearGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = topAlpha),
                0.48f to Color.White.copy(alpha = midAlpha),
                1.0f to Color.White.copy(alpha = botAlpha)
            ),
            start = Offset.Zero,
            end = Offset(720f, 720f)
        )
    }

    val rimBrush = remember(palette) {
        Brush.linearGradient(
            colorStops = arrayOf(
                0.0f to palette.glassRimBright,
                0.28f to palette.glassRimSoft,
                0.62f to Color.White.copy(alpha = 0.08f),
                1.0f to palette.glassRimSoft.copy(alpha = 0.42f)
            )
        )
    }

    val base = this
        .clip(shape)
        .background(fillBrush)

    val withSheen = if (perfMode == PerfMode.BATTERY) {
        base
    } else {
        base.drawBehind {
            val r = size.maxDimension * 0.62f
            if (r > 1f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.13f), Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.08f),
                        radius = r
                    ),
                    center = Offset(size.width * 0.12f, size.height * 0.08f),
                    radius = r
                )
            }
        }
    }

    return withSheen.border(width = borderWidth, brush = rimBrush, shape = shape)
}

/**
 * Lightweight nested inlay pill for metrics/badges rendered inside a parent glass card.
 */
@Composable
fun Modifier.glassInlay(
    shape: Shape = RoundedCornerShape(16.dp),
    borderWidth: Dp = 0.8.dp
): Modifier {
    return this
        .clip(shape)
        .background(Color.White.copy(alpha = 0.10f))
        .border(borderWidth, Color.White.copy(alpha = 0.18f), shape)
}

/**
 * REAL GPU-blurred Liquid Glass floating surface powered by Chris Banes' official
 * `dev.chrisbanes.haze` + `CupertinoMaterials` library on Android 12+ (API 31+),
 * seamlessly degrading to rich deep frosted obsidian glass on older devices or Battery Saver.
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
fun Modifier.frostedGlassDock(
    shape: Shape = RoundedCornerShape(36.dp),
    borderWidth: Dp = 1.dp,
    useLiveHaze: Boolean = true
): Modifier {
    val p = LocalRsPalette.current
    val perfMode = LocalPerfMode.current
    val hazeState = LocalHazeState.current

    val rimBrush = remember(p) {
        Brush.linearGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = 0.56f),
                0.35f to Color.White.copy(alpha = 0.16f),
                0.70f to Color.White.copy(alpha = 0.10f),
                1.0f to Color.White.copy(alpha = 0.34f)
            )
        )
    }

    val fallbackBrush = remember(p) {
        Brush.verticalGradient(
            0f to p.bgMid.copy(alpha = 0.86f),
            1f to p.obsidian.copy(alpha = 0.90f)
        )
    }

    val canBlur = useLiveHaze &&
        hazeState != null &&
        perfMode != PerfMode.BATTERY &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val base = if (canBlur) {
        this
            .clip(shape)
            .hazeChild(
                state = hazeState!!,
                shape = shape,
                style = CupertinoMaterials.regular(p.bgBottom.copy(alpha = 0.62f))
            )
            .background(Color.White.copy(alpha = 0.06f))
    } else {
        this
            .clip(shape)
            .background(fallbackBrush)
    }

    return base.border(width = borderWidth, brush = rimBrush, shape = shape)
}

/**
 * Atmospheric matte-slate backdrop matching the reference shots with subtle layered radial
 * depth orbs so Liquid Glass cards and Haze-blurred docks refract genuine luminance variation.
 */
@Composable
fun AtmosphericBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val p = LocalRsPalette.current
    val baseBrush = remember(p) {
        Brush.verticalGradient(
            0f to p.bgTop,
            0.48f to p.bgMid,
            1f to p.bgBottom
        )
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBrush)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(p.orbA.copy(alpha = 0.42f), Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.14f),
                        radius = size.width * 0.72f
                    ),
                    center = Offset(size.width * 0.85f, size.height * 0.14f),
                    radius = size.width * 0.72f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(p.orbA.copy(alpha = 0.24f), Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.46f),
                        radius = size.width * 0.64f
                    ),
                    center = Offset(size.width * 0.12f, size.height * 0.46f),
                    radius = size.width * 0.64f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(p.orbB.copy(alpha = 0.56f), Color.Transparent),
                        center = Offset(size.width * 0.55f, size.height * 0.88f),
                        radius = size.width * 0.82f
                    ),
                    center = Offset(size.width * 0.55f, size.height * 0.88f),
                    radius = size.width * 0.82f
                )
            },
        content = content
    )
}
