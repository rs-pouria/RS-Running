package com.rsrunning.app.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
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
import androidx.lifecycle.LifecycleService
import com.rsrunning.app.MainActivity
import com.rsrunning.app.R
import com.rsrunning.app.data.AppPreferences
import com.rsrunning.app.data.TrackPointEntity
import com.rsrunning.app.domain.ActivityType
import com.rsrunning.app.domain.IntervalPreset
import com.rsrunning.app.domain.LiveSplit
import com.rsrunning.app.domain.RouteLatLon
import com.rsrunning.app.domain.TrackingStatus
import com.rsrunning.app.domain.TrainingCoachEngine
import com.rsrunning.app.tracking.ElevationSmoother
import com.rsrunning.app.tracking.KalmanLocationFilter
import com.rsrunning.app.tracking.MetricsCalculator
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
import java.util.Locale

class TrackingForegroundService : LifecycleService(), LocationListener, TextToSpeech.OnInitListener {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var prefs: AppPreferences
    private lateinit var locationManager: LocationManager
    private lateinit var sensorFusion: SensorFusionManager
    private val kalman = KalmanLocationFilter()
    private val elevation = ElevationSmoother()
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var wakeLock: PowerManager.WakeLock? = null

    private var timerJob: Job? = null
    private var gnssCallback: GnssStatus.Callback? = null

