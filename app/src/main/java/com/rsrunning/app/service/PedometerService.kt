package com.rsrunning.app.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.LifecycleService
import com.rsrunning.app.MainActivity
import com.rsrunning.app.R
import com.rsrunning.app.data.AppPreferences
import com.rsrunning.app.data.DailyStepsEntity
import com.rsrunning.app.data.RsRunningDatabase
import com.rsrunning.app.tracking.AccurateStepDetector
import com.rsrunning.app.tracking.PedometerStateHolder
import com.rsrunning.app.util.ChimePlayer
import com.rsrunning.app.util.FormatUtils
import com.rsrunning.app.widget.WidgetRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Always-on, ultra-low-power Daily Pedometer Foreground Service.
 *
 * Key accuracy & reliability guarantees:
 * - Prefers hardware TYPE_STEP_COUNTER coprocessor with reboot-safe & midnight-safe persistent baseline
 * - Falls back seamlessly to multi-stage AccurateStepDetector (burst hysteresis + anti-shake)
 * - Persists every step delta locally in Room `daily_steps` table
 * - Celebrates daily goal completion once per day with bundled studio glass chime
 * - Keeps Home Screen Widgets and persistent notification cleanly synced
 */
class PedometerService : LifecycleService(), SensorEventListener {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var prefs: AppPreferences
    private lateinit var db: RsRunningDatabase
    private lateinit var sensorManager: SensorManager
    private var stepCounter: Sensor? = null
    private var accelerometer: Sensor? = null
    private lateinit var imuDetector: AccurateStepDetector

    private var todayKey = ""
    private var todaySteps = 0
    private var todayActiveSec = 0
    private var lastStepEventMs = 0L
    private var lastSaveMs = 0L
    private var lastWidgetMs = 0L
    private var lastNotifSteps = -1
    private var usingHardware = false
    private val hwTimestamps = ArrayDeque<Long>(20)
    private var currentCadence = 0

