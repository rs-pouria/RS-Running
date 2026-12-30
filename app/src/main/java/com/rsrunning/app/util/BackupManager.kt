package com.rsrunning.app.util

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.rsrunning.app.data.ActivityEntity
import com.rsrunning.app.data.AppPreferences
import com.rsrunning.app.data.DailyStepsEntity
import com.rsrunning.app.data.GearEntity
import com.rsrunning.app.data.MapStyle
import com.rsrunning.app.data.PersonalRecordEntity
import com.rsrunning.app.data.RsRunningDatabase
import com.rsrunning.app.data.SplitEntity
import com.rsrunning.app.data.TrackPointEntity
import com.rsrunning.app.data.UserSettings
import com.rsrunning.app.domain.GlassTheme
import com.rsrunning.app.domain.GpsProfile
import com.rsrunning.app.domain.PerfMode
import com.rsrunning.app.domain.UnitSystem
import com.rsrunning.app.tracking.StepSensitivity
import org.json.JSONArray
import org.json.JSONObject

data class BackupRestoreSummary(
    val activitiesCount: Int,
    val trackPointsCount: Int,
    val splitsCount: Int,
    val gearCount: Int,
    val recordsCount: Int,
    val dailyStepsCount: Int,
    val settingsRestored: Boolean
)

/**
 * Versioned full local backup & transactional restore engine (JSON v2).
 *
 * Covers EVERY user table so zero local data is ever stranded on a phone:
 * activities, track_points, splits, gear, personal_records, daily_steps, and settings.
 * Also supports importing legacy v1 backups exported by older RS Running releases.
 */
object BackupManager {
    const val FORMAT_VERSION = 2

    suspend fun exportToJsonString(db: RsRunningDatabase, settings: UserSettings): String {
        val activities = db.activityDao().getAll()
        val points = db.activityDao().getAllTrackPoints()
        val splits = db.activityDao().getAllSplits()
        val gear = db.gearDao().getAll()
        val prs = db.personalRecordDao().getAll()
        val steps = db.dailyStepsDao().getAll()

        return buildBackupJson(
            activities = activities,
            trackPoints = points,
            splits = splits,
            gear = gear,
            personalRecords = prs,
            dailySteps = steps,
            settings = settings
        )
    }

