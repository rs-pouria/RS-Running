package com.rsrunning.app.util

import android.content.Context
import android.net.Uri
import com.rsrunning.app.data.ActivityEntity
import com.rsrunning.app.data.TrackPointEntity
import com.rsrunning.app.domain.ActivityType
import com.rsrunning.app.domain.RouteLatLon
import com.rsrunning.app.tracking.ElevationSmoother
import com.rsrunning.app.tracking.KalmanLocationFilter
import com.rsrunning.app.tracking.MetricsCalculator
import com.rsrunning.app.tracking.RouteSimplifier
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class ImportedGpxWorkout(
    val activity: ActivityEntity,
    val points: List<TrackPointEntity>
)

/**
 * Zero-dependency standards-compliant GPX 1.1 importer (inspired by gpxpy & OfflineGPX).
 * Imports real routes from Strava, Garmin, OpenTracks, RunnerUp, or Komoot strictly locally.
 */
object GpxImporter {
    private val isoFormats = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ssXXX"
    ).map { fmt ->
        SimpleDateFormat(fmt, Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
    }

    fun parseFromUri(context: Context, uri: Uri, weightKg: Float): ImportedGpxWorkout? {
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: return null
        return parse(text, weightKg)
    }

    fun parse(xml: String, weightKg: Float = 72f): ImportedGpxWorkout? {
        if (!xml.contains("<trkpt", ignoreCase = true) && !xml.contains("<rtept", ignoreCase = true)) {
            return null
        }
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        val parser = factory.newPullParser().apply { setInput(StringReader(xml)) }

        var title = "Imported GPX"
        var typeRaw = "RUN"
        val rawPoints = ArrayList<TrackPointEntity>(512)

        var inPoint = false
        var lat = 0.0
        var lon = 0.0
        var ele = 0.0
        var timeMs = 0L
        var curTag = ""
        val textBuf = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    curTag = parser.name.lowercase(Locale.US)
                    textBuf.setLength(0)
                    if (curTag == "trkpt" || curTag == "rtept") {
                        inPoint = true
                        lat = parser.getAttributeValue(null, "lat")?.toDoubleOrNull() ?: 0.0
                        lon = parser.getAttributeValue(null, "lon")?.toDoubleOrNull() ?: 0.0
                        ele = 0.0
                        timeMs = 0L
                    }
                }
                XmlPullParser.TEXT -> textBuf.append(parser.text)
                XmlPullParser.END_TAG -> {
                    val endTag = parser.name.lowercase(Locale.US)
                    val content = textBuf.toString().trim()
                    if (inPoint) {
                        when (endTag) {
                            "ele" -> ele = content.toDoubleOrNull() ?: 0.0
                            "time" -> timeMs = parseIsoTime(content)
                            "trkpt", "rtept" -> {
                                if (lat != 0.0 || lon != 0.0) {
                                    rawPoints.add(
                                        TrackPointEntity(
                                            activityId = 0L,
                                            lat = lat,
                                            lon = lon,
                                            altM = ele,
                                            timestampMs = timeMs,
                                            accuracyM = 4f,
                                            speedMps = 0f,
                                            cadenceSpm = 0
                                        )
                                    )
                                }
                                inPoint = false
                            }
                        }
                    } else if (content.isNotBlank()) {
                        when (endTag) {
                            "name" -> if (title == "Imported GPX") title = content.take(60)
                            "type" -> typeRaw = mapActivityType(content)
                        }
                    }
                }
            }
            event = parser.next()
        }

        if (rawPoints.size < 2) return null

        val actType = ActivityType.fromId(typeRaw)
        val elevSmoother = ElevationSmoother()
        var totalDist = 0.0
        val startMs = rawPoints.first().timestampMs.takeIf { it > 0L } ?: System.currentTimeMillis()
        var endMs = rawPoints.last().timestampMs.takeIf { it > startMs } ?: startMs
        val route = ArrayList<RouteLatLon>(rawPoints.size)

        for (i in rawPoints.indices) {
            val pt = rawPoints[i]
            val delta = if (i > 0) {
                KalmanLocationFilter.haversineMeters(rawPoints[i - 1].lat, rawPoints[i - 1].lon, pt.lat, pt.lon)
            } else 0.0
            totalDist += delta
            elevSmoother.update(pt.altM, delta)
            val dtSec = if (i > 0 && pt.timestampMs > rawPoints[i - 1].timestampMs) {
                ((pt.timestampMs - rawPoints[i - 1].timestampMs) / 1000.0).coerceAtLeast(0.5)
            } else 0.0
            val pace = if (delta > 1.0 && dtSec > 0.0) (1000.0 / (delta / dtSec)).coerceIn(90.0, 2400.0) else 0.0
            val offsetSec = if (pt.timestampMs >= startMs) (pt.timestampMs - startMs) / 1000L else i.toLong()
            route.add(RouteLatLon(pt.lat, pt.lon, elevSmoother.currentAltitudeM, pace, offsetSec))
        }

        val durationMs = if (endMs > startMs) endMs - startMs else (totalDist / 2.6 * 1000.0).toLong().coerceAtLeast(60_000L)
        if (endMs <= startMs) endMs = startMs + durationMs

        val avgPace = MetricsCalculator.paceSecPerKm(totalDist, durationMs)
        val avgSpeed = totalDist / (durationMs / 1000.0)
        val calories = MetricsCalculator.caloriesForDelta(
            type = actType,
            weightKg = weightKg,
            distanceDeltaM = totalDist,
            elevationGainDeltaM = elevSmoother.totalGainM,
            durationDeltaSec = durationMs / 1000.0
        )
        val simplified = RouteSimplifier.simplify(route, epsilonMeters = 3.5)

        val entity = ActivityEntity(
            title = title,
            notes = "GPX 1.1",
            type = actType.id,
            startTimeMs = startMs,
            endTimeMs = endMs,
            movingDurationMs = durationMs,
            elapsedDurationMs = durationMs,
            distanceMeters = totalDist,
            avgPaceSecPerKm = avgPace,
            bestPaceSecPerKm = avgPace * 0.90,
            avgSpeedMps = avgSpeed,
            caloriesKcal = calories,
            elevationGainM = elevSmoother.totalGainM,
            elevationLossM = elevSmoother.totalLossM,
            steps = if (actType == ActivityType.CYCLE) 0 else (totalDist / 0.78).toInt(),
            avgCadenceSpm = 0,
            strideLengthM = 0.0,
            weatherTempC = 0,
            effortRating = 3,
            isSample = false,
            routeJson = FormatUtils.encodeRoute(simplified)
        )
        return ImportedGpxWorkout(entity, rawPoints)
    }

    private fun parseIsoTime(raw: String): Long {
        if (raw.isBlank()) return 0L
        for (fmt in isoFormats) {
            runCatching { return fmt.parse(raw)?.time ?: 0L }
        }
        return 0L
    }

    private fun mapActivityType(raw: String): String {
        val l = raw.lowercase(Locale.US)
        return when {
            "walk" in l -> "WALK"
            "trail" in l -> "TRAIL"
            "hik" in l -> "HIKE"
            "cycl" in l || "bike" in l || "ride" in l -> "CYCLE"
            else -> "RUN"
        }
    }
}
