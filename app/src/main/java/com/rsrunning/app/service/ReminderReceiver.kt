package com.rsrunning.app.service

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.rsrunning.app.MainActivity
import com.rsrunning.app.R
import com.rsrunning.app.data.AppPreferences
import java.util.Calendar

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = AppPreferences(context)
        val settings = prefs.current
        if (!settings.reminderEnabled) return

        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> {
                scheduleDaily(context, settings.reminderHour, settings.reminderMinute)
            }
            ACTION_DAILY_REMINDER -> {
                NotificationChannels.createAll(context)
                val openIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val pi = PendingIntent.getActivity(
                    context,
                    7001,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val snap = prefs.readWidgetSnapshot()
                val title = if (settings.isFa) {
                    if (snap.streakDays > 0) "استریک ${snap.streakDays} روزه‌ات را حفظ کن!" else "وقت حرکت رسیده!"
                } else {
                    if (snap.streakDays > 0) "Keep your ${snap.streakDays}-day streak alive!" else "Ready for a quick run or walk?"
                }
                val body = if (settings.isFa) {
                    "حتی ۱۵ دقیقه پیاده‌روی سریع پیشرفت هفتگی شما را جلو می‌برد."
                } else {
                    "Even a brisk 15-minute session moves your Liquid Glass ring forward."
                }
                val notif = NotificationCompat.Builder(context, NotificationChannels.REMINDERS)
                    .setSmallIcon(R.drawable.ic_notif_run)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .setContentIntent(pi)
                    .build()
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIF_ID_REMINDER, notif)

                // Reschedule for tomorrow
                scheduleDaily(context, settings.reminderHour, settings.reminderMinute)
            }
        }
    }

    companion object {
        const val ACTION_DAILY_REMINDER = "com.rsrunning.app.ACTION_DAILY_REMINDER"
        private const val NOTIF_ID_REMINDER = 4401

        fun scheduleDaily(context: Context, hour: Int, minute: Int) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_DAILY_REMINDER
            }
            val pi = PendingIntent.getBroadcast(
                context,
                4401,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= System.currentTimeMillis() + 30_000L) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            am.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                cal.timeInMillis,
                AlarmManager.INTERVAL_DAY,
                pi
            )
        }

        fun cancel(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_DAILY_REMINDER
            }
            val pi = PendingIntent.getBroadcast(
                context,
                4401,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            am.cancel(pi)
        }
    }
}