    fun buildBackupJson(
        activities: List<ActivityEntity>,
        trackPoints: List<TrackPointEntity>,
        splits: List<SplitEntity>,
        gear: List<GearEntity>,
        personalRecords: List<PersonalRecordEntity>,
        dailySteps: List<DailyStepsEntity>,
        settings: UserSettings
    ): String {
        val root = JSONObject()
        root.put("app", "RS Running")
        root.put("backupFormatVersion", FORMAT_VERSION)
        root.put("exportedAtMs", System.currentTimeMillis())

        val sObj = JSONObject().apply {
            put("userName", settings.userName)
            put("weightKg", settings.weightKg.toDouble())
            put("heightCm", settings.heightCm)
            put("language", settings.language)
            put("unitSystem", settings.unitSystem.id)
            put("glassTheme", settings.glassTheme.id)
            put("mapStyle", settings.mapStyle.id)
            put("perfMode", settings.perfMode.id)
            put("gpsProfile", settings.gpsProfile.id)
            put("autoPauseEnabled", settings.autoPauseEnabled)
            put("audioCoachEnabled", settings.audioCoachEnabled)
            put("splitIntervalKm", settings.splitIntervalKm.toDouble())
            put("weeklyGoalKm", settings.weeklyGoalKm.toDouble())
            put("monthlyGoalKm", settings.monthlyGoalKm.toDouble())
            put("dailyStepsGoal", settings.dailyStepsGoal)
            put("stepSensitivity", settings.stepSensitivity.id)
            put("pedometerEnabled", settings.pedometerEnabled)
            put("pedometerNotifEnabled", settings.pedometerNotifEnabled)
            put("strideCalibrationFactor", settings.strideCalibrationFactor.toDouble())
            put("reminderEnabled", settings.reminderEnabled)
            put("reminderHour", settings.reminderHour)
            put("reminderMinute", settings.reminderMinute)
            put("indoorSensorMode", settings.indoorSensorMode)
            put("hapticSplits", settings.hapticSplits)
        }
        root.put("settings", sObj)

        val actArr = JSONArray()
        activities.forEach { a ->
            actArr.put(
                JSONObject().apply {
                    put("id", a.id)
                    put("title", a.title)
                    put("notes", a.notes)
                    put("type", a.type)
                    put("startTimeMs", a.startTimeMs)
                    put("endTimeMs", a.endTimeMs)
                    put("movingDurationMs", a.movingDurationMs)
                    put("elapsedDurationMs", a.elapsedDurationMs)
                    put("distanceMeters", a.distanceMeters)
                    put("avgPaceSecPerKm", a.avgPaceSecPerKm)
                    put("bestPaceSecPerKm", a.bestPaceSecPerKm)
                    put("avgSpeedMps", a.avgSpeedMps)
                    put("caloriesKcal", a.caloriesKcal)
                    put("elevationGainM", a.elevationGainM)
                    put("elevationLossM", a.elevationLossM)
                    put("steps", a.steps)
                    put("avgCadenceSpm", a.avgCadenceSpm)
                    put("strideLengthM", a.strideLengthM)
                    put("weatherTempC", a.weatherTempC)
                    put("shoeId", a.shoeId ?: JSONObject.NULL)
                    put("effortRating", a.effortRating)
                    put("liked", a.liked)
                    put("likesCount", a.likesCount)
                    put("isPersonalRecord", a.isPersonalRecord)
                    put("routeJson", a.routeJson)
                    put("status", a.status)
                    put("createdAtMs", a.createdAtMs)
                }
            )
        }
        root.put("activities", actArr)

        val ptArr = JSONArray()
        trackPoints.forEach { pt ->
            ptArr.put(
                JSONObject().apply {
                    put("activityId", pt.activityId)
                    put("lat", pt.lat)
                    put("lon", pt.lon)
                    put("altM", pt.altM)
                    put("timestampMs", pt.timestampMs)
                    put("accuracyM", pt.accuracyM.toDouble())
                    put("speedMps", pt.speedMps.toDouble())
                    put("cadenceSpm", pt.cadenceSpm)
                    put("isPausedSegment", pt.isPausedSegment)
                }
            )
        }
        root.put("trackPoints", ptArr)

        val spArr = JSONArray()
        splits.forEach { sp ->
            spArr.put(
                JSONObject().apply {
                    put("activityId", sp.activityId)
                    put("splitIndex", sp.splitIndex)
                    put("distanceMeters", sp.distanceMeters)
                    put("durationMs", sp.durationMs)
                    put("paceSecPerKm", sp.paceSecPerKm)
                    put("elevationDiffM", sp.elevationDiffM)
                    put("avgCadenceSpm", sp.avgCadenceSpm)
                }
            )
        }
        root.put("splits", spArr)

        val gArr = JSONArray()
        gear.forEach { g ->
            gArr.put(
                JSONObject().apply {
                    put("id", g.id)
                    put("name", g.name)
                    put("brand", g.brand)
                    put("type", g.type)
                    put("distanceMeters", g.distanceMeters)
                    put("maxDistanceMeters", g.maxDistanceMeters)
                    put("isDefault", g.isDefault)
                    put("retired", g.retired)
                    put("createdAtMs", g.createdAtMs)
                }
            )
        }
        root.put("gear", gArr)

        val prArr = JSONArray()
        personalRecords.forEach { pr ->
            prArr.put(
                JSONObject().apply {
                    put("category", pr.category)
                    put("value", pr.value)
                    put("activityId", pr.activityId ?: JSONObject.NULL)
                    put("achievedAtMs", pr.achievedAtMs)
                }
            )
        }
        root.put("personalRecords", prArr)

        val stArr = JSONArray()
        dailySteps.forEach { ds ->
            stArr.put(
                JSONObject().apply {
                    put("dateKey", ds.dateKey)
                    put("steps", ds.steps)
                    put("distanceMeters", ds.distanceMeters)
                    put("caloriesKcal", ds.caloriesKcal)
                    put("activeSeconds", ds.activeSeconds)
                    put("goalSteps", ds.goalSteps)
                    put("sensorSource", ds.sensorSource)
                    put("updatedAtMs", ds.updatedAtMs)
                }
            )
        }
        root.put("dailySteps", stArr)

        return root.toString(2)
    }

    suspend fun writeBackupToUri(context: Context, uri: Uri, db: RsRunningDatabase, settings: UserSettings): Boolean {
        return runCatching {
            val json = exportToJsonString(db, settings)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Cannot open output stream for $uri")
            true
        }.getOrDefault(false)
    }

