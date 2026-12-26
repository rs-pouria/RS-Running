package com.rsrunning.app.ui.theme

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rsrunning.app.domain.PerfMode

/**
 * Genuine GPU AGSL Liquid Glass shader (Android 13+ / API 33+) producing soft specular
 * caustic refraction and subtle chromatic edge depth — NOT flat plain transparency.
 * Automatically degrades to ultra-fast multi-layer specular gradients on Android 8-12 or
 * when Smooth Battery Saver mode is selected.
 */
private const val LIQUID_GLASS_AGSL = """
uniform float2 uSize;
uniform float4 uBaseTop;
uniform float4 uBaseBottom;
half4 main(float2 coord) {
    float2 uv = coord / max(uSize, float2(1.0, 1.0));
    float grad = clamp(uv.y * 0.8 + uv.x * 0.25, 0.0, 1.0);
    float4 base = mix(uBaseTop, uBaseBottom, grad);
    // Diagonal specular caustic band (using d*d to avoid undefined pow with negative base)
    float diag = uv.x * 0.72 + uv.y * 0.68;
    float d = (diag - 0.22) * 5.2;
    float sheen = exp(-(d * d)) * 0.14;
    // Soft meniscus edge refraction near top-left & bottom-right corners
    float edgeTop = exp(-uv.y * 14.0) * 0.16;
    float edgeLeft = exp(-uv.x * 16.0) * 0.08;
    float edgeBot = exp(-(1.0 - uv.y) * 18.0) * 0.06;
    float3 disp = float3(
        edgeTop * 0.96 + sheen * 1.04 + edgeBot * 0.90,
        edgeTop * 1.00 + sheen * 1.00 + edgeBot * 0.94,
        edgeTop * 1.06 + sheen * 0.98 + edgeBot * 1.02
    );
    float3 rgb = clamp(base.rgb + disp * 0.45 + float3(edgeLeft * 0.3), 0.0, 1.0);
    float a = clamp(base.a + sheen * 0.35 + edgeTop * 0.25, 0.0, 0.92);
    return half4(half(rgb.r), half(rgb.g), half(rgb.b), half(a));
}
"""

@Composable
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(26.dp),
    cornerRadius: Dp = 26.dp,
    tintAlphaBoost: Float = 0f,
    elevation: Dp = 10.dp,
    borderWidth: Dp = 1.dp,
    enableShader: Boolean = true
): Modifier {
    val palette = LocalRsPalette.current
    val perfMode = LocalPerfMode.current
    val useAgsl = enableShader &&
        perfMode != PerfMode.BATTERY &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    val topColor = palette.glassFillTop.copy(alpha = (palette.glassFillTop.alpha + tintAlphaBoost).coerceAtMost(0.55f))
    val botColor = palette.glassFillBottom.copy(alpha = (palette.glassFillBottom.alpha + tintAlphaBoost * 0.5f).coerceAtMost(0.38f))

    val rimBrush = Brush.linearGradient(
        colorStops = arrayOf(
            0.0f to palette.glassRimBright,
            0.28f to palette.glassRimSoft,
            0.62f to Color.White.copy(alpha = 0.06f),
            1.0f to palette.glassRimSoft.copy(alpha = 0.36f)
        )
    )

    val fallbackBrush = Brush.linearGradient(
        colorStops = arrayOf(
            0.0f to topColor,
            0.45f to Color.White.copy(alpha = (botColor.alpha + topColor.alpha) * 0.42f),
            1.0f to botColor
        ),
        start = Offset(0f, 0f),
        end = Offset(600f, 600f)
    )

    val shadowMod = if (perfMode == PerfMode.BATTERY || elevation <= 0.dp) {
        this
    } else {
        this.shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = 0.38f),
            spotColor = Color.Black.copy(alpha = 0.45f)
        )
    }

    val fillMod = if (useAgsl) {
        shadowMod
            .clip(shape)
            .drawWithCache {
                val shaderBrush = if (size.width > 1f && size.height > 1f) {
                    runCatching { ShaderBrush(createLiquidShader(size, topColor, botColor)) }.getOrNull()
                } else null
                val r = cornerRadius.toPx()
                onDrawBehind {
                    if (shaderBrush != null) {
                        drawRect(brush = shaderBrush)
                    } else {
                        drawRect(brush = fallbackBrush)
                    }
                    // Inner micro specular rim line
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            0f to Color.White.copy(alpha = 0.14f),
                            0.25f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.08f)
                        ),
                        topLeft = Offset(1f, 1f),
                        size = Size((size.width - 2f).coerceAtLeast(1f), (size.height - 2f).coerceAtLeast(1f)),
                        cornerRadius = CornerRadius(r, r),
                        style = Stroke(width = 1.5f)
                    )
                }
            }
    } else {
        shadowMod
            .clip(shape)
            .background(fallbackBrush)
            .drawBehind {
                // Specular top-edge meniscus highlight
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.24f),
                            Color.Transparent
                        )
                    ),
                    start = Offset(size.width * 0.08f, 1.5f),
                    end = Offset(size.width * 0.92f, 1.5f),
                    strokeWidth = 1.8f
                )
            }
    }

    return fillMod.border(width = borderWidth, brush = rimBrush, shape = shape)
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun createLiquidShader(size: Size, top: Color, bot: Color): RuntimeShader {
    return RuntimeShader(LIQUID_GLASS_AGSL).apply {
        setFloatUniform("uSize", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
        setFloatUniform("uBaseTop", top.red, top.green, top.blue, top.alpha)
        setFloatUniform("uBaseBottom", bot.red, bot.green, bot.blue, bot.alpha)
    }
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
                // Soft ambient optical light orbs behind glass surfaces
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
                        colors = listOf(p.orbA.copy(alpha = 0.25f), Color.Transparent),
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
                // Subtle diagonal atmospheric motion silhouette
                drawLine(
                    brush = Brush.linearGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = 0.045f), Color.Transparent)
                    ),
                    start = Offset(0f, size.height * 0.30f),
                    end = Offset(size.width, size.height * 0.08f),
                    strokeWidth = size.width * 0.36f
                )
            },
        content = content
    )
}