    private var startEpochMs = 0L
    private var lastTickMs = 0L
    private var lastMovementTimeMs = 0L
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
        locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        runCatching { NotificationChannels.createAll(this) }
        runCatching { tts = TextToSpeech(this, this) }
        sensorFusion = SensorFusionManager(
            context = this,
            onStepDelta = { delta, cadence ->
                if (TrackingStateHolder.state.value.status == TrackingStatus.TRACKING) {
                    totalSteps += delta
                    if (cadence > 0) latestCadence = cadence
                    if (indoorMode && delta > 0) {
                        val heightM = prefs.current.heightCm.coerceIn(130, 220) / 100.0
                        val strideFactor = if (currentType == ActivityType.RUN) 0.56 else 0.415
                        val distDelta = delta * heightM * strideFactor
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
        if (status == TextToSpeech.SUCCESS) {
            val lang = if (prefs.current.isFa) Locale("fa", "IR") else Locale.US
            val res = tts?.setLanguage(lang)
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.language = Locale.US
            }
            ttsReady = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_START -> {
                val typeId = intent.getStringExtra(EXTRA_ACTIVITY_TYPE) ?: ActivityType.RUN.id
                val indoor = intent.getBooleanExtra(EXTRA_INDOOR_MODE, prefs.current.indoorSensorMode)
                val presetId = intent.getStringExtra(EXTRA_INTERVAL_PRESET_ID)
                startTracking(ActivityType.fromId(typeId), indoor, TrainingCoachEngine.presetById(presetId))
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

        kalman.reset()
        elevation.reset()
        rollingSpeeds.clear()
        splits.clear()
        routePoints.clear()
        TrackingStateHolder.rawPoints.clear()

        startEpochMs = System.currentTimeMillis()
        lastTickMs = startEpochMs
        lastMovementTimeMs = startEpochMs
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

        val lastKnown = readLastKnownLocation()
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
        promoteToForeground()

        sensorFusion.start()
        if (!indoorMode) {
            startLocationUpdates()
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

    @SuppressLint("MissingPermission")
    private fun readLastKnownLocation(): Location? {
        return runCatching {
            val providers = listOfNotNull(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) LocationManager.FUSED_PROVIDER else null,
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER
            )
            providers.mapNotNull { p ->
                runCatching { locationManager.getLastKnownLocation(p) }.getOrNull()
            }.minByOrNull { it.accuracy }
        }.getOrNull()
    }

    private fun promoteToForeground() {
        val notif = buildTrackingNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            } else 0
            ServiceCompat.startForeground(this, NOTIF_ID_TRACKING, notif, fgsType)
        } else {
            startForeground(NOTIF_ID_TRACKING, notif)
        }
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        val profile = prefs.current.gpsProfile
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                locationManager.isProviderEnabled(LocationManager.FUSED_PROVIDER)
            ) {
                locationManager.requestLocationUpdates(
                    LocationManager.FUSED_PROVIDER,
                    profile.intervalMs,
                    profile.minDistanceM,
                    this,
                    Looper.getMainLooper()
                )
            }
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                locationManager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    profile.intervalMs,
                    profile.minDistanceM,
                    this,
                    Looper.getMainLooper()
                )
            }
            if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                locationManager.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    profile.intervalMs * 3,
                    profile.minDistanceM * 2,
                    this,
                    Looper.getMainLooper()
                )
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
                    movingMs += dt
                    tickIntervalPhase()
                    val secSinceMove = (now - lastMovementTimeMs) / 1000L
                    if (!indoorMode && prefs.current.autoPauseEnabled && secSinceMove >= 10L && totalDistanceM > 35.0) {
                        autoPauseStreak++
                        if (autoPauseStreak >= 2) {
                            pauseTracking(isAuto = true)
                        }
                    }
                }
                publishLiveState(currentSpeed = TrackingStateHolder.state.value.currentSpeedMps)
                updateNotification()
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
                val chime = if (next.type == com.rsrunning.app.domain.IntervalPhaseType.HARD) R.raw.chime_interval_hard else R.raw.chime_interval_rest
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
            imuStationary = imuStationary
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
            lastMovementTimeMs = timestampMs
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
        TrackingStateHolder.rawPoints.add(
            TrackPointEntity(
                activityId = 0L,
                lat = lat,
                lon = lon,
                altM = elevation.currentAltitudeM,
                timestampMs = timestampMs,
                accuracyM = accuracyM,
                speedMps = speedMps.toFloat(),
                cadenceSpm = latestCadence
            )
        )

        checkAutoSplit()
        publishLiveState(currentSpeed = speedMps, lat = lat, lon = lon, accuracyM = accuracyM)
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
        val paceSpoken = FormatUtils.formatPace(segPace, unit).replace(":", " minutes ")
        speak(
            if (prefs.current.isFa) "دور شماره ${split.index} کامل شد."
            else "Split ${split.index} complete. Pace $paceSpoken seconds per ${if (unit.isImperial) "mile" else "kilometer"}."
        )
    }

    private fun postSplitNotification(split: LiveSplit) {
        val unit = prefs.current.unitSystem
        val title = if (prefs.current.isFa) "اسپلیت ${split.index} تکمیل شد" else "Split ${split.index} Complete"
        val body = "${FormatUtils.formatDistanceWithUnit(totalDistanceM, unit)} • ${FormatUtils.formatPaceWithUnit(split.paceSecPerKm, unit)} • ${FormatUtils.formatDuration(movingMs)}"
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

    private fun pauseTracking(isAuto: Boolean) {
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
        accuracyM: Float = TrackingStateHolder.state.value.gpsAccuracyM
    ) {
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
                routePoints = routePoints.toList(),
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
        val text = "${FormatUtils.formatDuration(st.movingDurationMs)}  •  ${FormatUtils.formatPaceWithUnit(st.avgPaceSecPerKm, unit)}  •  ${FormatUtils.formatCalories(st.caloriesKcal)}"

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
            val vib = getVibrator()
            vib.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 120, 80, 160), -1))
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

    private fun acquireWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "rsrunning:tracking").apply {
            acquire(6 * 60 * 60 * 1000L)
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    override fun onBind(intent: Intent): IBinder? {
        super.onBind(intent)
        return null
    }

    override fun onDestroy() {
        timerJob?.cancel()
        sensorFusion.stop()
        tts?.shutdown()
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onProviderEnabled(provider: String) = Unit
    override fun onProviderDisabled(provider: String) = Unit
    @Deprecated("Deprecated in Java")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

    companion object {
        const val ACTION_START = "com.rsrunning.app.ACTION_START"
        const val ACTION_PAUSE = "com.rsrunning.app.ACTION_PAUSE"
        const val ACTION_RESUME = "com.rsrunning.app.ACTION_RESUME"
        const val ACTION_LAP = "com.rsrunning.app.ACTION_LAP"
        const val ACTION_STOP = "com.rsrunning.app.ACTION_STOP"
        const val EXTRA_ACTIVITY_TYPE = "extra_activity_type"
        const val EXTRA_INDOOR_MODE = "extra_indoor_mode"
        const val EXTRA_INTERVAL_PRESET_ID = "extra_interval_preset_id"

        private const val NOTIF_ID_TRACKING = 2001
        private const val NOTIF_ID_SPLIT = 2100

        fun start(context: Context, type: ActivityType, indoorMode: Boolean, presetId: String? = null) {
            val intent = Intent(context, TrackingForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_ACTIVITY_TYPE, type.id)
                putExtra(EXTRA_INDOOR_MODE, indoorMode)
                if (!presetId.isNullOrBlank()) putExtra(EXTRA_INTERVAL_PRESET_ID, presetId)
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
