package com.rsrunning.app.util

import com.rsrunning.app.domain.RouteLatLon
import com.rsrunning.app.domain.UnitSystem
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.roundToInt

object FormatUtils {
    private const val METERS_PER_MILE = 1609.344
    private const val FEET_PER_METER = 3.28084

    fun formatDistance(meters: Double, unit: UnitSystem, decimals: Int = 2): String {
        val value = if (unit.isImperial) meters / METERS_PER_MILE else meters / 1000.0
        return String.format(Locale.US, "%.${decimals}f", value)
    }

    private fun ltr(text: String): String = "\u2066$text\u2069"

    fun formatDistanceWithUnit(meters: Double, unit: UnitSystem, decimals: Int = 2): String =
        ltr("${formatDistance(meters, unit, decimals)} ${unit.distanceUnit}")

    fun formatDuration(ms: Long): String {
        val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatPace(secPerKm: Double, unit: UnitSystem): String {
        if (secPerKm <= 0.0 || secPerKm.isNaN() || secPerKm.isInfinite() || secPerKm > 3600.0) {
            return "--:--"
        }
        val adj = if (unit.isImperial) secPerKm * 1.609344 else secPerKm
        val totalSec = adj.roundToInt().coerceAtLeast(1)
        val min = totalSec / 60
        val sec = totalSec % 60
        return String.format(Locale.US, "%d:%02d", min, sec)
    }

    fun formatPaceWithUnit(secPerKm: Double, unit: UnitSystem): String =
        ltr("${formatPace(secPerKm, unit)}${unit.paceUnit}")

    fun formatElevation(meters: Double, unit: UnitSystem, withSign: Boolean = true): String {
        val value = (if (unit.isImperial) meters * FEET_PER_METER else meters).roundToInt()
        val prefix = if (withSign && value > 0) "+" else ""
        return ltr("$prefix$value${unit.elevUnit}")
    }

    fun formatCalories(kcal: Double): String = ltr("${kcal.roundToInt()} kcal")

    fun relativeTime(timestampMs: Long, isFa: Boolean): String {
        val diff = (System.currentTimeMillis() - timestampMs).coerceAtLeast(0L)
        val mins = diff / 60_000L
        val hours = mins / 60L
        val days = hours / 24L
        return when {
            mins < 2 -> if (isFa) "همین الان" else "Just now"
            mins < 60 -> if (isFa) "$mins دقیقه پیش" else "$mins min ago"
            hours < 24 -> if (isFa) "$hours ساعت پیش" else "$hours hours ago"
            days == 1L -> if (isFa) "دیروز" else "Yesterday"
            days < 7 -> if (isFa) "$days روز پیش" else "$days days ago"
            else -> {
                val cal = java.util.Calendar.getInstance().apply { timeInMillis = timestampMs }
                String.format(
                    Locale.US,
                    "%d/%02d/%02d",
                    cal.get(java.util.Calendar.YEAR),
                    cal.get(java.util.Calendar.MONTH) + 1,
                    cal.get(java.util.Calendar.DAY_OF_MONTH)
                )
            }
        }
    }

    fun encodeRoute(points: List<RouteLatLon>, maxPoints: Int = 280): String {
        if (points.isEmpty()) return "[]"
        val step = (points.size.toDouble() / maxPoints).coerceAtLeast(1.0)
        val arr = JSONArray()
        var idx = 0.0
        while (idx < points.size) {
            val p = points[idx.toInt().coerceAtMost(points.lastIndex)]
            val obj = JSONObject()
                .put("la", p.lat)
                .put("lo", p.lon)
                .put("al", p.altM)
                .put("pa", p.paceSecPerKm)
                .put("t", p.timeOffsetSec)
            arr.put(obj)
            idx += step
        }
        return arr.toString()
    }

    fun decodeRoute(json: String): List<RouteLatLon> {
        if (json.isBlank() || json == "[]") return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                RouteLatLon(
                    lat = obj.optDouble("la", 0.0),
                    lon = obj.optDouble("lo", 0.0),
                    altM = obj.optDouble("al", 0.0),
                    paceSecPerKm = obj.optDouble("pa", 0.0),
                    timeOffsetSec = obj.optLong("t", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }
}
