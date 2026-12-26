package com.rsrunning.app

import android.app.Application
import com.rsrunning.app.data.AppPreferences
import com.rsrunning.app.data.RsRunningDatabase
import com.rsrunning.app.service.NotificationChannels
import com.rsrunning.app.service.ReminderReceiver
import org.osmdroid.config.Configuration
import java.io.File

class RsRunningApp : Application() {
    val database: RsRunningDatabase by lazy { RsRunningDatabase.getInstance(this) }
    val preferences: AppPreferences by lazy { AppPreferences(this) }

    override fun onCreate() {
        super.onCreate()
        NotificationChannels.createAll(this)

        // Configure OSMDroid tile cache locally with clean User-Agent
        Configuration.getInstance().apply {
            userAgentValue = "RS-Running/1.0 (OpenSource Local Fitness Tracker)"
            osmdroidBasePath = File(filesDir, "osmdroid")
            osmdroidTileCache = File(cacheDir, "osmdroid_tiles")
            tileFileSystemCacheMaxBytes = 120L * 1024L * 1024L
        }

        if (preferences.current.reminderEnabled) {
            runCatching {
                ReminderReceiver.scheduleDaily(
                    this,
                    preferences.current.reminderHour,
                    preferences.current.reminderMinute
                )
            }
        }
    }
}
