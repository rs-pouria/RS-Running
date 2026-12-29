package com.rsrunning.app.tracking

import com.rsrunning.app.domain.RouteLatLon
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sqrt

/**
 * Douglas-Peucker route simplifier (inspired by gpxpy / OpenTracks)
 * keeping sharp hairpin turns intact while stripping redundant collinear samples
 * for compact local storage and silky 120fps map rendering.
 */
object RouteSimplifier {
    fun simplify(points: List<RouteLatLon>, epsilonMeters: Double = 3.5): List<RouteLatLon> {
        if (points.size <= 3) return points
        return dp(points, 0, points.lastIndex, epsilonMeters)
    }

    private fun dp(pts: List<RouteLatLon>, start: Int, end: Int, eps: Double): List<RouteLatLon> {
        if (end - start <= 1) return listOf(pts[start], pts[end])
        var maxDist = -1.0
        var idx = start
        val a = pts[start]
        val b = pts[end]
        for (i in (start + 1) until end) {
            val d = perpendicularMeters(pts[i], a, b)
            if (d > maxDist) {
                maxDist = d
                idx = i
            }
        }
        return if (maxDist > eps) {
            val left = dp(pts, start, idx, eps)
            val right = dp(pts, idx, end, eps)
            left.dropLast(1) + right
        } else {
            listOf(a, b)
        }
    }

    private fun perpendicularMeters(p: RouteLatLon, a: RouteLatLon, b: RouteLatLon): Double {
        val mPerDegLat = 111_132.0
        val mPerDegLon = 111_320.0 * cos(Math.toRadians(a.lat))
        val px = (p.lon - a.lon) * mPerDegLon
        val py = (p.lat - a.lat) * mPerDegLat
        val bx = (b.lon - a.lon) * mPerDegLon
        val by = (b.lat - a.lat) * mPerDegLat
        val lenSq = bx * bx + by * by
        if (lenSq < 1e-6) return sqrt(px * px + py * py)
        val t = ((px * bx + py * by) / lenSq).coerceIn(0.0, 1.0)
        val dx = px - t * bx
        val dy = py - t * by
        return abs(sqrt(dx * dx + dy * dy))
    }
}
