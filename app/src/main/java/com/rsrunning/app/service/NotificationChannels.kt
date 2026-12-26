package com.rsrunning.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

object NotificationChannels {
    const val TRACKING = "rs_running_tracking"
    const val SPLITS = "rs_running_splits"
    const val REMINDERS = "rs_running_reminders"

    fun createAll(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val tracking = NotificationChannel(
            TRACKING,
            context.getString(com.rsrunning.app.R.string.notif_channel_tracking),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(com.rsrunning.app.R.string.notif_channel_tracking_desc)
            setShowBadge(false)
            enableVibration(false)
        }

        val splits = NotificationChannel(
            SPLITS,
            context.getString(com.rsrunning.app.R.string.notif_channel_splits),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(com.rsrunning.app.R.string.notif_channel_splits_desc)
            enableVibration(true)
        }

        val reminders = NotificationChannel(
            REMINDERS,
            context.getString(com.rsrunning.app.R.string.notif_channel_reminders),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(com.rsrunning.app.R.string.notif_channel_reminders_desc)
            enableVibration(true)
        }

        nm.createNotificationChannels(listOf(tracking, splits, reminders))
    }
}
