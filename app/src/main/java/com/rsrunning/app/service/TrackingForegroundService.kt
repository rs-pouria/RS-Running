package com.rsrunning.app.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.GnssStatus
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import com.rsrunning.app.MainActivity
import com.rsrunning.app.R
import com.rsrunning.app.data.ActivityEntity
import com.rsrunning.app.data.AppPreferences
import com.rsrunning.app.data.RsRunningDatabase
import com.rsrunning.app.data.TrackPointEntity
import com.rsrunning.app.domain.ActivityType
import com.rsrunning.app.domain.IntervalPhaseType
import com.rsrunning.app.domain.IntervalPreset
import com.rsrunning.app.domain.LiveSplit
import com.rsrunning.app.domain.RouteLatLon
import com.rsrunning.app.domain.TrackingStatus
import com.rsrunning.app.domain.TrainingCoachEngine
import com.rsrunning.app.tracking.ElevationSmoother
import com.rsrunning.app.tracking.KalmanLocationFilter
import com.rsrunning.app.tracking.MetricsCalculator
import com.rsrunning.app.tracking.RouteSimplifier
import com.rsrunning.app.tracking.SensorFusionManager
import com.rsrunning.app.tracking.TrackingStateHolder
import com.rsrunning.app.util.ChimePlayer
import com.rsrunning.app.util.FormatUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale

class TrackingForegroundService : LifecycleService(), LocationListener, TextToSpeech.OnInitListener {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val pointsMutex = Mutex()
    private val pendingPoints = ArrayList<TrackPointEntity>(64)

    private lateinit var prefs: AppPreferences
    private lateinit var db: RsRunningDatabase
    private lateinit var locationManager: LocationManager
    private lateinit var sensorFusion: SensorFusionManager
    private val kalman = KalmanLocationFilter()
    private val elevation = ElevationSmoother()
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var wakeLock: PowerManager.WakeLock? = null

    private var timerJob: Job? = null
    private var gnssCallback: GnssStatus.Callback? = null

    private var activeActivityId = 0L
    private var startEpochMs = 0L
    private var lastTickMs = 0L
    private var lastMovementTimeMs = 0L
    private var lastFlushMs = 0L
    private var lastRoutePublishMs = 0L
    private var movingMs = 0L
    private var elapsedMs = 0L
    private var totalDistanceM = 0.0
    private var totalCalories = 0.0
    private var totalSteps = 0
    private var latestCadence = 0
    private var lastSplitDistanceM = 0.0
    private var lastSplitDurationMs = 0L
    private var lastSplitElevationM = 0.0
    private var bestPaceSec = Double.MAX_VALUE
    private var lastHeading = 0f
    private var lastBaroAltM: Double? = null
    @Volatile private var imuMotionScale = 1.0f
    @Volatile private var imuStationary = false
    private val rollingSpeeds = ArrayDeque<Pair<Long, Double>>()
    private val splits = mutableListOf<LiveSplit>()
    private val routePoints = mutableListOf<RouteLatLon>()
    private var publishedRoute: List<RouteLatLon> = emptyList()
    private var currentType = ActivityType.RUN
    private var indoorMode = false
    private var autoPauseStreak = 0

    // Guided interval workout state (RunnerUp-inspired)
    private var activePreset: IntervalPreset? = null
    private var intervalStepIdx = 0
    private var intervalRemainingSec = 0

