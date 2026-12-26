package com.rsrunning.app.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.rsrunning.app.data.ActivityEntity
import com.rsrunning.app.domain.ActivityType
import com.rsrunning.app.domain.UnitSystem
import java.io.File
import kotlin.math.max
import kotlin.math.min

/**
 * Renders a crisp 1080x1350 shareable Liquid Glass workout summary PNG card
 * straight on-device so athletes can share real runs to Telegram, Instagram, or WhatsApp.
 */
object SummaryCardGenerator {
    fun shareSummaryCard(
        context: Context,
        activity: ActivityEntity,
        userName: String,
        unit: UnitSystem,
        isFa: Boolean
    ) {
        val w = 1080
        val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        // Atmospheric slate obsidian background
        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(Color.rgb(86, 92, 102), Color.rgb(48, 53, 62), Color.rgb(20, 22, 26)),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Subtle glowing ambient orb
        val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(38, 255, 255, 255)
        }
        c.drawCircle(w * 0.82f, h * 0.16f, 340f, orbPaint)

        // Outer glass frame card
        val cardRect = RectF(64f, 64f, w - 64f, h - 64f)
        val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(36, 255, 255, 255)
        }
        val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.argb(95, 255, 255, 255)
        }
        c.drawRoundRect(cardRect, 56f, 56f, cardFill)
        c.drawRoundRect(cardRect, 56f, 56f, cardBorder)

        // Brand Header
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(232, 196, 104)
            textSize = 36f
            letterSpacing = 0.18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        c.drawText("RS RUNNING", 120f, 152f, brandPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(245, 247, 250)
            textSize = 54f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        c.drawText(activity.title.take(26), 120f, 228f, titlePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(184, 191, 201)
            textSize = 30f
        }
        val typeLabel = ActivityType.fromId(activity.type).label(isFa)
        c.drawText("$userName  •  $typeLabel", 120f, 276f, subPaint)

        // Route Map Box
        val routePoints = FormatUtils.decodeRoute(activity.routeJson)
        val mapRect = RectF(110f, 330f, w - 110f, 820f)
        c.drawRoundRect(mapRect, 36f, 36f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(120, 20, 22, 26) })
        c.drawRoundRect(mapRect, 36f, 36f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.argb(55, 255, 255, 255)
        })

        if (routePoints.size >= 2) {
            var minLat = Double.MAX_VALUE; var maxLat = -Double.MAX_VALUE
            var minLon = Double.MAX_VALUE; var maxLon = -Double.MAX_VALUE
            routePoints.forEach {
                minLat = min(minLat, it.lat); maxLat = max(maxLat, it.lat)
                minLon = min(minLon, it.lon); maxLon = max(maxLon, it.lon)
            }
            val latSpan = (maxLat - minLat).coerceAtLeast(0.0005)
            val lonSpan = (maxLon - minLon).coerceAtLeast(0.0005)
            val pad = 70f
            val path = Path()
            routePoints.forEachIndexed { idx, pt ->
                val x = mapRect.left + pad + ((pt.lon - minLon) / lonSpan).toFloat() * (mapRect.width() - pad * 2)
                val y = mapRect.top + pad + (1f - ((pt.lat - minLat) / latSpan).toFloat()) * (mapRect.height() - pad * 2)
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 14f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = Color.rgb(232, 196, 104)
            })
        } else {
            val noGpsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(140, 245, 247, 250)
                textAlign = Paint.Align.CENTER
                textSize = 36f
            }
            c.drawText(if (isFa) "ثبت بدون GPS" else "Manual / Indoor Session", w / 2f, mapRect.centerY() + 12f, noGpsPaint)
        }

        // Hero Distance
        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(245, 247, 250)
            textAlign = Paint.Align.CENTER
            textSize = 128f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        c.drawText(FormatUtils.formatDistanceWithUnit(activity.distanceMeters, unit, 2), w / 2f, 975f, heroPaint)

        // Bottom 3 Metric Pills
        val labels = if (isFa) listOf("زمان", "میانگین پیس", "کالری") else listOf("DURATION", "AVG PACE", "CALORIES")
        val values = listOf(
            FormatUtils.formatDuration(activity.movingDurationMs),
            FormatUtils.formatPaceWithUnit(activity.avgPaceSecPerKm, unit),
            "${activity.caloriesKcal.toInt()} kcal"
        )
        val cellW = (w - 220f) / 3f
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(245, 247, 250)
            textAlign = Paint.Align.CENTER
            textSize = 42f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(162, 171, 184)
            textAlign = Paint.Align.CENTER
            textSize = 24f
            letterSpacing = 0.08f
        }
        for (i in 0..2) {
            val left = 110f + i * cellW + 8f
            val right = left + cellW - 16f
            val pillRect = RectF(left, 1030f, right, 1175f)
            c.drawRoundRect(pillRect, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(42, 255, 255, 255) })
            c.drawText(values[i], pillRect.centerX(), 1102f, valPaint)
            c.drawText(labels[i], pillRect.centerX(), 1146f, lblPaint)
        }

        val footPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(150, 208, 214, 223)
            textAlign = Paint.Align.CENTER
            textSize = 24f
        }
        c.drawText("100% Local • Open Source • RS Running", w / 2f, 1245f, footPaint)

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "rs_running_card_${activity.id}.png")
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
        bmp.recycle()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "${activity.title} • ${FormatUtils.formatDistanceWithUnit(activity.distanceMeters, unit)} • RS Running")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, if (isFa) "اشتراک‌گذاری کارت تمرین" else "Share Workout Card"))
    }
}
