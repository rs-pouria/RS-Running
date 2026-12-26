package com.rsrunning.app.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.rsrunning.app.data.ActivityEntity
import com.rsrunning.app.data.TrackPointEntity
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object GpxExporter {
    private val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    fun buildGpx(activity: ActivityEntity, points: List<TrackPointEntity>): String {
        val sb = StringBuilder()
        sb.appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        sb.appendLine(
            """<gpx version="1.1" creator="RS Running (Open Source Local Tracker)" xmlns="http://www.topografix.com/GPX/1/1">"""
        )
        sb.appendLine("  <metadata>")
        sb.appendLine("    <name>${escapeXml(activity.title)}</name>")
        sb.appendLine("    <time>${isoFormat.format(Date(activity.startTimeMs))}</time>")
        sb.appendLine("  </metadata>")
        sb.appendLine("  <trk>")
        sb.appendLine("    <name>${escapeXml(activity.title)}</name>")
        sb.appendLine("    <type>${escapeXml(activity.type)}</type>")
        sb.appendLine("    <trkseg>")
        if (points.isNotEmpty()) {
            points.forEach { p ->
                sb.appendLine(
                    """      <trkpt lat="${p.lat}" lon="${p.lon}"><ele>${"%.1f".format(Locale.US, p.altM)}</ele><time>${isoFormat.format(Date(p.timestampMs))}</time></trkpt>"""
                )
            }
        } else {
            val fallback = FormatUtils.decodeRoute(activity.routeJson)
            fallback.forEach { p ->
                val ts = activity.startTimeMs + p.timeOffsetSec * 1000L
                sb.appendLine(
                    """      <trkpt lat="${p.lat}" lon="${p.lon}"><ele>${"%.1f".format(Locale.US, p.altM)}</ele><time>${isoFormat.format(Date(ts))}</time></trkpt>"""
                )
            }
        }
        sb.appendLine("    </trkseg>")
        sb.appendLine("  </trk>")
        sb.appendLine("</gpx>")
        return sb.toString()
    }

    fun shareGpx(context: Context, activity: ActivityEntity, points: List<TrackPointEntity>) {
        val gpx = buildGpx(activity, points)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = activity.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32)
        val file = File(dir, "rs_running_${safeName}_${activity.id}.gpx")
        file.writeText(gpx)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/gpx+xml"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "${activity.title} • RS Running GPX")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Export GPX"))
    }

    fun buildJsonBackup(activities: List<ActivityEntity>): String {
        val root = JSONObject()
        root.put("app", "RS Running")
        root.put("version", 1)
        root.put("exportedAtMs", System.currentTimeMillis())
        val arr = JSONArray()
        activities.forEach { a ->
            arr.put(
                JSONObject()
                    .put("title", a.title)
                    .put("notes", a.notes)
                    .put("type", a.type)
                    .put("startTimeMs", a.startTimeMs)
                    .put("endTimeMs", a.endTimeMs)
                    .put("movingDurationMs", a.movingDurationMs)
                    .put("elapsedDurationMs", a.elapsedDurationMs)
                    .put("distanceMeters", a.distanceMeters)
                    .put("avgPaceSecPerKm", a.avgPaceSecPerKm)
                    .put("bestPaceSecPerKm", a.bestPaceSecPerKm)
                    .put("avgSpeedMps", a.avgSpeedMps)
                    .put("caloriesKcal", a.caloriesKcal)
                    .put("elevationGainM", a.elevationGainM)
                    .put("elevationLossM", a.elevationLossM)
                    .put("steps", a.steps)
                    .put("avgCadenceSpm", a.avgCadenceSpm)
                    .put("strideLengthM", a.strideLengthM)
                    .put("weatherTempC", a.weatherTempC)
                    .put("effortRating", a.effortRating)
                    .put("routeJson", a.routeJson)
            )
        }
        root.put("activities", arr)
        return root.toString(2)
    }

    fun shareJsonBackup(context: Context, activities: List<ActivityEntity>) {
        val json = buildJsonBackup(activities)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "rs_running_backup.json")
        file.writeText(json)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "RS Running Local Backup")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Share Local Backup"))
    }

    private fun escapeXml(s: String): String =
        s.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
}
