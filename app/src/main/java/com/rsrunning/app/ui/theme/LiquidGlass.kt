package com.rsrunning.app.ui.theme

import android.os.Build
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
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
        val midAlpha = (palette.glassFillBottom.alpha * 0.78f + tintAlphaBoost * 0.35f).coerceIn(0.04f, 0.32f)
        val botAlpha = (palette.glassFillBottom.alpha + tintAlphaBoost * 0.50f).coerceIn(0.06f, 0.38f)
        Brush.linearGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = topAlpha),
                0.45f to Color.White.copy(alpha = midAlpha),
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
                1.0f to palette.glassRimSoft.copy(alpha = 0.48f)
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
                        center = Offset(size.width * 0.10f, size.height * 0.06f),
                        radius = r
                    ),
                    center = Offset(size.width * 0.10f, size.height * 0.06f),
                    radius = r
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.accentGold.copy(alpha = 0.06f), Color.Transparent),
                        center = Offset(size.width * 0.92f, size.height * 0.95f),
                        radius = r * 0.72f
                    ),
                    center = Offset(size.width * 0.92f, size.height * 0.95f),
                    radius = r * 0.72f
                )
            }
        }
    }

    return withSheen.border(width = borderWidth, brush = rimBrush, shape = shape)
}

/**
 * Subtle animated diagonal specular light sweep for flagship Liquid Glass hero cards & rings.
 * Automatically disabled in Battery Saver mode to keep 60fps smooth on all phones.
 */
fun Modifier.glassShimmer(
    durationMs: Int = 5200,
    intensity: Float = 0.11f
): Modifier = composed {
    val perfMode = LocalPerfMode.current
    if (perfMode == PerfMode.BATTERY) {
        this
    } else {
        val transition = rememberInfiniteTransition(label = "glass_shimmer")
        val offset by transition.animateFloat(
            initialValue = -0.6f,
            targetValue = 1.6f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = durationMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "shimmer_x"
        )
        drawWithContent {
            drawContent()
            val w = size.width
            val h = size.height
            if (w > 1f && h > 1f) {
                val band = w * 0.42f
                val startX = offset * w
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = intensity),
                            Color.Transparent
                        ),
                        start = Offset(startX - band, 0f),
                        end = Offset(startX + band, h)
                    )
                )
            }
        }
    }
}

/**
 * Tactile spring compression micro-interaction giving Liquid Glass controls responsive depth.
 */
fun Modifier.glassPressScale(interactionSource: MutableInteractionSource): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.965f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 520f),
        label = "glass_press"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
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
        .background(Color.White.copy(alpha = 0.11f))
        .border(borderWidth, Color.White.copy(alpha = 0.22f), shape)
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
                0.0f to Color.White.copy(alpha = 0.62f),
                0.35f to Color.White.copy(alpha = 0.18f),
                0.70f to Color.White.copy(alpha = 0.10f),
                1.0f to p.accentGold.copy(alpha = 0.30f)
            )
        )
    }

    val fallbackBrush = remember(p) {
        Brush.verticalGradient(
            0f to p.bgMid.copy(alpha = 0.86f),
            1f to p.obsidian.copy(alpha = 0.92f)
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
                style = CupertinoMaterials.regular(p.bgBottom.copy(alpha = 0.58f))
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
 * Rich studio-lit Liquid Glass backdrop combining bundled high-resolution optical glass
 * wallpapers (crossfading smoothly across all 4 themes) with subtle vignette contrast layers
 * so Haze GPU blur and frosted glass cards refract genuine glass ribbon highlights.
 */
@Composable
fun AtmosphericBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val p = LocalRsPalette.current
    val theme = LocalGlassTheme.current
    val perfMode = LocalPerfMode.current
    val bgRes = wallpaperResForTheme(theme)

    val vignetteBrush = remember(p) {
        Brush.verticalGradient(
            0f to p.bgTop.copy(alpha = 0.24f),
            0.48f to p.bgMid.copy(alpha = 0.36f),
            1f to p.bgBottom.copy(alpha = 0.62f)
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(p.bgBottom)
    ) {
        if (perfMode == PerfMode.BATTERY) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(0f to p.bgTop, 0.5f to p.bgMid, 1f to p.bgBottom)
                    )
            )
        } else {
            Crossfade(
                targetState = bgRes,
                animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
                label = "theme_wallpaper"
            ) { resId ->
                Image(
                    painter = painterResource(id = resId),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    alpha = 0.88f
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(vignetteBrush)
            )
        }
        content()
    }
}
