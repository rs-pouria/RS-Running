package com.rsrunning.app.ui.components

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.drawable.ShapeDrawable
import android.graphics.drawable.shapes.OvalShape
import android.view.MotionEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rsrunning.app.data.MapStyle
import com.rsrunning.app.domain.GlassTheme
import com.rsrunning.app.domain.RouteLatLon
import com.rsrunning.app.ui.theme.LocalRsPalette
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import kotlin.math.max
import kotlin.math.min

/**
 * Builds a sleek custom ColorMatrixColorFilter transforming live OpenStreetMap tiles
 * to harmonize seamlessly with the active RS Running Liquid Glass theme:
 * - Slate Quartz: matte charcoal-slate streets with soft silver roads
 * - Midnight Obsidian: ultra-dark OLED night map
 * - Alpine Frost: cool slate-blue winter monochrome map
 */
fun createThemeMapFilter(glassTheme: GlassTheme): ColorMatrixColorFilter {
    val invert = floatArrayOf(
        -1f, 0f, 0f, 0f, 255f,
        0f, -1f, 0f, 0f, 255f,
        0f, 0f, -1f, 0f, 255f,
        0f, 0f, 0f, 1f, 0f
    )
    val desat = ColorMatrix().apply { setSaturation(0.08f) }
    val tone = when (glassTheme) {
        GlassTheme.SLATE_QUARTZ -> floatArrayOf(
            0.52f, 0f, 0f, 0f, 44f,
            0f, 0.54f, 0f, 0f, 48f,
            0f, 0f, 0.59f, 0f, 56f,
            0f, 0f, 0f, 1f, 0f
        )
        GlassTheme.MIDNIGHT_OBSIDIAN -> floatArrayOf(
            0.34f, 0f, 0f, 0f, 12f,
            0f, 0.36f, 0f, 0f, 14f,
            0f, 0f, 0.42f, 0f, 18f,
            0f, 0f, 0f, 1f, 0f
        )
        GlassTheme.ALPINE_FROST -> floatArrayOf(
            0.50f, 0f, 0f, 0f, 46f,
            0f, 0.58f, 0f, 0f, 58f,
            0f, 0f, 0.68f, 0f, 74f,
            0f, 0f, 0f, 1f, 0f
        )
    }
    val matrix = ColorMatrix(invert)
    matrix.postConcat(desat)
    matrix.postConcat(ColorMatrix(tone))
    return ColorMatrixColorFilter(matrix)
}

/**
 * REAL interactive OSMDroid street/topo map styled directly in RS Running's dark Liquid Glass palette.
 * Supports pan, pinch-zoom, auto-follow live GPS puck, route polyline drawing, and zero API keys.
 */