    override fun onCreate() {
        super.onCreate()
        prefs = AppPreferences(this)
        db = RsRunningDatabase.getInstance(this)
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        stepCounter = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        imuDetector = AccurateStepDetector(prefs.current.stepSensitivity)
        usingHardware = stepCounter != null

        runCatching { NotificationChannels.createAll(this) }
        todayKey = currentDateKey()

        scope.launch {
            val saved = db.dailyStepsDao().getByDate(todayKey)
            if (saved != null) {
                todaySteps = saved.steps
                todayActiveSec = saved.activeSeconds
            }
            publishState()
            updateNotificationIfEnabled()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_PAUSE -> {
                prefs.pedometerPaused = true
                unregisterSensors()
                publishState()
                updateNotificationIfEnabled()
            }
            ACTION_RESUME -> {
                prefs.pedometerPaused = false
                registerSensors()
                publishState()
                updateNotificationIfEnabled()
            }
            ACTION_RESET_TODAY -> {
                todaySteps = 0
                todayActiveSec = 0
                imuDetector.reset()
                hwTimestamps.clear()
                currentCadence = 0
                scope.launch { persistToday(force = true) }
                publishState()
                updateNotificationIfEnabled()
            }
            ACTION_STOP -> {
                unregisterSensors()
                PedometerStateHolder.update { it.copy(isRunning = false) }
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            else -> {
                promoteForeground()
                if (!prefs.pedometerPaused) {
                    registerSensors()
                }
                PedometerStateHolder.update { it.copy(isRunning = true, sensorSource = if (usingHardware) "HARDWARE" else "IMU") }
            }
        }
        return START_STICKY
    }

    private fun promoteForeground() {
        val notif = buildNotification()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceCompat.startForeground(this, NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH)
            } else {
                startForeground(NOTIF_ID, notif)
            }
        }.onFailure {
            runCatching { startForeground(NOTIF_ID, notif) }
        }
    }

    private fun registerSensors() {
        unregisterSensors()
        imuDetector.setSensitivity(prefs.current.stepSensitivity)
        if (stepCounter != null) {
            sensorManager.registerListener(this, stepCounter, SensorManager.SENSOR_DELAY_UI)
        } else if (accelerometer != null) {
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    private fun unregisterSensors() {
        runCatching { sensorManager.unregisterListener(this) }
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (prefs.pedometerPaused) return
        val now = System.currentTimeMillis()
        checkMidnightRollover()

        when (event.sensor.type) {
            Sensor.TYPE_STEP_COUNTER -> {
                val raw = event.values[0].toLong()
                val prevRaw = prefs.hwStepLastRaw
                val prevDate = prefs.hwStepDateKey

                if (prevRaw < 0L || prevDate != todayKey) {
                    // First reading of day or first install: initialize baseline WITHOUT jumping!
                    prefs.hwStepLastRaw = raw
                    prefs.hwStepDateKey = todayKey
                    return
                }

                val diff = if (raw >= prevRaw) {
                    (raw - prevRaw).toInt()
                } else {
                    // Phone rebooted since last reading => hardware counter restarted at 0
                    raw.toInt()
                }
                prefs.hwStepLastRaw = raw
                prefs.hwStepDateKey = todayKey

                // Cap absurd glitches while accepting legitimate batched steps after sleep
                if (diff in 1..2500) {
                    updateCadence(now, diff)
                    addConfirmedSteps(diff, now)
                }
            }
            Sensor.TYPE_ACCELEROMETER -> {
                if (stepCounter != null) return
                val confirmed = imuDetector.processSample(
                    ax = event.values[0],
                    ay = event.values[1],
                    az = event.values[2],
                    timestampMs = now
                )
                if (confirmed > 0) {
                    currentCadence = imuDetector.currentCadenceSpm
                    addConfirmedSteps(confirmed, now)
                }
            }
        }
    }

    private fun addConfirmedSteps(delta: Int, nowMs: Long) {
        val prevSteps = todaySteps
        todaySteps += delta
        if (lastStepEventMs > 0L && nowMs - lastStepEventMs in 200L..4000L) {
            todayActiveSec += ((nowMs - lastStepEventMs) / 1000L).toInt().coerceAtMost(4)
        } else {
            todayActiveSec += (delta * 0.55).toInt().coerceAtLeast(1)
        }
        lastStepEventMs = nowMs

        val goal = prefs.current.dailyStepsGoal.coerceAtLeast(1000)
        if (prevSteps < goal && todaySteps >= goal && prefs.goalCelebratedDate != todayKey) {
            prefs.goalCelebratedDate = todayKey
            ChimePlayer.play(this, R.raw.chime_goal_done)
            postGoalNotification(goal)
        }

        publishState()

        if (nowMs - lastSaveMs >= 3000L || delta >= 10) {
            lastSaveMs = nowMs
            scope.launch { persistToday(force = false) }
        }
        if (kotlin.math.abs(todaySteps - lastNotifSteps) >= 5) {
            lastNotifSteps = todaySteps
            updateNotificationIfEnabled()
        }
        if (nowMs - lastWidgetMs >= 15_000L) {
            lastWidgetMs = nowMs
            val snap = prefs.readWidgetSnapshot()
            prefs.saveWidgetSnapshot(snap.weekDistanceMeters, snap.weekGoalMeters, snap.streakDays, snap.weekRuns, todaySteps)
            runCatching { WidgetRenderer.updateAllWidgets(this) }
        }
    }

    private fun updateCadence(nowMs: Long, count: Int) {
        repeat(count.coerceAtMost(8)) { hwTimestamps.addLast(nowMs) }
        while (hwTimestamps.isNotEmpty() && nowMs - hwTimestamps.first() > 15_000L) {
            hwTimestamps.removeFirst()
        }
        val windowSec = if (hwTimestamps.size >= 2) {
            ((nowMs - hwTimestamps.first()) / 1000.0).coerceAtLeast(1.0)
        } else 1.0
        currentCadence = if (hwTimestamps.size >= 3) {
            ((hwTimestamps.size / windowSec) * 60.0).toInt().coerceIn(40, 225)
        } else 0
    }

    private fun checkMidnightRollover() {
        val nowKey = currentDateKey()
        if (nowKey != todayKey) {
            val finishedKey = todayKey
            val finishedSteps = todaySteps
            val finishedActive = todayActiveSec
            scope.launch {
                db.dailyStepsDao().upsert(buildEntity(finishedKey, finishedSteps, finishedActive))
            }
            todayKey = nowKey
            todaySteps = 0
            todayActiveSec = 0
            imuDetector.reset()
            hwTimestamps.clear()
            prefs.hwStepDateKey = nowKey
            publishState()
        }
    }

    private fun buildEntity(dateKey: String, steps: Int, activeSec: Int): DailyStepsEntity {
        val stride = prefs.current.calibratedStrideMeters(isRunning = false)
        val distM = steps * stride
        val kcal = steps * (prefs.current.weightKg.coerceIn(30f, 200f) * 0.00055)
        return DailyStepsEntity(
            dateKey = dateKey,
            steps = steps,
            distanceMeters = distM,
            caloriesKcal = kcal,
            activeSeconds = activeSec,
            goalSteps = prefs.current.dailyStepsGoal,
            sensorSource = if (usingHardware) "HARDWARE" else "IMU",
            updatedAtMs = System.currentTimeMillis()
        )
    }

    private suspend fun persistToday(force: Boolean) {
        if (!force && todaySteps <= 0) return
        db.dailyStepsDao().upsert(buildEntity(todayKey, todaySteps, todayActiveSec))
    }

    private fun publishState() {
        val entity = buildEntity(todayKey, todaySteps, todayActiveSec)
        PedometerStateHolder.update {
            it.copy(
                dateKey = todayKey,
                steps = entity.steps,
                distanceMeters = entity.distanceMeters,
                caloriesKcal = entity.caloriesKcal,
                activeSeconds = entity.activeSeconds,
                cadenceSpm = currentCadence,
                goalSteps = entity.goalSteps,
                sensorSource = entity.sensorSource,
                isPaused = prefs.pedometerPaused,
                isRunning = true,
                suppressedShakes = imuDetector.suppressedShakeEvents
            )
        }
    }

    private fun buildNotification(): Notification {
        val s = prefs.current
        val isFa = s.isFa
        val entity = buildEntity(todayKey, todaySteps, todayActiveSec)
        val goal = s.dailyStepsGoal.coerceAtLeast(1000)
        val pct = ((todaySteps.toFloat() / goal) * 100f).toInt().coerceIn(0, 100)

        val openPi = PendingIntent.getActivity(
            this, 5001,
            Intent(this, MainActivity::class.java).apply {
                action = "com.rsrunning.app.ACTION_OPEN_STEPS"
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isFa) {
            "$todaySteps قدم امروز • $pct%" + if (prefs.pedometerPaused) " (متوقف)" else ""
        } else {
            "$todaySteps steps today • $pct%" + if (prefs.pedometerPaused) " (Paused)" else ""
        }
        val text = "${FormatUtils.formatDistanceWithUnit(entity.distanceMeters, s.unitSystem, 2)}  •  ${FormatUtils.formatCalories(entity.caloriesKcal)}"

        return NotificationCompat.Builder(this, NotificationChannels.TRACKING)
            .setSmallIcon(R.drawable.ic_notif_run)
            .setContentTitle(title)
            .setContentText(text)
            .setProgress(goal, todaySteps.coerceAtMost(goal), false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openPi)
            .build()
    }

    private fun updateNotificationIfEnabled() {
        if (!prefs.current.pedometerNotifEnabled) return
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, buildNotification())
    }

    private fun postGoalNotification(goal: Int) {
        val isFa = prefs.current.isFa
        val notif = NotificationCompat.Builder(this, NotificationChannels.SPLITS)
            .setSmallIcon(R.drawable.ic_notif_run)
            .setContentTitle(if (isFa) "تبریک! هدف قدم امروز تکمیل شد" else "Daily Step Goal Reached!")
            .setContentText(if (isFa) "شما به $goal قدم در روز رسیدید. عالی بود!" else "You hit $goal steps today. Incredible consistency!")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_GOAL_ID, notif)
    }

    override fun onBind(intent: Intent): IBinder? {
        super.onBind(intent)
        return null
    }

    override fun onDestroy() {
        unregisterSensors()
        val finalKey = todayKey
        val finalSteps = todaySteps
        val finalActive = todayActiveSec
        CoroutineScope(Dispatchers.IO).launch {
            if (finalSteps > 0 && finalKey.isNotBlank()) {
                runCatching { db.dailyStepsDao().upsert(buildEntity(finalKey, finalSteps, finalActive)) }
            }
        }
        scope.cancel()
        super.onDestroy()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    companion object {
        const val ACTION_START = "com.rsrunning.app.STEP_START"
        const val ACTION_PAUSE = "com.rsrunning.app.STEP_PAUSE"
        const val ACTION_RESUME = "com.rsrunning.app.STEP_RESUME"
        const val ACTION_RESET_TODAY = "com.rsrunning.app.STEP_RESET"
        const val ACTION_STOP = "com.rsrunning.app.STEP_STOP"

        private const val NOTIF_ID = 2301
        private const val NOTIF_GOAL_ID = 2302

        fun currentDateKey(timeMs: Long = System.currentTimeMillis()): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(timeMs))

        fun start(context: Context) {
            runCatching {
                val intent = Intent(context, PedometerService::class.java).apply { action = ACTION_START }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun sendAction(context: Context, action: String) {
            runCatching {
                val intent = Intent(context, PedometerService::class.java).apply { this.action = action }
                context.startService(intent)
            }
        }
    }
}
