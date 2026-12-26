package com.rsrunning.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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

/**
 * Clean, zero-artifact Liquid Glass modifier optimized for 60/120fps across ALL Android phones.
 *
 * NOTE: Intentionally avoids Android's hardware `Modifier.shadow()` on translucent glass surfaces,
 * because Android renders an opaque dark drop-shadow silhouette BEHIND translucent fills that shows
 * through as an unsightly inner dark square inside every glass card, pill, and circular button.
 *
 * Instead, genuine optical Liquid Glass depth is achieved cleanly via:
 * 1) Multi-stop diagonal translucent frost fill
 * 2) Soft radial top-left specular caustic sheen clipped strictly to `shape`
 * 3) Diagonal luminous hairline meniscus rim border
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
        val topAlpha = (palette.glassFillTop.alpha + tintAlphaBoost).coerceIn(0.08f, 0.55f)
        val midAlpha = (palette.glassFillBottom.alpha * 0.85f + tintAlphaBoost * 0.4f).coerceIn(0.04f, 0.35f)
        val botAlpha = (palette.glassFillBottom.alpha + tintAlphaBoost * 0.55f).coerceIn(0.06f, 0.42f)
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
                0.30f to palette.glassRimSoft,
                0.65f to Color.White.copy(alpha = 0.08f),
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
            val r = size.maxDimension * 0.65f
            if (r > 1f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.14f), Color.Transparent),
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
 * Deeper frosted obsidian glass surface for floating overlays (like the bottom navigation dock)
 * so scrolled cards and text underneath remain crisp and never collide visually.
 */
@Composable
fun Modifier.frostedGlassDock(
    shape: Shape = RoundedCornerShape(36.dp),
    borderWidth: Dp = 1.dp
): Modifier {
    val p = LocalRsPalette.current
    val fillBrush = remember(p) {
        Brush.verticalGradient(
            0f to p.bgMid.copy(alpha = 0.88f),
            1f to p.obsidian.copy(alpha = 0.90f)
        )
    }
    val rimBrush = remember(p) {
        Brush.linearGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = 0.48f),
                0.4f to Color.White.copy(alpha = 0.14f),
                1.0f to Color.White.copy(alpha = 0.28f)
            )
        )
    }
    return this
        .clip(shape)
        .background(fillBrush)
        .border(width = borderWidth, brush = rimBrush, shape = shape)
}

/**
 * Atmospheric matte-slate backdrop matching the reference shots with subtle layered radial
 * depth orbs so Liquid Glass cards refract genuine luminance variation underneath.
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
                        colors = listOf(p.orbA.copy(alpha = 0.40f), Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.14f),
                        radius = size.width * 0.72f
                    ),
                    center = Offset(size.width * 0.85f, size.height * 0.14f),
                    radius = size.width * 0.72f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(p.orbA.copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.46f),
                        radius = size.width * 0.64f
                    ),
                    center = Offset(size.width * 0.12f, size.height * 0.46f),
                    radius = size.width * 0.64f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(p.orbB.copy(alpha = 0.55f), Color.Transparent),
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
