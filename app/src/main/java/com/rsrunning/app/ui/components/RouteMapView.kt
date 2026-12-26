package com.rsrunning.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rsrunning.app.domain.RouteLatLon
import com.rsrunning.app.ui.theme.LocalRsPalette
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Sleek monochrome dark route map preview styled directly after the Dribbble reference shots:
 * - Zero API keys, works 100% offline instantaneously
 * - Subtle procedural urban street/topo grid texture
 * - Crisp dark obsidian route polyline with start play pin & finish flag pin
 */
@Composable
fun StylizedRoutePreview(
    points: List<RouteLatLon>,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    showEndpoints: Boolean = true,
    replayFraction: Float = 1f
) {
    val p = LocalRsPalette.current
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(p.mapBase.copy(alpha = 0.92f), p.bgBottom.copy(alpha = 0.95f))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Subtle monochrome street / topographic mesh lines
            val roadColor = p.mapRoad.copy(alpha = 0.42f)
            val minorRoad = p.mapRoad.copy(alpha = 0.22f)
            val seed = if (points.isNotEmpty()) ((points.first().lat * 1000).toInt()) else 17

            for (i in 1..6) {
                val y = (h / 7f) * i + sin(i * 1.4 + seed).toFloat() * 6f
                drawLine(minorRoad, Offset(0f, y), Offset(w, y + cos((i + seed).toDouble()).toFloat() * 14f), strokeWidth = 1.6f)
            }
            for (i in 1..5) {
                val x = (w / 6f) * i + cos(i * 1.2 + seed).toFloat() * 6f
                drawLine(minorRoad, Offset(x, 0f), Offset(x + sin((i + seed).toDouble()).toFloat() * 18f, h), strokeWidth = 1.6f)
            }
            // Major arterial diagonal strokes
            drawLine(roadColor, Offset(0f, h * 0.68f), Offset(w, h * 0.28f), strokeWidth = 3.5f)
            drawLine(roadColor, Offset(w * 0.22f, 0f), Offset(w * 0.78f, h), strokeWidth = 3.2f)
            drawLine(roadColor, Offset(0f, h * 0.25f), Offset(w * 0.58f, h), strokeWidth = 2.4f)

            if (points.size < 2) return@Canvas

            var minLat = Double.MAX_VALUE
            var maxLat = -Double.MAX_VALUE
            var minLon = Double.MAX_VALUE
            var maxLon = -Double.MAX_VALUE
            points.forEach {
                minLat = min(minLat, it.lat)
                maxLat = max(maxLat, it.lat)
                minLon = min(minLon, it.lon)
                maxLon = max(maxLon, it.lon)
            }
            val latSpan = (maxLat - minLat).coerceAtLeast(0.0005)
            val lonSpan = (maxLon - minLon).coerceAtLeast(0.0005)
            val pad = min(w, h) * 0.16f

            fun toOffset(pt: RouteLatLon): Offset {
                val x = pad + ((pt.lon - minLon) / lonSpan).toFloat() * (w - pad * 2f)
                val y = pad + (1f - ((pt.lat - minLat) / latSpan).toFloat()) * (h - pad * 2f)
                return Offset(x, y)
            }

            val limit = (points.size * replayFraction.coerceIn(0.05f, 1f)).toInt().coerceIn(2, points.size)
            val path = Path()
            val first = toOffset(points.first())
            path.moveTo(first.x, first.y)
            for (i in 1 until limit) {
                val pt = toOffset(points[i])
                path.lineTo(pt.x, pt.y)
            }

            // Soft luminous halo behind route stroke
            drawPath(
                path = path,
                color = Color.White.copy(alpha = 0.20f),
                style = Stroke(width = 9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            // Primary crisp obsidian/luminous route stroke
            drawPath(
                path = path,
                color = p.mapRoute,
                style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            if (showEndpoints) {
                val start = toOffset(points.first())
                val end = toOffset(points[limit - 1])

                // Start white play pin
                drawCircle(color = Color.Black.copy(alpha = 0.35f), radius = 14f, center = start)
                drawCircle(color = Color(0xFFF6F8FB), radius = 11f, center = start)
                val playTri = Path().apply {
                    moveTo(start.x - 3f, start.y - 5f)
                    lineTo(start.x + 5f, start.y)
                    lineTo(start.x - 3f, start.y + 5f)
                    close()
                }
                drawPath(playTri, color = Color(0xFF14161A))

                // Finish dark badge with white flag dot
                drawCircle(color = Color.White.copy(alpha = 0.30f), radius = 14f, center = end)
                drawCircle(color = Color(0xFF14161A), radius = 11f, center = end)
                drawLine(Color.White, Offset(end.x - 3f, end.y + 5f), Offset(end.x - 3f, end.y - 5f), strokeWidth = 2f)
                val flag = Path().apply {
                    moveTo(end.x - 3f, end.y - 5f)
                    lineTo(end.x + 5f, end.y - 2f)
                    lineTo(end.x - 3f, end.y + 1f)
                    close()
                }
                drawPath(flag, color = Color.White)
            }
        }
    }
}

/**
 * Full-bleed atmospheric Live Tracking Map canvas featuring the signature liquid-glass
 * directional compass puck (glowing conic sweep + dark arrowhead) and live route trail.
 */
@Composable
fun LiveCompassMapCanvas(
    points: List<RouteLatLon>,
    headingDeg: Float,
    modifier: Modifier = Modifier
) {
    val p = LocalRsPalette.current
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(p.bgTop.copy(alpha = 0.92f), p.bgMid, p.bgBottom),
                    radius = 1200f
                )
            )
    ) {
        val w = size.width
        val h = size.height
        val cx = w * 0.50f
        val cy = h * 0.38f

        // Subtle topographic contour rings & urban grid drifting under compass
        val offsetLat = if (points.isNotEmpty()) ((points.last().lat * 5000) % 120).toFloat() else 0f
        val offsetLon = if (points.isNotEmpty()) ((points.last().lon * 5000) % 120).toFloat() else 0f
        val gridPaint = Color.White.copy(alpha = 0.055f)
        val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 12f), 0f)

        for (i in -2..9) {
            val y = i * 115f + (offsetLat % 115f)
            drawLine(gridPaint, Offset(0f, y), Offset(w, y + 36f), strokeWidth = 1.5f)
        }
        for (i in -2..6) {
            val x = i * 115f - (offsetLon % 115f)
            drawLine(gridPaint, Offset(x, 0f), Offset(x - 28f, h), strokeWidth = 1.5f)
        }
        // Subtle radar range ring
        drawCircle(
            color = Color.White.copy(alpha = 0.09f),
            radius = w * 0.34f,
            center = Offset(cx, cy),
            style = Stroke(width = 1.5f, pathEffect = dash)
        )

        // Trailing route polyline anchored to current live puck position
        if (points.size >= 2) {
            val last = points.last()
            val scale = 26_000f // high visual zoom around runner
            val path = Path()
            val startIdx = (points.size - 120).coerceAtLeast(0)
            for (i in startIdx until points.size) {
                val pt = points[i]
                val dx = ((pt.lon - last.lon) * scale).toFloat()
                val dy = (-(pt.lat - last.lat) * scale).toFloat()
                val sx = cx + dx
                val sy = cy + dy
                if (i == startIdx) path.moveTo(sx, sy) else path.lineTo(sx, sy)
            }
            drawPath(
                path = path,
                color = Color.Black.copy(alpha = 0.25f),
                style = Stroke(width = 24f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = path,
                color = p.obsidian.copy(alpha = 0.88f),
                style = Stroke(width = 15f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        } else {
            // Subtle idle preview curve leading into compass puck (matches reference aesthetic)
            val curve = Path().apply {
                moveTo(cx - w * 0.22f, -20f)
                cubicTo(cx - w * 0.14f, h * 0.18f, cx - w * 0.05f, cy - 90f, cx, cy)
            }
            drawPath(
                path = curve,
                color = p.obsidian.copy(alpha = 0.55f),
                style = Stroke(width = 16f, cap = StrokeCap.Round)
            )
        }

        // Signature Liquid Glass Compass Puck with luminous white directional sweep
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.42f), Color.Transparent),
                center = Offset(cx, cy),
                radius = 120f
            ),
            center = Offset(cx, cy),
            radius = 120f
        )
        rotate(degrees = headingDeg, pivot = Offset(cx, cy)) {
            // Directional light cone
            drawArc(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.85f), Color.White.copy(alpha = 0.18f)),
                    center = Offset(cx, cy),
                    radius = 78f
                ),
                startAngle = -132f,
                sweepAngle = 84f,
                useCenter = true,
                topLeft = Offset(cx - 78f, cy - 78f),
                size = androidx.compose.ui.geometry.Size(156f, 156f)
            )
            // Outer glass ring puck
            drawCircle(
                color = Color.White.copy(alpha = 0.22f),
                radius = 56f,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.72f),
                radius = 56f,
                center = Offset(cx, cy),
                style = Stroke(width = 2.2f)
            )
            // Crisp dark directional arrowhead
            val arrow = Path().apply {
                moveTo(cx, cy - 22f)
                lineTo(cx + 18f, cy + 16f)
                lineTo(cx, cy + 7f)
                lineTo(cx - 18f, cy + 16f)
                close()
            }
            drawPath(arrow, color = p.obsidian)
        }
    }
}
