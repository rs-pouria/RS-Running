package com.rsrunning.app.data

/**
 * RS Running v2.0 ships with ZERO fake/sample data.
 * If a user upgraded from v1.0, this performs a one-time cleanup of any legacy sample rows
 * so every single chart, PR, streak, and card strictly reflects real user workouts.
 */
object LegacyCleanup {
    suspend fun purgeLegacySamplesIfNeeded(db: RsRunningDatabase, prefs: AppPreferences) {
        if (prefs.legacySamplesPurged) return
        val deleted = db.activityDao().countSamples()
        if (deleted > 0) {
            db.activityDao().deleteSamples()
            // Re-evaluate PRs purely from real user activities
            db.personalRecordDao().clearAll()
            db.notificationDao().clearAll()
        }
        prefs.legacySamplesPurged = true
    }
}