@Composable
fun RealInteractiveMap(
    routePoints: List<RouteLatLon>,
    currentLat: Double?,
    currentLon: Double?,
    glassTheme: GlassTheme,
    mapStyle: MapStyle,
    modifier: Modifier = Modifier,
    followUser: Boolean = true,
    interactive: Boolean = true,
    recenterNonce: Int = 0,
    replayFraction: Float = 1f,
    routeColorOverride: Color? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val p = LocalRsPalette.current
    val routeArgb = (routeColorOverride ?: p.accentGold).toArgb()
    val haloArgb = Color.Black.copy(alpha = 0.55f).toArgb()

    val mapView = remember {
        MapView(context).apply {
            setMultiTouchControls(interactive)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            isHorizontalMapRepetitionEnabled = false
            isVerticalMapRepetitionEnabled = false
            minZoomLevel = 3.0
            maxZoomLevel = 20.0
            controller.setZoom(16.5)
            // Start cleanly centered on Tehran or user's last fix until real GPS locks
            val initPt = if (currentLat != null && currentLon != null) {
                GeoPoint(currentLat, currentLon)
            } else if (routePoints.isNotEmpty()) {
                GeoPoint(routePoints.last().lat, routePoints.last().lon)
            } else {
                GeoPoint(35.6892, 51.3890)
            }
            controller.setCenter(initPt)
            setBackgroundColor(p.mapBase.toArgb())
            if (!interactive) {
                setOnTouchListener { _, event -> event.action == MotionEvent.ACTION_MOVE }
            }
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier.fillMaxSize(),
        update = { mv ->
            val targetSource = when (mapStyle) {
                MapStyle.TOPO -> TileSourceFactory.OpenTopo
                else -> TileSourceFactory.MAPNIK
            }
            if (mv.tileProvider.tileSource.name() != targetSource.name()) {
                mv.setTileSource(targetSource)
            }
            mv.overlayManager.tilesOverlay.setColorFilter(
                if (mapStyle == MapStyle.SLATE_DARK) createThemeMapFilter(glassTheme) else null
            )
            mv.overlayManager.tilesOverlay.loadingBackgroundColor = p.mapBase.toArgb()
            mv.overlayManager.tilesOverlay.loadingLineColor = p.mapRoad.toArgb()

            mv.overlays.clear()

            val limit = if (routePoints.size >= 2) {
                (routePoints.size * replayFraction.coerceIn(0.02f, 1f)).toInt().coerceIn(2, routePoints.size)
            } else routePoints.size

            val visibleGeo = routePoints.take(limit).map { GeoPoint(it.lat, it.lon) }

            if (visibleGeo.size >= 2) {
                // Dark shadow under polyline for crisp readability on every tile layer
                val halo = Polyline(mv).apply {
                    setPoints(visibleGeo)
                    outlinePaint.color = haloArgb
                    outlinePaint.strokeWidth = 18f
                    outlinePaint.strokeCap = Paint.Cap.ROUND
                    outlinePaint.strokeJoin = Paint.Join.ROUND
                    outlinePaint.isAntiAlias = true
                }
                val line = Polyline(mv).apply {
                    setPoints(visibleGeo)
                    outlinePaint.color = routeArgb
                    outlinePaint.strokeWidth = 10f
                    outlinePaint.strokeCap = Paint.Cap.ROUND
                    outlinePaint.strokeJoin = Paint.Join.ROUND
                    outlinePaint.isAntiAlias = true
                }
                mv.overlays.add(halo)
                mv.overlays.add(line)

                // Start dot (white with dark rim)
                val startMarker = Marker(mv).apply {
                    position = visibleGeo.first()
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    icon = createCircleDrawable(26, Color(0xFFF6F8FB).toArgb(), Color(0xFF14161A).toArgb(), 5)
                    title = "Start"
                }
                mv.overlays.add(startMarker)

                if (!followUser && visibleGeo.size >= 2) {
                    val endMarker = Marker(mv).apply {
                        position = visibleGeo.last()
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        icon = createCircleDrawable(28, Color(0xFF14161A).toArgb(), routeArgb, 5)
                        title = "Finish"
                    }
                    mv.overlays.add(endMarker)
                }
            }

            // Live pulsing user GPS marker
            if (currentLat != null && currentLon != null) {
                val userPt = GeoPoint(currentLat, currentLon)
                val haloMarker = Marker(mv).apply {
                    position = userPt
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    icon = createCircleDrawable(76, Color(routeArgb).copy(alpha = 0.25f).toArgb(), Color.Transparent.toArgb(), 0)
                }
                val coreMarker = Marker(mv).apply {
                    position = userPt
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    icon = createCircleDrawable(34, Color(0xFFF6F8FB).toArgb(), Color(0xFF14161A).toArgb(), 6)
                }
                mv.overlays.add(haloMarker)
                mv.overlays.add(coreMarker)

                if (followUser) {
                    mv.controller.animateTo(userPt)
                    if (recenterNonce > 0) mv.controller.setZoom(17.0)
                }
            } else if (visibleGeo.size >= 2 && !followUser && recenterNonce >= 0 && replayFraction >= 0.99f) {
                runCatching {
                    val box = BoundingBox.fromGeoPoints(visibleGeo).increaseByScale(1.38f)
                    mv.zoomToBoundingBox(box, false)
                }
            }
            mv.invalidate()
        }
    )
}

private fun createCircleDrawable(sizePx: Int, fillArgb: Int, strokeArgb: Int, strokePx: Int): android.graphics.drawable.Drawable {
    val bg = ShapeDrawable(OvalShape()).apply {
        intrinsicWidth = sizePx
        intrinsicHeight = sizePx
        paint.color = fillArgb
        paint.isAntiAlias = true
    }
    if (strokePx <= 0) return bg
    val outer = ShapeDrawable(OvalShape()).apply {
        intrinsicWidth = sizePx
        intrinsicHeight = sizePx
        paint.color = strokeArgb
        paint.isAntiAlias = true
    }
    return android.graphics.drawable.LayerDrawable(arrayOf(outer, bg)).apply {
        setLayerInset(1, strokePx, strokePx, strokePx, strokePx)
    }
}

/**
 * Lightweight crisp route thumbnail used inside scrollable feed cards so Recycler/LazyColumn
 * stays silky 120fps without instantiating dozens of heavy MapView tiles simultaneously.
 * Tapping the card opens the full interactive real street map!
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
                    listOf(p.mapBase.copy(alpha = 0.95f), p.bgBottom.copy(alpha = 0.98f))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Clean faint coordinate reticle
            val grid = Color.White.copy(alpha = 0.06f)
            for (i in 1..4) {
                drawLine(grid, Offset(0f, h * i / 5f), Offset(w, h * i / 5f), strokeWidth = 1f)
                drawLine(grid, Offset(w * i / 5f, 0f), Offset(w * i / 5f, h), strokeWidth = 1f)
            }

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
            val pad = min(w, h) * 0.18f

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

            drawPath(
                path = path,
                color = Color.Black.copy(alpha = 0.35f),
                style = Stroke(width = 10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = path,
                color = p.mapRoute,
                style = Stroke(width = 5.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            if (showEndpoints) {
                val start = toOffset(points.first())
                val end = toOffset(points[limit - 1])
                drawCircle(color = Color(0xFFF6F8FB), radius = 9f, center = start)
                drawCircle(color = p.obsidian, radius = 4f, center = start)
                drawCircle(color = p.obsidian, radius = 10f, center = end)
                drawCircle(color = p.mapRoute, radius = 5f, center = end)
            }
        }
    }
}