    suspend fun restoreFromUri(
        context: Context,
        uri: Uri,
        db: RsRunningDatabase,
        prefs: AppPreferences,
        replaceExisting: Boolean = false
    ): BackupRestoreSummary? {
        val raw = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        }.getOrNull() ?: return null
        return restoreFromJsonString(raw, db, prefs, replaceExisting)
    }

    suspend fun restoreFromJsonString(
        rawJson: String,
        db: RsRunningDatabase,
        prefs: AppPreferences,
        replaceExisting: Boolean = false
    ): BackupRestoreSummary? {
        val parsed = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null
        if (parsed.optString("app") != "RS Running") return null
        val actArr = parsed.optJSONArray("activities") ?: JSONArray()
        val ptArr = parsed.optJSONArray("trackPoints") ?: JSONArray()
        val spArr = parsed.optJSONArray("splits") ?: JSONArray()
        val gArr = parsed.optJSONArray("gear") ?: JSONArray()
        val prArr = parsed.optJSONArray("personalRecords") ?: JSONArray()
        val dsArr = parsed.optJSONArray("dailySteps") ?: JSONArray()
        val sObj = parsed.optJSONObject("settings")

        var summary = BackupRestoreSummary(0, 0, 0, 0, 0, 0, false)
        db.withTransaction {
            if (replaceExisting) {
                db.activityDao().clearAll()
                db.gearDao().clearAll()
                db.personalRecordDao().clearAll()
                db.dailyStepsDao().clearAll()
            }
            val gearMap = restoreGear(db, gArr)
            val (actMap, actCount) = restoreActivities(db, actArr, gearMap, replaceExisting)
            val ptsCount = restoreTrackPoints(db, ptArr, actMap)
            val spCount = restoreSplits(db, spArr, actMap)
            val prCount = restoreRecords(db, prArr, actMap)
            val dsCount = restoreDailySteps(db, dsArr, replaceExisting)
            summary = BackupRestoreSummary(actCount, ptsCount, spCount, gearMap.size, prCount, dsCount, sObj != null)
        }
        if (sObj != null) restoreSettings(prefs, sObj)
        return summary
    }

    private suspend fun restoreGear(db: RsRunningDatabase, arr: JSONArray): Map<Long, Long> {
        val map = mutableMapOf<Long, Long>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val oldId = obj.optLong("id", 0L)
            val entity = GearEntity(
                name = obj.optString("name", "Shoes"),
                brand = obj.optString("brand", "RS"),
                type = obj.optString("type", "SHOES"),
                distanceMeters = obj.optDouble("distanceMeters", 0.0),
                maxDistanceMeters = obj.optDouble("maxDistanceMeters", 600_000.0),
                isDefault = obj.optBoolean("isDefault", false),
                retired = obj.optBoolean("retired", false),
                createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis())
            )
            val newId = db.gearDao().insert(entity)
            if (oldId > 0L) map[oldId] = newId
        }
        return map
    }

    private suspend fun restoreActivities(
        db: RsRunningDatabase,
        arr: JSONArray,
        gearIdMap: Map<Long, Long>,
        replaceExisting: Boolean
    ): Pair<Map<Long, Long>, Int> {
        val existingKeys = db.activityDao().getAllIncludingInProgress()
            .map { "${it.startTimeMs}:${it.distanceMeters.toLong()}" }
            .toMutableSet()
        val idMap = mutableMapOf<Long, Long>()
        var count = 0
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i)
            val startMs = obj?.optLong("startTimeMs", 0L) ?: 0L
            val distM = obj?.optDouble("distanceMeters", 0.0) ?: 0.0
            val dedupKey = "$startMs:${distM.toLong()}"
            val shouldInsert = obj != null && startMs > 0L && (replaceExisting || !existingKeys.contains(dedupKey))
            if (shouldInsert && obj != null) {
                val oldId = obj.optLong("id", 0L)
                val oldShoe = if (obj.isNull("shoeId")) null else obj.optLong("shoeId", 0L).takeIf { it > 0L }
                val newId = db.activityDao().insert(parseActivityEntity(obj, startMs, distM, oldShoe?.let { gearIdMap[it] }))
                if (oldId > 0L) idMap[oldId] = newId
                existingKeys.add(dedupKey)
                count++
            }
        }
        return idMap to count
    }

    private fun parseActivityEntity(obj: JSONObject, startMs: Long, distM: Double, shoeId: Long?) = ActivityEntity(
        title = obj.optString("title", "Workout"),
        notes = obj.optString("notes", ""),
        type = obj.optString("type", "RUN"),
        startTimeMs = startMs,
        endTimeMs = obj.optLong("endTimeMs", startMs),
        movingDurationMs = obj.optLong("movingDurationMs", 0L),
        elapsedDurationMs = obj.optLong("elapsedDurationMs", 0L),
        distanceMeters = distM,
        avgPaceSecPerKm = obj.optDouble("avgPaceSecPerKm", 0.0),
        bestPaceSecPerKm = obj.optDouble("bestPaceSecPerKm", 0.0),
        avgSpeedMps = obj.optDouble("avgSpeedMps", 0.0),
        caloriesKcal = obj.optDouble("caloriesKcal", 0.0),
        elevationGainM = obj.optDouble("elevationGainM", 0.0),
        elevationLossM = obj.optDouble("elevationLossM", 0.0),
        steps = obj.optInt("steps", 0),
        avgCadenceSpm = obj.optInt("avgCadenceSpm", 0),
        strideLengthM = obj.optDouble("strideLengthM", 0.0),
        weatherTempC = obj.optInt("weatherTempC", 0),
        shoeId = shoeId,
        effortRating = obj.optInt("effortRating", 3).coerceIn(1, 5),
        liked = obj.optBoolean("liked", false),
        likesCount = obj.optInt("likesCount", 0),
        isPersonalRecord = obj.optBoolean("isPersonalRecord", false),
        isSample = false,
        routeJson = obj.optString("routeJson", "[]"),
        status = obj.optString("status", "COMPLETED").ifBlank { "COMPLETED" },
        createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis())
    )

    private suspend fun restoreTrackPoints(db: RsRunningDatabase, arr: JSONArray, actMap: Map<Long, Long>): Int {
        val list = buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val newActId = actMap[obj.optLong("activityId", 0L)]
                if (newActId != null) {
                    add(
                        TrackPointEntity(
                            activityId = newActId,
                            lat = obj.optDouble("lat", 0.0),
                            lon = obj.optDouble("lon", 0.0),
                            altM = obj.optDouble("altM", 0.0),
                            timestampMs = obj.optLong("timestampMs", 0L),
                            accuracyM = obj.optDouble("accuracyM", 0.0).toFloat(),
                            speedMps = obj.optDouble("speedMps", 0.0).toFloat(),
                            cadenceSpm = obj.optInt("cadenceSpm", 0),
                            isPausedSegment = obj.optBoolean("isPausedSegment", false)
                        )
                    )
                }
            }
        }
        if (list.isNotEmpty()) db.activityDao().insertTrackPoints(list)
        return list.size
    }

    private suspend fun restoreSplits(db: RsRunningDatabase, arr: JSONArray, actMap: Map<Long, Long>): Int {
        val list = buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val newActId = actMap[obj.optLong("activityId", 0L)]
                if (newActId != null) {
                    add(
                        SplitEntity(
                            activityId = newActId,
                            splitIndex = obj.optInt("splitIndex", i + 1),
                            distanceMeters = obj.optDouble("distanceMeters", 0.0),
                            durationMs = obj.optLong("durationMs", 0L),
                            paceSecPerKm = obj.optDouble("paceSecPerKm", 0.0),
                            elevationDiffM = obj.optDouble("elevationDiffM", 0.0),
                            avgCadenceSpm = obj.optInt("avgCadenceSpm", 0)
                        )
                    )
                }
            }
        }
        if (list.isNotEmpty()) db.activityDao().insertSplits(list)
        return list.size
    }

    private suspend fun restoreRecords(db: RsRunningDatabase, arr: JSONArray, actMap: Map<Long, Long>): Int {
        var count = 0
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i)
            val cat = obj?.optString("category", "").orEmpty()
            if (obj != null && cat.isNotBlank()) {
                val oldActId = if (obj.isNull("activityId")) null else obj.optLong("activityId", 0L).takeIf { it > 0L }
                db.personalRecordDao().upsert(
                    PersonalRecordEntity(
                        category = cat,
                        value = obj.optDouble("value", 0.0),
                        activityId = oldActId?.let { actMap[it] },
                        achievedAtMs = obj.optLong("achievedAtMs", System.currentTimeMillis())
                    )
                )
                count++
            }
        }
        return count
    }

    private suspend fun restoreDailySteps(db: RsRunningDatabase, arr: JSONArray, replaceExisting: Boolean): Int {
        var count = 0
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i)
            val dateKey = obj?.optString("dateKey", "").orEmpty()
            if (obj != null && dateKey.isNotBlank()) {
                val incomingSteps = obj.optInt("steps", 0)
                val existing = db.dailyStepsDao().getByDate(dateKey)
                if (replaceExisting || existing == null || incomingSteps >= existing.steps) {
                    db.dailyStepsDao().upsert(
                        DailyStepsEntity(
                            dateKey = dateKey,
                            steps = incomingSteps,
                            distanceMeters = obj.optDouble("distanceMeters", 0.0),
                            caloriesKcal = obj.optDouble("caloriesKcal", 0.0),
                            activeSeconds = obj.optInt("activeSeconds", 0),
                            goalSteps = obj.optInt("goalSteps", 8000),
                            sensorSource = obj.optString("sensorSource", "IMU"),
                            updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis())
                        )
                    )
                    count++
                }
            }
        }
        return count
    }

    private fun restoreSettings(prefs: AppPreferences, sObj: JSONObject) {
        prefs.update { cur ->
            val stride = sObj.optDouble("strideCalibrationFactor", cur.strideCalibrationFactor.toDouble())
                .toFloat()
                .coerceIn(0.75f, 1.35f)
            cur.copy(
                userName = sObj.optString("userName", cur.userName),
                weightKg = sObj.optDouble("weightKg", cur.weightKg.toDouble()).toFloat().coerceIn(30f, 220f),
                heightCm = sObj.optInt("heightCm", cur.heightCm).coerceIn(120, 230),
                language = sObj.optString("language", cur.language).takeIf { it == "fa" || it == "en" } ?: cur.language,
                unitSystem = UnitSystem.fromId(sObj.optString("unitSystem", cur.unitSystem.id)),
                glassTheme = GlassTheme.fromId(sObj.optString("glassTheme", cur.glassTheme.id)),
                mapStyle = MapStyle.fromId(sObj.optString("mapStyle", cur.mapStyle.id)),
                perfMode = PerfMode.fromId(sObj.optString("perfMode", cur.perfMode.id)),
                gpsProfile = GpsProfile.fromId(sObj.optString("gpsProfile", cur.gpsProfile.id)),
                autoPauseEnabled = sObj.optBoolean("autoPauseEnabled", cur.autoPauseEnabled),
                audioCoachEnabled = sObj.optBoolean("audioCoachEnabled", cur.audioCoachEnabled),
                splitIntervalKm = sObj.optDouble("splitIntervalKm", cur.splitIntervalKm.toDouble()).toFloat().coerceIn(0.25f, 10f),
                weeklyGoalKm = sObj.optDouble("weeklyGoalKm", cur.weeklyGoalKm.toDouble()).toFloat().coerceIn(3f, 400f),
                monthlyGoalKm = sObj.optDouble("monthlyGoalKm", cur.monthlyGoalKm.toDouble()).toFloat().coerceIn(10f, 1500f),
                dailyStepsGoal = sObj.optInt("dailyStepsGoal", cur.dailyStepsGoal).coerceIn(1000, 50_000),
                stepSensitivity = StepSensitivity.fromId(sObj.optString("stepSensitivity", cur.stepSensitivity.id)),
                pedometerEnabled = sObj.optBoolean("pedometerEnabled", cur.pedometerEnabled),
                pedometerNotifEnabled = sObj.optBoolean("pedometerNotifEnabled", cur.pedometerNotifEnabled),
                strideCalibrationFactor = stride,
                reminderEnabled = sObj.optBoolean("reminderEnabled", cur.reminderEnabled),
                reminderHour = sObj.optInt("reminderHour", cur.reminderHour).coerceIn(0, 23),
                reminderMinute = sObj.optInt("reminderMinute", cur.reminderMinute).coerceIn(0, 59),
                indoorSensorMode = sObj.optBoolean("indoorSensorMode", cur.indoorSensorMode),
                hapticSplits = sObj.optBoolean("hapticSplits", cur.hapticSplits),
                onboardingDone = true
            )
        }
    }
}