    override fun onCreate() {
        super.onCreate()
        prefs = AppPreferences(this)
        db = RsRunningDatabase.getInstance(this)
        locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        runCatching { NotificationChannels.createAll(this) }
        runCatching { tts = TextToSpeech(this, this) }
        sensorFusion = SensorFusionManager(
            context = this,
            onStepDelta = { delta, cadence ->
                if (TrackingStateHolder.state.value.status == TrackingStatus.TRACKING) {
                    totalSteps += delta
                    if (cadence > 0) latestCadence = cadence
                    if (delta > 0 && indoorMode) {
                        val stride = prefs.current.calibratedStrideMeters(isRunning = currentType == ActivityType.RUN)
                        val distDelta = delta * stride
                        totalDistanceM += distDelta
                        lastMovementTimeMs = System.currentTimeMillis()
                        totalCalories += MetricsCalculator.caloriesForDelta(
                            type = currentType,
                            weightKg = prefs.current.weightKg,
                            distanceDeltaM = distDelta,
                            elevationGainDeltaM = 0.0,
                            durationDeltaSec = 0.5
                        )
                        checkAutoSplit()
                    }
                }
            },
            onBaroAltitude = { alt -> lastBaroAltM = alt },
            onImuMotion = { scale, stationary ->
                imuMotionScale = scale
                imuStationary = stationary
            }
        )
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) return
        val wantFa = prefs.current.isFa
        val targetLocale = if (wantFa) Locale("fa", "IR") else Locale.US
        val res = tts?.setLanguage(targetLocale)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            if (wantFa && !prefs.missingFaTtsNotified) {
                prefs.missingFaTtsNotified = true
                postMissingFaTtsNotification()
            }
            tts?.language = Locale.US
        }
        ttsReady = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (intent == null) {
            // START_STICKY restart after OS killed the process -> restore IN_PROGRESS session from Room!
            restoreInProgressSession()
            return START_STICKY
        }
        when (intent.action) {
            ACTION_START -> {
                val typeId = intent.getStringExtra(EXTRA_ACTIVITY_TYPE) ?: ActivityType.RUN.id
                val indoor = intent.getBooleanExtra(EXTRA_INDOOR_MODE, prefs.current.indoorSensorMode)
                val presetId = intent.getStringExtra(EXTRA_INTERVAL_PRESET_ID)
                val resumeId = intent.getLongExtra(EXTRA_RESUME_ACTIVITY_ID, 0L)
                if (resumeId > 0L) {
                    restoreInProgressSession(explicitId = resumeId)
                } else {
                    startTracking(ActivityType.fromId(typeId), indoor, TrainingCoachEngine.presetById(presetId))
                }
            }
            ACTION_PAUSE -> pauseTracking(isAuto = false)
            ACTION_RESUME -> resumeTracking()
            ACTION_LAP -> triggerManualLap()
            ACTION_STOP -> stopTrackingService()
        }
        return START_STICKY
    }

    private fun startTracking(type: ActivityType, isIndoor: Boolean, preset: IntervalPreset?) {
        currentType = type
        indoorMode = isIndoor
        activePreset = preset
        intervalStepIdx = 0
        intervalRemainingSec = preset?.steps?.firstOrNull()?.durationSec ?: 0

        if (!promoteToForegroundSafely()) return

        kalman.reset()
        elevation.reset()
        rollingSpeeds.clear()
        splits.clear()
        routePoints.clear()
        publishedRoute = emptyList()
        ioScope.launch { pointsMutex.withLock { pendingPoints.clear() } }

        startEpochMs = System.currentTimeMillis()
        lastTickMs = startEpochMs
        lastMovementTimeMs = 0L
        lastFlushMs = startEpochMs
        lastRoutePublishMs = 0L
        movingMs = 0L
        elapsedMs = 0L
        totalDistanceM = 0.0
        totalCalories = 0.0
        totalSteps = 0
        latestCadence = 0
        lastSplitDistanceM = 0.0
        lastSplitDurationMs = 0L
        lastSplitElevationM = 0.0
        bestPaceSec = Double.MAX_VALUE
        autoPauseStreak = 0
        activeActivityId = 0L

        // Immediately create IN_PROGRESS row in Room so kill/crash can NEVER wipe this run
        ioScope.launch {
            val rowId = db.activityDao().insert(
                ActivityEntity(
                    title = currentType.label(prefs.current.isFa),
                    type = currentType.id,
                    startTimeMs = startEpochMs,
                    endTimeMs = startEpochMs,
                    movingDurationMs = 0L,
                    elapsedDurationMs = 0L,
                    distanceMeters = 0.0,
                    avgPaceSecPerKm = 0.0,
                    bestPaceSecPerKm = 0.0,
                    avgSpeedMps = 0.0,
                    caloriesKcal = 0.0,
                    elevationGainM = 0.0,
                    elevationLossM = 0.0,
                    steps = 0,
                    avgCadenceSpm = 0,
                    strideLengthM = 0.0,
                    status = STATUS_IN_PROGRESS
                )
            )
            activeActivityId = rowId
            TrackingStateHolder.activeActivityId = rowId
        }

        val lastKnown = if (!indoorMode) readLastKnownLocation() else null
        val firstStep = preset?.steps?.firstOrNull()
        TrackingStateHolder.update {
            it.copy(
                status = TrackingStatus.TRACKING,
                activityType = currentType,
                isIndoorMode = indoorMode,
                hasGpsFix = lastKnown != null,
                startTimeMs = startEpochMs,
                movingDurationMs = 0L,
                elapsedDurationMs = 0L,
                distanceMeters = 0.0,
                currentPaceSecPerKm = 0.0,
                avgPaceSecPerKm = 0.0,
                bestPaceSecPerKm = 0.0,
                currentSpeedMps = 0.0,
                caloriesKcal = 0.0,
                elevationGainM = 0.0,
                elevationLossM = 0.0,
                steps = 0,
                cadenceSpm = 0,
                currentLat = lastKnown?.latitude ?: it.currentLat,
                currentLon = lastKnown?.longitude ?: it.currentLon,
                routePoints = emptyList(),
                splits = emptyList(),
                gpsConfidencePct = 0,
                rejectedSpikes = 0,
                activeIntervalPresetId = preset?.id,
                intervalStepIndex = 0,
                intervalTotalSteps = preset?.steps?.size ?: 0,
                intervalRemainingSec = intervalRemainingSec,
                intervalLabelEn = firstStep?.labelEn ?: "",
                intervalLabelFa = firstStep?.labelFa ?: "",
                intervalPhaseType = firstStep?.type
            )
        }

        acquireWakeLock()
        sensorFusion.start()
        if (!indoorMode) {
            startSingleLocationSource()
            startGnssMonitor()
        }
        startTicker()

        val startMsg = if (preset != null) {
            if (prefs.current.isFa) "${preset.titleFa} شروع شد. ${firstStep?.labelFa ?: ""}"
            else "${preset.titleEn} started. ${firstStep?.labelEn ?: ""}!"
        } else {
            if (prefs.current.isFa) "تمرین شروع شد. موفق باشید!"
            else "${currentType.labelEn} started. Let's go!"
        }
        speak(startMsg)
    }

    private fun restoreInProgressSession(explicitId: Long = 0L) {
        ioScope.launch {
            val entity = if (explicitId > 0L) db.activityDao().getById(explicitId)
            else db.activityDao().getLatestInProgress()
            if (entity == null || entity.status != STATUS_IN_PROGRESS) {
                stopSelf()
                return@launch
            }
            val savedPts = db.activityDao().getTrackPoints(entity.id)
            serviceScope.launch {
                activeActivityId = entity.id
                TrackingStateHolder.activeActivityId = entity.id
                currentType = ActivityType.fromId(entity.type)
                indoorMode = prefs.current.indoorSensorMode && savedPts.isEmpty()
                if (!promoteToForegroundSafely()) return@launch

                startEpochMs = entity.startTimeMs
                lastTickMs = System.currentTimeMillis()
                lastFlushMs = lastTickMs
                movingMs = entity.movingDurationMs
                elapsedMs = (lastTickMs - startEpochMs).coerceAtLeast(entity.elapsedDurationMs)
                totalDistanceM = entity.distanceMeters
                totalCalories = entity.caloriesKcal
                totalSteps = entity.steps
                latestCadence = entity.avgCadenceSpm
                bestPaceSec = if (entity.bestPaceSecPerKm > 0.0) entity.bestPaceSecPerKm else Double.MAX_VALUE

                routePoints.clear()
                savedPts.forEach { pt ->
                    routePoints.add(
                        RouteLatLon(
                            lat = pt.lat,
                            lon = pt.lon,
                            altM = pt.altM,
                            paceSecPerKm = if (pt.speedMps > 0.35f) 1000.0 / pt.speedMps else 0.0,
                            timeOffsetSec = ((pt.timestampMs - startEpochMs) / 1000L).coerceAtLeast(0L)
                        )
                    )
                }
                publishedRoute = routePoints.toList()
                lastSplitDistanceM = totalDistanceM
                lastSplitDurationMs = movingMs

                acquireWakeLock()
                sensorFusion.start()
                if (!indoorMode) {
                    startSingleLocationSource()
                    startGnssMonitor()
                }
                TrackingStateHolder.update {
                    it.copy(
                        status = TrackingStatus.TRACKING,
                        activityType = currentType,
                        isIndoorMode = indoorMode,
                        startTimeMs = startEpochMs,
                        movingDurationMs = movingMs,
                        elapsedDurationMs = elapsedMs,
                        distanceMeters = totalDistanceM,
                        caloriesKcal = totalCalories,
                        elevationGainM = entity.elevationGainM,
                        elevationLossM = entity.elevationLossM,
                        steps = totalSteps,
                        cadenceSpm = latestCadence,
                        routePoints = publishedRoute,
                        currentLat = savedPts.lastOrNull()?.lat,
                        currentLon = savedPts.lastOrNull()?.lon,
                        hasGpsFix = savedPts.isNotEmpty()
                    )
                }
                startTicker()
            }
        }
    }

    private fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun hasActivityPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

    private fun promoteToForegroundSafely(): Boolean {
        if (!indoorMode && !hasLocationPermission()) {
            postPermissionMissingNotification(isLocation = true)
            stopSelf()
            return false
        }
        if (indoorMode && !hasActivityPermission()) {
            postPermissionMissingNotification(isLocation = false)
            stopSelf()
            return false
        }
        val notif = buildTrackingNotification()
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val fgsType = if (indoorMode) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
                    } else 0
                } else {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                }
                ServiceCompat.startForeground(this, NOTIF_ID_TRACKING, notif, fgsType)
            } else {
                startForeground(NOTIF_ID_TRACKING, notif)
            }
            true
        }.getOrElse {
            postPermissionMissingNotification(isLocation = !indoorMode)
            stopSelf()
            false
        }
    }

    @SuppressLint("MissingPermission")
    private fun readLastKnownLocation(): Location? = runCatching {
        val gps = runCatching { locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER) }.getOrNull()
        if (gps != null) gps
        else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { locationManager.getLastKnownLocation(LocationManager.FUSED_PROVIDER) }.getOrNull()
        } else null
    }.getOrNull()

    /**
     * Uses ONE authoritative location source per session to avoid interleaved timestamps
     * and low-quality network fixes corrupting distance:
     * GPS_PROVIDER by default; falls back to FUSED_PROVIDER only when GPS is unavailable.
     * NETWORK_PROVIDER is NEVER fed into distance calculations.
     */
    @SuppressLint("MissingPermission")
    private fun startSingleLocationSource() {
        val profile = prefs.current.gpsProfile
        runCatching {
            when {
                locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) -> {
                    locationManager.requestLocationUpdates(
                        LocationManager.GPS_PROVIDER,
                        profile.intervalMs,
                        profile.minDistanceM,
                        this,
                        Looper.getMainLooper()
                    )
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    locationManager.isProviderEnabled(LocationManager.FUSED_PROVIDER) -> {
                    locationManager.requestLocationUpdates(
                        LocationManager.FUSED_PROVIDER,
                        profile.intervalMs,
                        profile.minDistanceM,
                        this,
                        Looper.getMainLooper()
                    )
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startGnssMonitor() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return
        runCatching {
            val cb = object : GnssStatus.Callback() {
                override fun onSatelliteStatusChanged(status: GnssStatus) {
                    var used = 0
                    val visible = status.satelliteCount
                    for (i in 0 until visible) {
                        if (status.usedInFix(i)) used++
                    }
                    TrackingStateHolder.update {
                        it.copy(satellitesUsed = used, satellitesVisible = visible)
                    }
                }
            }
            gnssCallback = cb
            locationManager.registerGnssStatusCallback(cb, android.os.Handler(Looper.getMainLooper()))
        }
    }

    private fun startTicker() {
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            while (isActive) {
                delay(1000L)
                val now = System.currentTimeMillis()
                val dt = (now - lastTickMs).coerceAtLeast(0L)
                lastTickMs = now

                val status = TrackingStateHolder.state.value.status
                elapsedMs += dt
                if (status == TrackingStatus.TRACKING) {
                    val curSpeed = TrackingStateHolder.state.value.currentSpeedMps
                    val recentlyMoved = lastMovementTimeMs > 0L && (now - lastMovementTimeMs) <= 3500L
                    val isMoving = if (indoorMode) recentlyMoved else (curSpeed >= currentType.minMoveSpeedMps || recentlyMoved)
                    if (isMoving) {
                        movingMs += dt
                    }
                    tickIntervalPhase()

                    val secSinceMove = if (lastMovementTimeMs > 0L) (now - lastMovementTimeMs) / 1000L else 0L
                    if (!indoorMode && prefs.current.autoPauseEnabled && secSinceMove >= 10L && totalDistanceM > 35.0) {
                        autoPauseStreak++
                        if (autoPauseStreak >= 2) {
                            pauseTracking(isAuto = true)
                        }
                    }
                }

                // Flush buffered track points & activity checkpoint to Room every 10 seconds
                if (now - lastFlushMs >= FLUSH_INTERVAL_MS) {
                    lastFlushMs = now
                    flushToDatabase()
                }

                val publishRouteNow = (now - lastRoutePublishMs) >= ROUTE_PUBLISH_INTERVAL_MS || routePoints.size <= 5
                publishLiveState(
                    currentSpeed = TrackingStateHolder.state.value.currentSpeedMps,
                    includeRoute = publishRouteNow
                )
                updateNotification()
            }
        }
    }

    private fun flushToDatabase() {
        val actId = activeActivityId
        if (actId <= 0L) return
        val distSnap = totalDistanceM
        val movSnap = movingMs
        val elapSnap = elapsedMs
        val calSnap = totalCalories
        val gainSnap = elevation.totalGainM
        val lossSnap = elevation.totalLossM
        val stepsSnap = totalSteps
        val cadSnap = latestCadence
        val bestSnap = if (bestPaceSec == Double.MAX_VALUE) 0.0 else bestPaceSec
        val routeSnap = if (routePoints.isNotEmpty()) {
            FormatUtils.encodeRoute(RouteSimplifier.simplify(routePoints, 4.0))
        } else "[]"

        ioScope.launch {
            val batch = pointsMutex.withLock {
                if (pendingPoints.isEmpty()) emptyList()
                else {
                    val copy = pendingPoints.map { it.copy(activityId = actId) }
                    pendingPoints.clear()
                    copy
                }
            }
            if (batch.isNotEmpty()) {
                runCatching { db.activityDao().insertTrackPoints(batch) }
            }
            runCatching {
                val existing = db.activityDao().getById(actId)
                if (existing != null && existing.status == STATUS_IN_PROGRESS) {
                    val avgPace = MetricsCalculator.paceSecPerKm(distSnap, movSnap)
                    val avgSpeed = if (movSnap > 0L) distSnap / (movSnap / 1000.0) else 0.0
                    db.activityDao().update(
                        existing.copy(
                            endTimeMs = System.currentTimeMillis(),
                            movingDurationMs = movSnap,
                            elapsedDurationMs = elapSnap,
                            distanceMeters = distSnap,
                            avgPaceSecPerKm = avgPace,
                            bestPaceSecPerKm = bestSnap,
                            avgSpeedMps = avgSpeed,
                            caloriesKcal = calSnap,
                            elevationGainM = gainSnap,
                            elevationLossM = lossSnap,
                            steps = stepsSnap,
                            avgCadenceSpm = cadSnap,
                            strideLengthM = if (stepsSnap > 10) distSnap / stepsSnap else 0.0,
                            routeJson = routeSnap
                        )
                    )
                }
            }
        }
    }

    private fun tickIntervalPhase() {
        val preset = activePreset ?: return
        if (intervalStepIdx >= preset.steps.size) return
        intervalRemainingSec--
        if (intervalRemainingSec <= 0) {
            intervalStepIdx++
            if (intervalStepIdx >= preset.steps.size) {
                vibrateSplit()
                ChimePlayer.play(this, R.raw.chime_goal_done)
                speak(if (prefs.current.isFa) "تمرین اینتروال با موفقیت کامل شد! آفرین!" else "Interval workout complete! Great job!")
                intervalRemainingSec = 0
            } else {
                val next = preset.steps[intervalStepIdx]
                intervalRemainingSec = next.durationSec
                vibrateSplit()
                val chime = if (next.type == IntervalPhaseType.HARD) R.raw.chime_interval_hard else R.raw.chime_interval_rest
                ChimePlayer.play(this, chime)
                speak(if (prefs.current.isFa) next.labelFa else next.labelEn)
            }
        } else if (intervalRemainingSec == 3) {
            vibrateShort()
        }
    }

    override fun onLocationChanged(location: Location) {
        val status = TrackingStateHolder.state.value.status
        if (status == TrackingStatus.PAUSED || indoorMode) return

        // Defense in depth: reject stray network provider fixes even if ever delivered
        if (location.provider == LocationManager.NETWORK_PROVIDER) return

        if (location.accuracy <= 65f) {
            TrackingStateHolder.update {
                it.copy(
                    hasGpsFix = true,
                    currentLat = location.latitude,
                    currentLon = location.longitude,
                    gpsAccuracyM = location.accuracy
                )
            }
        }

        val speedAcc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && location.hasSpeedAccuracy()) {
            location.speedAccuracyMetersPerSecond
        } else 0f

        val profile = prefs.current.gpsProfile
        val fix = kalman.process(
            lat = location.latitude,
            lon = location.longitude,
            accuracyM = location.accuracy,
            reportedSpeedMps = if (location.hasSpeed()) location.speed else 0f,
            timestampMs = location.time.takeIf { it > 0L } ?: System.currentTimeMillis(),
            maxAccuracyM = profile.maxAccuracyM,
            maxRealisticSpeedMps = currentType.maxRealisticSpeedMps,
            speedAccuracyMps = speedAcc,
            imuMotionScale = imuMotionScale,
            imuStationary = imuStationary,
            elapsedRealtimeNanos = location.elapsedRealtimeNanos,
            bearingDeg = if (location.hasBearing()) location.bearing else Float.NaN
        )

        if (!fix.accepted) {
            TrackingStateHolder.update {
                it.copy(
                    gpsConfidencePct = kalman.lastConfidencePct,
                    rejectedSpikes = kalman.rejectedSpikes
                )
            }
            return
        }

        if (status == TrackingStatus.AUTO_PAUSED && fix.speedMps >= currentType.minMoveSpeedMps) {
            resumeTracking()
        }
        if (TrackingStateHolder.state.value.status != TrackingStatus.TRACKING) return

        processAcceptedSample(
            lat = fix.lat,
            lon = fix.lon,
            altM = lastBaroAltM ?: location.altitude,
            accuracyM = fix.accuracyM,
            speedMps = fix.speedMps,
            distanceDeltaM = fix.distanceDeltaM,
            bearing = if (location.hasBearing()) location.bearing else lastHeading,
            timestampMs = fix.timestampMs
        )
    }

    private fun processAcceptedSample(
        lat: Double,
        lon: Double,
        altM: Double,
        accuracyM: Float,
        speedMps: Double,
        distanceDeltaM: Double,
        bearing: Float,
        timestampMs: Long
    ) {
        val prevLat = routePoints.lastOrNull()?.lat
        val prevLon = routePoints.lastOrNull()?.lon
        if (prevLat != null && prevLon != null && distanceDeltaM >= 2.0) {
            lastHeading = KalmanLocationFilter.bearingDegrees(prevLat, prevLon, lat, lon)
        } else if (bearing != 0f) {
            lastHeading = bearing
        }

        val prevGain = elevation.totalGainM
        elevation.update(altM, distanceDeltaM)
        val gainDelta = (elevation.totalGainM - prevGain).coerceAtLeast(0.0)

        if (distanceDeltaM > 0.0) {
            totalDistanceM += distanceDeltaM
            lastMovementTimeMs = System.currentTimeMillis()
            autoPauseStreak = 0
        }

        val dtSec = if (rollingSpeeds.isNotEmpty()) {
            ((timestampMs - rollingSpeeds.last().first) / 1000.0).coerceIn(0.5, 6.0)
        } else 1.0

        totalCalories += MetricsCalculator.caloriesForDelta(
            type = currentType,
            weightKg = prefs.current.weightKg,
            distanceDeltaM = distanceDeltaM,
            elevationGainDeltaM = gainDelta,
            durationDeltaSec = dtSec
        )

        rollingSpeeds.addLast(timestampMs to speedMps)
        while (rollingSpeeds.isNotEmpty() && timestampMs - rollingSpeeds.first().first > 25_000L) {
            rollingSpeeds.removeFirst()
        }

        val currentPace = if (speedMps > 0.35) (1000.0 / speedMps).coerceIn(90.0, 2400.0) else 0.0
        if (currentPace in 120.0..1200.0 && currentPace < bestPaceSec) {
            bestPaceSec = currentPace
        }

        routePoints.add(
            RouteLatLon(
                lat = lat,
                lon = lon,
                altM = elevation.currentAltitudeM,
                paceSecPerKm = currentPace,
                timeOffsetSec = ((timestampMs - startEpochMs) / 1000L).coerceAtLeast(0L)
            )
        )

        val pointEntity = TrackPointEntity(
            activityId = activeActivityId,
            lat = lat,
            lon = lon,
            altM = elevation.currentAltitudeM,
            timestampMs = timestampMs,
            accuracyM = accuracyM,
            speedMps = speedMps.toFloat(),
            cadenceSpm = latestCadence
        )
        ioScope.launch {
            val shouldFlush = pointsMutex.withLock {
                pendingPoints.add(pointEntity)
                pendingPoints.size >= FLUSH_POINT_BATCH
            }
            if (shouldFlush) flushToDatabase()
        }

        checkAutoSplit()
        val now = System.currentTimeMillis()
        publishLiveState(
            currentSpeed = speedMps,
            lat = lat,
            lon = lon,
            accuracyM = accuracyM,
            includeRoute = (now - lastRoutePublishMs) >= ROUTE_PUBLISH_INTERVAL_MS || routePoints.size <= 5
        )
    }

    private fun checkAutoSplit() {
        val intervalM = (prefs.current.splitIntervalKm * 1000.0).coerceAtLeast(250.0)
        if (totalDistanceM - lastSplitDistanceM >= intervalM) {
            recordSplit(totalDistanceM - lastSplitDistanceM)
        }
    }

    private fun triggerManualLap() {
        val segDist = (totalDistanceM - lastSplitDistanceM).coerceAtLeast(10.0)
        recordSplit(segDist)
        publishLiveState(currentSpeed = TrackingStateHolder.state.value.currentSpeedMps, includeRoute = true)
    }

    private fun recordSplit(segDistanceM: Double) {
        val segDurationMs = (movingMs - lastSplitDurationMs).coerceAtLeast(1000L)
        val segPace = MetricsCalculator.paceSecPerKm(segDistanceM, segDurationMs)
        val elevDiff = elevation.totalGainM - lastSplitElevationM
        val split = LiveSplit(
            index = splits.size + 1,
            distanceM = segDistanceM,
            durationMs = segDurationMs,
            paceSecPerKm = segPace,
            elevationDiffM = elevDiff,
            avgCadenceSpm = latestCadence
        )
        splits.add(split)
        lastSplitDistanceM = totalDistanceM
        lastSplitDurationMs = movingMs
        lastSplitElevationM = elevation.totalGainM

        postSplitNotification(split)
        if (prefs.current.hapticSplits) vibrateSplit()
        ChimePlayer.play(this, R.raw.chime_split)
        val unit = prefs.current.unitSystem
        val paceSecTotal = segPace.toInt().coerceAtLeast(0)
        val paceMin = paceSecTotal / 60
        val paceRemSec = paceSecTotal % 60
        val distDisplay = String.format(Locale.US, "%.1f", if (unit.isImperial) totalDistanceM / 1609.344 else totalDistanceM / 1000.0)
        val spoken = if (prefs.current.isFa) {
            val unitWord = if (unit.isImperial) "مایل" else "کیلومتر"
            "$unitWord ${split.index}، مسافت $distDisplay $unitWord، پیس $paceMin دقیقه و $paceRemSec ثانیه"
        } else {
            val unitWord = if (unit.isImperial) "mile" else "kilometer"
            "Split ${split.index} complete. Distance $distDisplay ${unitWord}s. Pace $paceMin minutes $paceRemSec seconds per $unitWord."
        }
        speak(spoken)
    }

    private fun postSplitNotification(split: LiveSplit) {
        val unit = prefs.current.unitSystem
        val title = if (prefs.current.isFa) "اسپلیت ${split.index} تکمیل شد" else "Split ${split.index} Complete"
        val body = "${FormatUtils.formatDistanceWithUnit(totalDistanceM, unit)} • " +
            "${FormatUtils.formatPaceWithUnit(split.paceSecPerKm, unit)} • ${FormatUtils.formatDuration(movingMs)}"
        val notif = NotificationCompat.Builder(this, NotificationChannels.SPLITS)
            .setSmallIcon(R.drawable.ic_notif_run)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID_SPLIT + (split.index % 5), notif)
    }

    private fun postPermissionMissingNotification(isLocation: Boolean) {
        val isFa = prefs.current.isFa
        val title = if (isFa) "مجوز لازم فعال نیست" else "Tracking Permission Missing"
        val body = if (isLocation) {
            if (isFa) "برای ردیابی مسیر، دسترسی موقعیت مکانی را فعال کنید." else "Grant location permission to start outdoor GPS tracking."
        } else {
            if (isFa) "برای حالت داخل سالن، دسترسی فعالیت بدنی را فعال کنید." else "Grant activity recognition permission for indoor tracking."
        }
        val notif = NotificationCompat.Builder(this, NotificationChannels.SPLITS)
            .setSmallIcon(R.drawable.ic_notif_run)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(NOTIF_ID_PERM, notif)
    }

    private fun postMissingFaTtsNotification() {
        val notif = NotificationCompat.Builder(this, NotificationChannels.SPLITS)
            .setSmallIcon(R.drawable.ic_notif_run)
            .setContentTitle("بسته صدای فارسی نصب نیست")
            .setContentText("برای مربی صوتی فارسی، صدای Persian را در تنظیمات Text-to-Speech گوشی نصب کنید. فعلاً از صدای انگلیسی استفاده می‌شود.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(NOTIF_ID_TTS, notif)
    }

    private fun pauseTracking(isAuto: Boolean) {
        flushToDatabase()
        publishLiveState(currentSpeed = 0.0, includeRoute = true)
        TrackingStateHolder.update {
            it.copy(status = if (isAuto) TrackingStatus.AUTO_PAUSED else TrackingStatus.PAUSED, currentSpeedMps = 0.0)
        }
        updateNotification()
        speak(
            if (isAuto) (if (prefs.current.isFa) "توقف خودکار" else "Auto paused")
            else (if (prefs.current.isFa) "تمرین متوقف شد" else "Workout paused")
        )
    }

    private fun resumeTracking() {
        lastTickMs = System.currentTimeMillis()
        lastMovementTimeMs = lastTickMs
        autoPauseStreak = 0
        TrackingStateHolder.update { it.copy(status = TrackingStatus.TRACKING) }
        updateNotification()
        speak(if (prefs.current.isFa) "ادامه تمرین" else "Workout resumed")
    }

    private fun stopTrackingService() {
        timerJob?.cancel()
        flushToDatabase()
        publishLiveState(currentSpeed = 0.0, includeRoute = true)
        sensorFusion.stop()
        runCatching { locationManager.removeUpdates(this) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            gnssCallback?.let { runCatching { locationManager.unregisterGnssStatusCallback(it) } }
        }
        releaseWakeLock()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun publishLiveState(
        currentSpeed: Double,
        lat: Double? = TrackingStateHolder.state.value.currentLat,
        lon: Double? = TrackingStateHolder.state.value.currentLon,
        accuracyM: Float = TrackingStateHolder.state.value.gpsAccuracyM,
        includeRoute: Boolean = false
    ) {
        if (includeRoute) {
            publishedRoute = routePoints.toList()
            lastRoutePublishMs = System.currentTimeMillis()
        }
        val avgPace = MetricsCalculator.paceSecPerKm(totalDistanceM, movingMs)
        val rollingAvgSpeed = if (rollingSpeeds.isNotEmpty()) rollingSpeeds.map { it.second }.average() else currentSpeed
        val curPace = if (rollingAvgSpeed > 0.35) (1000.0 / rollingAvgSpeed).coerceIn(90.0, 2400.0) else 0.0
        val stride = if (totalSteps > 10) totalDistanceM / totalSteps else 0.0
        val isPrPace = curPace in 150.0..340.0 && totalDistanceM >= 300.0
        val curStep = activePreset?.steps?.getOrNull(intervalStepIdx)

        TrackingStateHolder.update {
            it.copy(
                movingDurationMs = movingMs,
                elapsedDurationMs = elapsedMs,
                distanceMeters = totalDistanceM,
                currentPaceSecPerKm = curPace,
                avgPaceSecPerKm = avgPace,
                bestPaceSecPerKm = if (bestPaceSec == Double.MAX_VALUE) 0.0 else bestPaceSec,
                currentSpeedMps = rollingAvgSpeed,
                caloriesKcal = totalCalories,
                elevationGainM = elevation.totalGainM,
                elevationLossM = elevation.totalLossM,
                currentAltitudeM = elevation.currentAltitudeM,
                currentGradePct = elevation.lastGradePct,
                steps = totalSteps,
                cadenceSpm = latestCadence,
                strideLengthM = stride,
                headingDeg = lastHeading,
                gpsAccuracyM = accuracyM,
                currentLat = lat,
                currentLon = lon,
                routePoints = if (includeRoute) publishedRoute else it.routePoints,
                splits = splits.toList(),
                isPrPace = isPrPace,
                gpsConfidencePct = kalman.lastConfidencePct,
                rejectedSpikes = kalman.rejectedSpikes,
                intervalStepIndex = intervalStepIdx.coerceAtMost((activePreset?.steps?.size ?: 1) - 1),
                intervalRemainingSec = intervalRemainingSec,
                intervalLabelEn = curStep?.labelEn ?: "",
                intervalLabelFa = curStep?.labelFa ?: "",
                intervalPhaseType = curStep?.type
            )
        }
    }

    private fun buildTrackingNotification(): Notification {
        val st = TrackingStateHolder.state.value
        val unit = prefs.current.unitSystem
        val isFa = prefs.current.isFa
        val isPaused = st.status == TrackingStatus.PAUSED || st.status == TrackingStatus.AUTO_PAUSED

        val openIntent = Intent(this, MainActivity::class.java).apply {
            action = "com.rsrunning.app.ACTION_OPEN_TRACK"
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            this, 100, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleAction = if (isPaused) ACTION_RESUME else ACTION_PAUSE
        val toggleLabel = if (isPaused) getString(R.string.action_resume) else getString(R.string.action_pause)
        val togglePi = PendingIntent.getBroadcast(
            this, 101,
            Intent(this, TrackingActionReceiver::class.java).setAction(toggleAction),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val lapPi = PendingIntent.getBroadcast(
            this, 102,
            Intent(this, TrackingActionReceiver::class.java).setAction(ACTION_LAP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val intervalInfo = if (activePreset != null && intervalStepIdx < (activePreset?.steps?.size ?: 0)) {
            val lbl = if (isFa) st.intervalLabelFa else st.intervalLabelEn
            " • $lbl (${intervalRemainingSec}s)"
        } else ""

        val title = "${st.activityType.label(isFa)} • ${FormatUtils.formatDistanceWithUnit(st.distanceMeters, unit)}" +
            if (isPaused) (if (isFa) " (متوقف)" else " (Paused)") else intervalInfo
        val text = "${FormatUtils.formatDuration(st.movingDurationMs)}  •  " +
            "${FormatUtils.formatPaceWithUnit(st.avgPaceSecPerKm, unit)}  •  ${FormatUtils.formatCalories(st.caloriesKcal)}"

        return NotificationCompat.Builder(this, NotificationChannels.TRACKING)
            .setSmallIcon(R.drawable.ic_notif_run)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(contentPi)
            .addAction(0, toggleLabel, togglePi)
            .addAction(0, getString(R.string.action_lap), lapPi)
            .build()
    }

    private fun updateNotification() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID_TRACKING, buildTrackingNotification())
    }

    private fun vibrateSplit() {
        runCatching {
            getVibrator().vibrate(VibrationEffect.createWaveform(longArrayOf(0, 120, 80, 160), -1))
        }
    }

    private fun vibrateShort() {
        runCatching {
            getVibrator().vibrate(VibrationEffect.createOneShot(55, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private fun getVibrator(): Vibrator =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

    private fun speak(text: String) {
        if (!prefs.current.audioCoachEnabled || !ttsReady) return
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "rs_coach_${System.currentTimeMillis()}")
    }

    @SuppressLint("WakelockTimeout")
    private fun acquireWakeLock() {
        releaseWakeLock()
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "rsrunning:tracking").apply {
            // Held for the full active workout (even ultras > 6h) and strictly released on stop/destroy
            acquire()
        }
    }

    private fun releaseWakeLock() {
        runCatching { wakeLock?.let { if (it.isHeld) it.release() } }
        wakeLock = null
    }

    override fun onBind(intent: Intent): IBinder? {
        super.onBind(intent)
        return null
    }

    override fun onDestroy() {
        try {
            timerJob?.cancel()
            flushToDatabase()
            sensorFusion.stop()
            runCatching { locationManager.removeUpdates(this) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                gnssCallback?.let { runCatching { locationManager.unregisterGnssStatusCallback(it) } }
            }
            tts?.shutdown()
        } finally {
            releaseWakeLock()
            serviceScope.cancel()
        }
        super.onDestroy()
    }

    override fun onProviderEnabled(provider: String) = Unit
    override fun onProviderDisabled(provider: String) = Unit
    @Deprecated("Deprecated in Java")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

    companion object {
        const val STATUS_IN_PROGRESS = "IN_PROGRESS"
        const val STATUS_COMPLETED = "COMPLETED"

        const val ACTION_START = "com.rsrunning.app.ACTION_START"
        const val ACTION_PAUSE = "com.rsrunning.app.ACTION_PAUSE"
        const val ACTION_RESUME = "com.rsrunning.app.ACTION_RESUME"
        const val ACTION_LAP = "com.rsrunning.app.ACTION_LAP"
        const val ACTION_STOP = "com.rsrunning.app.ACTION_STOP"
        const val EXTRA_ACTIVITY_TYPE = "extra_activity_type"
        const val EXTRA_INDOOR_MODE = "extra_indoor_mode"
        const val EXTRA_INTERVAL_PRESET_ID = "extra_interval_preset_id"
        const val EXTRA_RESUME_ACTIVITY_ID = "extra_resume_activity_id"

        private const val FLUSH_INTERVAL_MS = 10_000L
        private const val FLUSH_POINT_BATCH = 20
        private const val ROUTE_PUBLISH_INTERVAL_MS = 5_000L

        private const val NOTIF_ID_TRACKING = 2001
        private const val NOTIF_ID_SPLIT = 2100
        private const val NOTIF_ID_PERM = 2190
        private const val NOTIF_ID_TTS = 2191

        fun start(
            context: Context,
            type: ActivityType,
            indoorMode: Boolean,
            presetId: String? = null,
            resumeActivityId: Long = 0L
        ) {
            val intent = Intent(context, TrackingForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_ACTIVITY_TYPE, type.id)
                putExtra(EXTRA_INDOOR_MODE, indoorMode)
                if (!presetId.isNullOrBlank()) putExtra(EXTRA_INTERVAL_PRESET_ID, presetId)
                if (resumeActivityId > 0L) putExtra(EXTRA_RESUME_ACTIVITY_ID, resumeActivityId)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun sendAction(context: Context, action: String) {
            val intent = Intent(context, TrackingForegroundService::class.java).apply {
                this.action = action
            }
            context.startService(intent)
        }
    }
}
