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
        runCatching { NotificationChannels.createAll(this) }

        // Configure OSMDroid tile cache locally with policy-compliant User-Agent
        runCatching {
            Configuration.getInstance().apply {
                userAgentValue = "RS-Running/${BuildConfig.VERSION_NAME} (https://github.com/rs-pouria/RS-Running)"
                osmdroidBasePath = File(filesDir, "osmdroid").apply { mkdirs() }
                osmdroidTileCache = File(cacheDir, "osmdroid_tiles").apply { mkdirs() }
                tileFileSystemCacheMaxBytes = 120L * 1024L * 1024L
            }
        }

        if (runCatching { preferences.current.reminderEnabled }.getOrDefault(false)) {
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
