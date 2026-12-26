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
import com.rsrunning.app.domain.LiveSplit
import com.rsrunning.app.domain.RouteLatLon
import com.rsrunning.app.domain.TrackingStatus
import com.rsrunning.app.tracking.ElevationSmoother
import com.rsrunning.app.tracking.KalmanLocationFilter
import com.rsrunning.app.tracking.MetricsCalculator
import com.rsrunning.app.tracking.SensorFusionManager
import com.rsrunning.app.tracking.TrackingStateHolder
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
import kotlin.math.cos
import kotlin.math.sin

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
    private var simJob: Job? = null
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
    private val rollingSpeeds = ArrayDeque<Pair<Long, Double>>()
    private val splits = mutableListOf<LiveSplit>()
    private val routePoints = mutableListOf<RouteLatLon>()
    private var currentType = ActivityType.RUN
    private var simulated = false
    private var autoPauseStreak = 0

    override fun onCreate() {
        super.onCreate()
        prefs = AppPreferences(this)
        locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        NotificationChannels.createAll(this)
        tts = TextToSpeech(this, this)
        sensorFusion = SensorFusionManager(
            context = this,
            onStepDelta = { delta, cadence ->
                totalSteps += delta
                if (cadence > 0) latestCadence = cadence
            },
            onBaroAltitude = { alt ->
                lastBaroAltM = alt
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
                val sim = intent.getBooleanExtra(EXTRA_SIMULATED, prefs.current.demoModeEnabled)
                startTracking(ActivityType.fromId(typeId), sim)
            }
            ACTION_PAUSE -> pauseTracking(isAuto = false)
            ACTION_RESUME -> resumeTracking()
            ACTION_LAP -> triggerManualLap()
            ACTION_STOP -> stopTrackingService()
        }
        return START_STICKY
    }

    private fun startTracking(type: ActivityType, isSim: Boolean) {
        currentType = type
        simulated = isSim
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

        TrackingStateHolder.update {
            it.copy(
                status = TrackingStatus.TRACKING,
                activityType = currentType,
                isSimulated = simulated,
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
                routePoints = emptyList(),
                splits = emptyList()
            )
        }

        acquireWakeLock()
        promoteToForeground()

        if (simulated) {
            startDemoSimulation()
        } else {
            startLocationUpdates()
            startGnssMonitor()
            sensorFusion.start()
        }

        startTicker()
        speak(if (prefs.current.isFa) "تمرین شروع شد." else "${currentType.labelEn} started. Let's move!")
    }

    private fun promoteToForeground() {
        val notif = buildTrackingNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIF_ID_TRACKING,
                notif,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                } else 0
            )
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
                    val secSinceMove = (now - lastMovementTimeMs) / 1000L
                    if (!simulated && prefs.current.autoPauseEnabled && secSinceMove >= 8L && totalDistanceM > 25.0) {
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

    override fun onLocationChanged(location: Location) {
        val status = TrackingStateHolder.state.value.status
        if (status == TrackingStatus.PAUSED) return

        val profile = prefs.current.gpsProfile
        val fix = kalman.process(
            lat = location.latitude,
            lon = location.longitude,
            accuracyM = location.accuracy,
            reportedSpeedMps = location.speed,
            timestampMs = location.time.takeIf { it > 0L } ?: System.currentTimeMillis(),
            maxAccuracyM = profile.maxAccuracyM,
            maxRealisticSpeedMps = currentType.maxRealisticSpeedMps
        )

        if (!fix.accepted) {
            TrackingStateHolder.update { it.copy(gpsAccuracyM = location.accuracy) }
            return
        }

        // Auto-resume when moving again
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
        val unit = prefs.current.unitSystem
        val paceSpoken = FormatUtils.formatPace(segPace, unit).replace(":", " minutes ")
        speak(
            if (prefs.current.isFa) {
                "دور شماره ${split.index} کامل شد."
            } else {
                "Split ${split.index} complete. Pace $paceSpoken seconds per ${if (unit.isImperial) "mile" else "kilometer"}."
            }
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

    private fun startDemoSimulation() {
        simJob?.cancel()
        var step = 0
        val centerLat = 35.7575
        val centerLon = 51.4090
        simJob = serviceScope.launch {
            while (isActive) {
                delay(1000L)
                if (TrackingStateHolder.state.value.status != TrackingStatus.TRACKING) continue
                step++
                val t = step * 0.042
                val lat = centerLat + sin(t) * 0.011 + sin(t * 2.5) * 0.0022
                val lon = centerLon + cos(t) * 0.010 + cos(t * 3.0) * 0.0018
                val speed = when (currentType) {
                    ActivityType.WALK -> 1.55 + sin(t * 2.0) * 0.15
                    ActivityType.CYCLE -> 7.8 + sin(t * 2.0) * 1.1
                    ActivityType.HIKE -> 1.35 + sin(t * 2.0) * 0.2
                    else -> 3.35 + sin(t * 2.2) * 0.35
                }
                val alt = 1390.0 + sin(t * 1.6) * 28.0
                totalSteps += if (currentType == ActivityType.CYCLE) 0 else 3
                latestCadence = if (currentType == ActivityType.CYCLE) 88 else 172 + ((step % 5) - 2)
                TrackingStateHolder.update {
                    it.copy(satellitesUsed = 14, satellitesVisible = 18, gpsAccuracyM = 3.2f)
                }
                processAcceptedSample(
                    lat = lat,
                    lon = lon,
                    altM = alt,
                    accuracyM = 3.2f,
                    speedMps = speed,
                    distanceDeltaM = speed,
                    bearing = (Math.toDegrees(t) % 360.0).toFloat(),
                    timestampMs = System.currentTimeMillis()
                )
            }
        }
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
        simJob?.cancel()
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
                isPrPace = isPrPace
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

        val title = "${st.activityType.label(isFa)} • ${FormatUtils.formatDistanceWithUnit(st.distanceMeters, unit)}" +
            if (isPaused) (if (isFa) " (متوقف)" else " (Paused)") else ""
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
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            vib.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 120, 80, 160), -1))
        }
    }

    private fun speak(text: String) {
        if (!prefs.current.audioCoachEnabled || !ttsReady) return
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "rs_coach_${System.currentTimeMillis()}")
    }

    private fun acquireWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "rsrunning:tracking").apply {
            acquire(6 * 60 * 60 * 1000L) // safety cap 6h
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let {
            if (it.isHeld) it.release()
        }
        wakeLock = null
    }

    override fun onBind(intent: Intent): IBinder? {
        super.onBind(intent)
        return null
    }

    override fun onDestroy() {
        timerJob?.cancel()
        simJob?.cancel()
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
        const val EXTRA_SIMULATED = "extra_simulated"

        private const val NOTIF_ID_TRACKING = 2001
        private const val NOTIF_ID_SPLIT = 2100

        fun start(context: Context, type: ActivityType, simulated: Boolean) {
            val intent = Intent(context, TrackingForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_ACTIVITY_TYPE, type.id)
                putExtra(EXTRA_SIMULATED, simulated)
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
