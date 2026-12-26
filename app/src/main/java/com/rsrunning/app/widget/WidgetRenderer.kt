package com.rsrunning.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.widget.RemoteViews
import com.rsrunning.app.MainActivity
import com.rsrunning.app.R
import com.rsrunning.app.data.AppPreferences
import com.rsrunning.app.util.FormatUtils

object WidgetRenderer {
    fun renderProgressRing(progress: Float, percent: Int, sizePx: Int = 220): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = sizePx / 2f
        val cy = sizePx / 2f
        val stroke = sizePx * 0.105f
        val pad = stroke * 0.85f
        val rect = RectF(pad, pad, sizePx - pad, sizePx - pad)

        // Inner frosted orb
        val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(38, 255, 255, 255)
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, (sizePx / 2f) - stroke * 1.45f, orbPaint)

        // Hairline specular rim
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(72, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        canvas.drawCircle(cx, cy, (sizePx / 2f) - stroke * 1.45f, rimPaint)

        // Track ring
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(46, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawArc(rect, 0f, 360f, false, trackPaint)

        // Active liquid luminous arc
        val clamped = progress.coerceIn(0.02f, 1f)
        val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
            shader = SweepGradient(
                cx, cy,
                intArrayOf(
                    Color.rgb(245, 247, 250),
                    Color.rgb(232, 196, 104),
                    Color.rgb(245, 247, 250)
                ),
                floatArrayOf(0f, 0.55f, 1f)
            )
        }
        canvas.save()
        canvas.rotate(-90f, cx, cy)
        canvas.drawArc(rect, 0f, clamped * 360f, false, arcPaint)
        canvas.restore()

        // Center percentage text
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(245, 247, 250)
            textAlign = Paint.Align.CENTER
            textSize = sizePx * 0.23f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val textY = cy - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText("$percent%", cx, textY, textPaint)
        return bmp
    }

    fun updateAllWidgets(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val dailyIds = manager.getAppWidgetIds(ComponentName(context, RsDailyWidgetProvider::class.java))
        if (dailyIds.isNotEmpty()) {
            dailyIds.forEach { id -> updateDaily(context, manager, id) }
        }
        val compactIds = manager.getAppWidgetIds(ComponentName(context, RsCompactWidgetProvider::class.java))
        if (compactIds.isNotEmpty()) {
            compactIds.forEach { id -> updateCompact(context, manager, id) }
        }
    }

    fun updateDaily(context: Context, manager: AppWidgetManager, widgetId: Int) {
        val snap = AppPreferences(context).readWidgetSnapshot()
        val progress = if (snap.weekGoalMeters > 0) (snap.weekDistanceMeters / snap.weekGoalMeters).toFloat() else 0f
        val pct = (progress * 100f).toInt().coerceIn(0, 100)

        val views = RemoteViews(context.packageName, R.layout.widget_daily)
        views.setImageViewBitmap(R.id.widget_progress_ring, renderProgressRing(progress, pct, 220))
        views.setTextViewText(R.id.widget_brand, if (snap.isFa) "RS RUNNING • هفته جاری" else "RS RUNNING • THIS WEEK")
        views.setTextViewText(R.id.widget_week_distance, FormatUtils.formatDistanceWithUnit(snap.weekDistanceMeters, snap.unitSystem, 1))
        views.setTextViewText(
            R.id.widget_streak,
            if (snap.isFa) "${snap.streakDays} روز استریک" else "${snap.streakDays}d Streak"
        )
        views.setTextViewText(
            R.id.widget_runs,
            if (snap.isFa) "${snap.weekRuns} تمرین" else "${snap.weekRuns} runs"
        )
        views.setTextViewText(R.id.widget_start_label, if (snap.isFa) "شروع" else "START")

        val openAppPi = PendingIntent.getActivity(
            context, 3001,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val startRunPi = PendingIntent.getActivity(
            context, 3002,
            Intent(context, MainActivity::class.java).apply {
                action = "com.rsrunning.app.ACTION_OPEN_TRACK"
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_daily_root, openAppPi)
        views.setOnClickPendingIntent(R.id.widget_start_btn, startRunPi)
        manager.updateAppWidget(widgetId, views)
    }

    fun updateCompact(context: Context, manager: AppWidgetManager, widgetId: Int) {
        val snap = AppPreferences(context).readWidgetSnapshot()
        val progress = if (snap.weekGoalMeters > 0) (snap.weekDistanceMeters / snap.weekGoalMeters).toFloat() else 0f
        val pct = (progress * 100f).toInt().coerceIn(0, 100)

        val views = RemoteViews(context.packageName, R.layout.widget_compact)
        views.setImageViewBitmap(R.id.widget_compact_ring, renderProgressRing(progress, pct, 180))
        views.setTextViewText(
            R.id.widget_compact_streak,
            if (snap.isFa) "${snap.streakDays} روز استریک" else "${snap.streakDays}d Streak"
        )
        views.setTextViewText(R.id.widget_compact_start, if (snap.isFa) "شروع تمرین" else "START RUN")

        val openAppPi = PendingIntent.getActivity(
            context, 3003,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val startRunPi = PendingIntent.getActivity(
            context, 3004,
            Intent(context, MainActivity::class.java).apply {
                action = "com.rsrunning.app.ACTION_OPEN_TRACK"
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_compact_root, openAppPi)
        views.setOnClickPendingIntent(R.id.widget_compact_start, startRunPi)
        manager.updateAppWidget(widgetId, views)
    }
}
