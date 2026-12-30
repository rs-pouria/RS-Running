package com.rsrunning.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rsrunning.app.data.ActivityEntity
import com.rsrunning.app.data.AppNotificationEntity
import com.rsrunning.app.data.DailyStepsEntity
import com.rsrunning.app.data.GearEntity
import com.rsrunning.app.data.LegacyCleanup
import com.rsrunning.app.data.PersonalRecordEntity
import com.rsrunning.app.data.SplitEntity
import com.rsrunning.app.data.TrackPointEntity
import com.rsrunning.app.data.UserSettings
import com.rsrunning.app.domain.Achievement
import com.rsrunning.app.domain.ActivityType
import com.rsrunning.app.domain.DashboardStats
import com.rsrunning.app.domain.IntervalPreset
import com.rsrunning.app.domain.LiveTrackingState
import com.rsrunning.app.domain.TrainingCoachEngine
import com.rsrunning.app.domain.TrainingLoadReport
import com.rsrunning.app.service.PedometerService
import com.rsrunning.app.service.ReminderReceiver
import com.rsrunning.app.service.TrackingForegroundService
import com.rsrunning.app.service.WeeklyBackupWorker
import com.rsrunning.app.tracking.DailyPedometerState
import com.rsrunning.app.tracking.MetricsCalculator
import com.rsrunning.app.tracking.PedometerStateHolder
import com.rsrunning.app.tracking.RouteSimplifier
import com.rsrunning.app.tracking.TrackingStateHolder
import com.rsrunning.app.util.BackupManager
import com.rsrunning.app.util.BackupRestoreSummary
import com.rsrunning.app.util.FormatUtils
import com.rsrunning.app.util.GpxExporter
import com.rsrunning.app.util.GpxImporter
import com.rsrunning.app.util.SummaryCardGenerator
import com.rsrunning.app.widget.WidgetRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as RsRunningApp
    private val db = app.database
    val prefs = app.preferences

    val settings: StateFlow<UserSettings> = prefs.settings
    val liveState: StateFlow<LiveTrackingState> = TrackingStateHolder.state
    val pedometerState: StateFlow<DailyPedometerState> = PedometerStateHolder.state

    private val _unfinishedWorkout = MutableStateFlow<ActivityEntity?>(null)
    val unfinishedWorkout: StateFlow<ActivityEntity?> = _unfinishedWorkout.asStateFlow()

    val recentDailySteps: StateFlow<List<DailyStepsEntity>> = db.dailyStepsDao().observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activities: StateFlow<List<ActivityEntity>> = db.activityDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val gear: StateFlow<List<GearEntity>> = db.gearDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val personalRecords: StateFlow<List<PersonalRecordEntity>> = db.personalRecordDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notifications: StateFlow<List<AppNotificationEntity>> = db.notificationDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unreadNotifications: StateFlow<Int> = db.notificationDao().observeUnreadCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val dashboardStats: StateFlow<DashboardStats> = combine(activities, settings, pedometerState) { list, s, ped ->
        val rawStats = MetricsCalculator.computeDashboardStats(
            activities = list,
            weeklyGoalKm = s.weeklyGoalKm,
            monthlyGoalKm = s.monthlyGoalKm,
            dailyStepsGoal = s.dailyStepsGoal
        )
        val stats = rawStats.copy(todaySteps = maxOf(rawStats.todaySteps, ped.steps))
        runCatching {
            prefs.saveWidgetSnapshot(
                weekDistanceMeters = stats.weekDistanceMeters,
                weekGoalMeters = stats.weekGoalMeters,
                streakDays = stats.streakDays,
                weekRuns = stats.weekRunsCount,
                todaySteps = stats.todaySteps
            )
            WidgetRenderer.updateAllWidgets(app)
        }
        stats
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardStats())

    val trainingLoad: StateFlow<TrainingLoadReport> = activities
        .map { TrainingCoachEngine.analyze(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TrainingLoadReport())

    val achievements: StateFlow<List<Achievement>> = combine(activities, dashboardStats) { list, stats ->
        MetricsCalculator.evaluateAchievements(list, stats)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { LegacyCleanup.purgeLegacySamplesIfNeeded(db, prefs) }
            runCatching {
                val pending = db.activityDao().getLatestInProgress()
                if (pending != null && TrackingStateHolder.state.value.status == com.rsrunning.app.domain.TrackingStatus.IDLE) {
                    _unfinishedWorkout.value = pending
                }
            }
            runCatching {
                val saved = db.dailyStepsDao().getByDate(PedometerService.currentDateKey())
                if (saved != null && PedometerStateHolder.state.value.steps == 0) {
                    PedometerStateHolder.update {
                        it.copy(
                            dateKey = saved.dateKey,
                            steps = saved.steps,
                            distanceMeters = saved.distanceMeters,
                            caloriesKcal = saved.caloriesKcal,
                            activeSeconds = saved.activeSeconds,
                            goalSteps = prefs.current.dailyStepsGoal,
                            sensorSource = saved.sensorSource
                        )
                    }
                }
            }
        }
    }

    fun updateSettings(transform: (UserSettings) -> UserSettings) {
        val prev = prefs.current
        prefs.update(transform)
        val s = prefs.current
        if (s.reminderEnabled) {
            ReminderReceiver.scheduleDaily(app, s.reminderHour, s.reminderMinute)
        } else {
            ReminderReceiver.cancel(app)
        }
        if (prev.pedometerEnabled && !s.pedometerEnabled) {
            PedometerService.sendAction(app, PedometerService.ACTION_STOP)
        } else if (!prev.pedometerEnabled && s.pedometerEnabled && s.onboardingDone) {
            PedometerService.start(app)
        }
        WidgetRenderer.updateAllWidgets(app)
    }

    fun startPedometer() = PedometerService.start(app)

    fun togglePedometerPause() {
        val paused = PedometerStateHolder.state.value.isPaused
        PedometerService.sendAction(
            app,
            if (paused) PedometerService.ACTION_RESUME else PedometerService.ACTION_PAUSE
        )
    }

    fun resetTodaySteps() {
        PedometerService.sendAction(app, PedometerService.ACTION_RESET_TODAY)
        viewModelScope.launch(Dispatchers.IO) {
            db.dailyStepsDao().deleteByDate(PedometerService.currentDateKey())
        }
        PedometerStateHolder.update {
            it.copy(steps = 0, distanceMeters = 0.0, caloriesKcal = 0.0, activeSeconds = 0, cadenceSpm = 0)
        }
    }

    fun startWorkout(type: ActivityType, indoorMode: Boolean = prefs.current.indoorSensorMode) {
        TrackingForegroundService.start(app, type, indoorMode, null)
    }

    fun startIntervalWorkout(preset: IntervalPreset) {
        TrackingForegroundService.start(app, preset.activityType, prefs.current.indoorSensorMode, preset.id)
    }

    fun importGpxUri(uri: android.net.Uri, onImported: (Long?) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val parsed = runCatching { GpxImporter.parseFromUri(app, uri, prefs.current.weightKg) }.getOrNull()
            if (parsed == null) {
                launch(Dispatchers.Main) { onImported(null) }
                return@launch
            }
            val id = db.activityDao().insert(parsed.activity)
            if (parsed.points.isNotEmpty()) {
                db.activityDao().insertTrackPoints(parsed.points.map { it.copy(activityId = id) })
            }
            launch(Dispatchers.Main) { onImported(id) }
        }
    }

    fun pauseWorkout() = TrackingForegroundService.sendAction(app, TrackingForegroundService.ACTION_PAUSE)
    fun resumeWorkout() = TrackingForegroundService.sendAction(app, TrackingForegroundService.ACTION_RESUME)
    fun triggerLap() = TrackingForegroundService.sendAction(app, TrackingForegroundService.ACTION_LAP)
    fun selectActivityType(type: ActivityType) = TrackingStateHolder.setActivityType(type)

    fun saveManualWorkout(
        title: String,
        type: ActivityType,
        distanceKm: Double,
        durationMinutes: Int,
        notes: String,
        onSaved: (Long) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val distM = (distanceKm * 1000.0).coerceAtLeast(10.0)
            val durMs = (durationMinutes.coerceAtLeast(1) * 60_000L)
            val avgPace = MetricsCalculator.paceSecPerKm(distM, durMs)
            val calories = MetricsCalculator.caloriesForDelta(
                type = type,
                weightKg = prefs.current.weightKg,
                distanceDeltaM = distM,
                elevationGainDeltaM = 0.0,
                durationDeltaSec = durMs / 1000.0
            )
            val now = System.currentTimeMillis()
            val id = db.activityDao().insert(
                ActivityEntity(
                    title = title.ifBlank { type.label(prefs.current.isFa) },
                    notes = notes,
                    type = type.id,
                    startTimeMs = now - durMs,
                    endTimeMs = now,
                    movingDurationMs = durMs,
                    elapsedDurationMs = durMs,
                    distanceMeters = distM,
                    avgPaceSecPerKm = avgPace,
                    bestPaceSecPerKm = avgPace,
                    avgSpeedMps = distM / (durMs / 1000.0),
                    caloriesKcal = calories,
                    elevationGainM = 0.0,
                    elevationLossM = 0.0,
                    steps = if (type == ActivityType.CYCLE) 0 else (distM / 0.78).toInt(),
                    avgCadenceSpm = 0,
                    strideLengthM = 0.0,
                    weatherTempC = 0,
                    effortRating = 3,
                    isSample = false,
                    routeJson = "[]"
                )
            )
            launch(Dispatchers.Main) { onSaved(id) }
        }
    }

    fun finishAndSaveWorkout(
        title: String,
        notes: String,
        shoeId: Long?,
        effortRating: Int,
        onSaved: (Long) -> Unit
    ) {
        val st = TrackingStateHolder.state.value
        val existingId = TrackingStateHolder.activeActivityId
        TrackingForegroundService.sendAction(app, TrackingForegroundService.ACTION_STOP)

        viewModelScope.launch(Dispatchers.IO) {
            // Give the service flush coroutine a brief moment to commit the final batch
            kotlinx.coroutines.delay(250L)

            val dist = st.distanceMeters.coerceAtLeast(0.0)
            val movMs = st.movingDurationMs.coerceAtLeast(1000L)
            val avgPace = MetricsCalculator.paceSecPerKm(dist, movMs)
            val avgSpeed = dist / (movMs / 1000.0)
            val bestPace = if (st.bestPaceSecPerKm > 0.0) st.bestPaceSecPerKm else avgPace

            val isLongest = checkAndUpdatePr("LONGEST_RUN", dist, existingId.takeIf { it > 0L }, higherIsBetter = true)
            val isClimb = checkAndUpdatePr("MOST_ELEVATION", st.elevationGainM, existingId.takeIf { it > 0L }, higherIsBetter = true)
            var isFast = false
            if (st.activityType == ActivityType.RUN || st.activityType == ActivityType.TRAIL) {
                if (dist >= 1000.0) isFast = checkAndUpdatePr("FASTEST_1K", bestPace, existingId.takeIf { it > 0L }, higherIsBetter = false) || isFast
                if (dist >= 5000.0) isFast = checkAndUpdatePr("FASTEST_5K", avgPace * 5.0, existingId.takeIf { it > 0L }, higherIsBetter = false) || isFast
                if (dist >= 10_000.0) isFast = checkAndUpdatePr("FASTEST_10K", avgPace * 10.0, existingId.takeIf { it > 0L }, higherIsBetter = false) || isFast
                if (dist >= 21_097.0) isFast = checkAndUpdatePr("FASTEST_HALF", avgPace * 21.097, existingId.takeIf { it > 0L }, higherIsBetter = false) || isFast
            }
            val isPr = isLongest || isClimb || isFast

            val finalEntity = ActivityEntity(
                id = if (existingId > 0L) existingId else 0L,
                title = title.ifBlank { st.activityType.label(prefs.current.isFa) },
                notes = notes,
                type = st.activityType.id,
                startTimeMs = st.startTimeMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
                endTimeMs = System.currentTimeMillis(),
                movingDurationMs = movMs,
                elapsedDurationMs = st.elapsedDurationMs.coerceAtLeast(movMs),
                distanceMeters = dist,
                avgPaceSecPerKm = avgPace,
                bestPaceSecPerKm = bestPace,
                avgSpeedMps = avgSpeed,
                caloriesKcal = st.caloriesKcal,
                elevationGainM = st.elevationGainM,
                elevationLossM = st.elevationLossM,
                steps = st.steps,
                avgCadenceSpm = st.cadenceSpm,
                strideLengthM = st.strideLengthM,
                weatherTempC = st.weatherTempC ?: 0,
                shoeId = shoeId,
                effortRating = effortRating,
                isPersonalRecord = isPr,
                isSample = false,
                routeJson = FormatUtils.encodeRoute(RouteSimplifier.simplify(st.routePoints, 3.5)),
                status = TrackingForegroundService.STATUS_COMPLETED
            )

            val activityId = if (existingId > 0L && db.activityDao().getById(existingId) != null) {
                db.activityDao().update(finalEntity)
                existingId
            } else {
                db.activityDao().insert(finalEntity.copy(id = 0L))
            }

            if (st.splits.isNotEmpty()) {
                db.activityDao().insertSplits(
                    st.splits.map {
                        SplitEntity(
                            activityId = activityId,
                            splitIndex = it.index,
                            distanceMeters = it.distanceM,
                            durationMs = it.durationMs,
                            paceSecPerKm = it.paceSecPerKm,
                            elevationDiffM = it.elevationDiffM,
                            avgCadenceSpm = it.avgCadenceSpm
                        )
                    }
                )
            }
            shoeId?.let { db.gearDao().addDistance(it, dist) }

            if (isPr) {
                db.notificationDao().insert(
                    AppNotificationEntity(
                        titleEn = "New Personal Record!",
                        titleFa = "رکورد شخصی جدید!",
                        bodyEn = "$title set a new local milestone (${FormatUtils.formatDistanceWithUnit(dist, prefs.current.unitSystem)}).",
                        bodyFa = "در تمرین «$title» رکورد شخصی جدید ثبت شد!",
                        timestampMs = System.currentTimeMillis(),
                        type = "PR"
                    )
                )
            }

            _unfinishedWorkout.value = null
            TrackingStateHolder.reset(st.activityType)
            launch(Dispatchers.Main) { onSaved(activityId) }
        }
    }

    fun resumeUnfinishedWorkout(activity: ActivityEntity) {
        _unfinishedWorkout.value = null
        TrackingForegroundService.start(
            context = app,
            type = ActivityType.fromId(activity.type),
            indoorMode = prefs.current.indoorSensorMode,
            resumeActivityId = activity.id
        )
    }

    fun saveUnfinishedWorkout(activity: ActivityEntity, onSaved: (Long) -> Unit) {
        _unfinishedWorkout.value = null
        viewModelScope.launch(Dispatchers.IO) {
            val pts = db.activityDao().getTrackPoints(activity.id)
            val route = pts.map {
                com.rsrunning.app.domain.RouteLatLon(
                    lat = it.lat,
                    lon = it.lon,
                    altM = it.altM,
                    paceSecPerKm = if (it.speedMps > 0.35f) 1000.0 / it.speedMps else 0.0,
                    timeOffsetSec = ((it.timestampMs - activity.startTimeMs) / 1000L).coerceAtLeast(0L)
                )
            }
            db.activityDao().update(
                activity.copy(
                    status = TrackingForegroundService.STATUS_COMPLETED,
                    routeJson = if (route.isNotEmpty()) FormatUtils.encodeRoute(RouteSimplifier.simplify(route, 3.5)) else activity.routeJson
                )
            )
            launch(Dispatchers.Main) { onSaved(activity.id) }
        }
    }

    fun discardUnfinishedWorkout(activity: ActivityEntity) {
        _unfinishedWorkout.value = null
        viewModelScope.launch(Dispatchers.IO) {
            db.activityDao().deleteById(activity.id)
        }
    }

    fun discardWorkout() {
        val existingId = TrackingStateHolder.activeActivityId
        TrackingForegroundService.sendAction(app, TrackingForegroundService.ACTION_STOP)
        TrackingStateHolder.reset()
        _unfinishedWorkout.value = null
        if (existingId > 0L) {
            viewModelScope.launch(Dispatchers.IO) {
                val row = db.activityDao().getById(existingId)
                if (row != null && row.status == TrackingForegroundService.STATUS_IN_PROGRESS) {
                    db.activityDao().deleteById(existingId)
                }
            }
        }
    }

    private suspend fun checkAndUpdatePr(
        category: String,
        value: Double,
        activityId: Long?,
        higherIsBetter: Boolean
    ): Boolean {
        if (value <= 0.0 || value.isNaN()) return false
        val existing = db.personalRecordDao().get(category)
        val beats = if (existing == null) true
        else if (higherIsBetter) value > existing.value
        else value < existing.value
        if (beats) {
            db.personalRecordDao().upsert(
                PersonalRecordEntity(category, value, activityId, System.currentTimeMillis())
            )
        }
        return beats
    }

    fun toggleLike(activity: ActivityEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val nextLiked = !activity.liked
            val nextCount = (activity.likesCount + if (nextLiked) 1 else -1).coerceAtLeast(0)
            db.activityDao().updateLike(activity.id, nextLiked, nextCount)
        }
    }

    fun updateActivityMeta(activity: ActivityEntity, title: String, notes: String) {
        viewModelScope.launch(Dispatchers.IO) {
            db.activityDao().update(activity.copy(title = title.ifBlank { activity.title }, notes = notes))
        }
    }

    fun deleteActivity(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            db.activityDao().deleteById(id)
        }
    }

    fun resetAllData() {
        viewModelScope.launch(Dispatchers.IO) {
            db.activityDao().getAll().forEach { db.activityDao().deleteById(it.id) }
            db.personalRecordDao().clearAll()
            db.notificationDao().clearAll()
            db.gearDao().getAll().forEach { db.gearDao().deleteById(it.id) }
            db.dailyStepsDao().clearAll()
            PedometerService.sendAction(app, PedometerService.ACTION_RESET_TODAY)
        }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch(Dispatchers.IO) {
            db.notificationDao().markAllRead()
        }
    }

    fun addGear(name: String, brand: String, maxKm: Double, type: String = "SHOES") {
        viewModelScope.launch(Dispatchers.IO) {
            db.gearDao().clearDefault(type)
            db.gearDao().insert(
                GearEntity(
                    name = name.trim(),
                    brand = brand.trim(),
                    type = type,
                    distanceMeters = 0.0,
                    maxDistanceMeters = (maxKm * 1000.0).coerceAtLeast(50_000.0),
                    isDefault = true
                )
            )
        }
    }

    fun deleteGear(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            db.gearDao().deleteById(id)
        }
    }

    suspend fun loadSplits(activityId: Long): List<SplitEntity> = db.activityDao().getSplits(activityId)
    suspend fun loadTrackPoints(activityId: Long): List<TrackPointEntity> = db.activityDao().getTrackPoints(activityId)

    fun exportGpx(activity: ActivityEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val pts = db.activityDao().getTrackPoints(activity.id)
            launch(Dispatchers.Main) {
                GpxExporter.shareGpx(app, activity, pts)
            }
        }
    }

    fun shareSummaryCard(activity: ActivityEntity) {
        SummaryCardGenerator.shareSummaryCard(
            context = app,
            activity = activity,
            userName = prefs.current.displayName(),
            unit = prefs.current.unitSystem,
            isFa = prefs.current.isFa
        )
    }

    fun exportAllJson() {
        viewModelScope.launch(Dispatchers.IO) {
            val json = BackupManager.exportToJsonString(db, prefs.current)
            val file = java.io.File(app.cacheDir, "rs_running_exports").apply { mkdirs() }
                .let { java.io.File(it, "RS-Running-Backup-v2.json") }
            file.writeText(json, Charsets.UTF_8)
            val uri = androidx.core.content.FileProvider.getUriForFile(
                app,
                "${app.packageName}.fileprovider",
                file
            )
            launch(Dispatchers.Main) {
                val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "application/json"
                    putExtra(android.content.Intent.EXTRA_STREAM, uri)
                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = android.content.Intent.createChooser(intent, "Backup RS Running JSON").apply {
                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { app.startActivity(chooser) }
            }
        }
    }

    fun exportBackupToUri(uri: android.net.Uri, onDone: (Boolean) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = BackupManager.writeBackupToUri(app, uri, db, prefs.current)
            launch(Dispatchers.Main) { onDone(ok) }
        }
    }

    fun restoreBackupFromUri(uri: android.net.Uri, onDone: (BackupRestoreSummary?) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val summary = BackupManager.restoreFromUri(app, uri, db, prefs, replaceExisting = false)
            launch(Dispatchers.Main) { onDone(summary) }
        }
    }

    fun setAutoBackupFolder(uri: android.net.Uri?) {
        if (uri != null) {
            runCatching {
                val flags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                app.contentResolver.takePersistableUriPermission(uri, flags)
            }
            prefs.autoBackupFolderUri = uri.toString()
            WeeklyBackupWorker.schedule(app)
        } else {
            prefs.autoBackupFolderUri = ""
            WeeklyBackupWorker.cancel(app)
        }
    }
}
