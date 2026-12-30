package com.rsrunning.app.data

import android.content.Context
import android.content.SharedPreferences
import com.rsrunning.app.domain.GlassTheme
import com.rsrunning.app.domain.GpsProfile
import com.rsrunning.app.domain.PerfMode
import com.rsrunning.app.domain.UnitSystem
import com.rsrunning.app.tracking.StepSensitivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

enum class MapStyle(val id: String, val labelEn: String, val labelFa: String) {
    SLATE_DARK("SLATE_DARK", "Dark Glass", "شیشه تاریک"),
    CLASSIC("CLASSIC", "Street Classic", "نقشه استاندارد"),
    TOPO("TOPO", "Topo Trail", "توپوگرافی کوهستان");

    fun label(isFa: Boolean): String = if (isFa) labelFa else labelEn

    companion object {
        fun fromId(id: String): MapStyle = entries.firstOrNull { it.id == id } ?: SLATE_DARK
    }
}

data class UserSettings(
    val userName: String = "",
    val weightKg: Float = 72f,
    val heightCm: Int = 176,
    val language: String = "fa",
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    val glassTheme: GlassTheme = GlassTheme.SLATE_QUARTZ,
    val mapStyle: MapStyle = MapStyle.SLATE_DARK,
    val perfMode: PerfMode = PerfMode.AUTO,
    val gpsProfile: GpsProfile = GpsProfile.ULTRA,
    val autoPauseEnabled: Boolean = true,
    val audioCoachEnabled: Boolean = true,
    val splitIntervalKm: Float = 1.0f,
    val weeklyGoalKm: Float = 25.0f,
    val monthlyGoalKm: Float = 100.0f,
    val dailyStepsGoal: Int = 8000,
    val stepSensitivity: StepSensitivity = StepSensitivity.BALANCED,
    val pedometerEnabled: Boolean = true,
    val pedometerNotifEnabled: Boolean = true,
    val strideCalibrationFactor: Float = 1.0f,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 18,
    val reminderMinute: Int = 30,
    val indoorSensorMode: Boolean = false,
    val hapticSplits: Boolean = true,
    val onboardingDone: Boolean = false
) {
    val isFa: Boolean get() = language == "fa"
    fun displayName(): String = userName.ifBlank { if (isFa) "ورزشکار" else "Athlete" }
    fun calibratedStrideMeters(isRunning: Boolean = false): Double {
        val base = (heightCm.coerceIn(130, 220) / 100.0) * (if (isRunning) 0.56 else 0.415)
        return (base * strideCalibrationFactor.coerceIn(0.75f, 1.35f)).coerceIn(0.45, 1.65)
    }
}

class AppPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("rs_running_prefs", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<UserSettings> = _settings.asStateFlow()

    val current: UserSettings get() = _settings.value

    private fun loadSettings(): UserSettings {
        val deviceIsFa = Locale.getDefault().language.equals("fa", ignoreCase = true)
        return UserSettings(
            userName = prefs.getString("user_name", "") ?: "",
            weightKg = prefs.getFloat("weight_kg", 72f),
            heightCm = prefs.getInt("height_cm", 176),
            language = prefs.getString("language", if (deviceIsFa) "fa" else "en") ?: "en",
            unitSystem = UnitSystem.fromId(prefs.getString("unit_system", "METRIC") ?: "METRIC"),
            glassTheme = GlassTheme.fromId(prefs.getString("glass_theme", "SLATE") ?: "SLATE"),
            mapStyle = MapStyle.fromId(prefs.getString("map_style", "SLATE_DARK") ?: "SLATE_DARK"),
            perfMode = PerfMode.fromId(prefs.getString("perf_mode", "AUTO") ?: "AUTO"),
            gpsProfile = GpsProfile.fromId(prefs.getString("gps_profile", "ULTRA") ?: "ULTRA"),
            autoPauseEnabled = prefs.getBoolean("auto_pause", true),
            audioCoachEnabled = prefs.getBoolean("audio_coach", true),
            splitIntervalKm = prefs.getFloat("split_interval_km", 1.0f),
            weeklyGoalKm = prefs.getFloat("weekly_goal_km", 25.0f),
            monthlyGoalKm = prefs.getFloat("monthly_goal_km", 100.0f),
            dailyStepsGoal = prefs.getInt("daily_steps_goal", 8000),
            stepSensitivity = StepSensitivity.fromId(prefs.getString("step_sensitivity", "BALANCED") ?: "BALANCED"),
            pedometerEnabled = prefs.getBoolean("pedometer_enabled", true),
            pedometerNotifEnabled = prefs.getBoolean("pedometer_notif_enabled", true),
            strideCalibrationFactor = prefs.getFloat("stride_calib", 1.0f),
            reminderEnabled = prefs.getBoolean("reminder_enabled", false),
            reminderHour = prefs.getInt("reminder_hour", 18),
            reminderMinute = prefs.getInt("reminder_minute", 30),
            indoorSensorMode = prefs.getBoolean("indoor_sensor_mode", false),
            hapticSplits = prefs.getBoolean("haptic_splits", true),
            onboardingDone = prefs.getBoolean("onboarding_done_v2", false)
        )
    }

    fun update(transform: (UserSettings) -> UserSettings) {
        val next = transform(_settings.value)
        prefs.edit()
            .putString("user_name", next.userName)
            .putFloat("weight_kg", next.weightKg)
            .putInt("height_cm", next.heightCm)
            .putString("language", next.language)
            .putString("unit_system", next.unitSystem.id)
            .putString("glass_theme", next.glassTheme.id)
            .putString("map_style", next.mapStyle.id)
            .putString("perf_mode", next.perfMode.id)
            .putString("gps_profile", next.gpsProfile.id)
            .putBoolean("auto_pause", next.autoPauseEnabled)
            .putBoolean("audio_coach", next.audioCoachEnabled)
            .putFloat("split_interval_km", next.splitIntervalKm)
            .putFloat("weekly_goal_km", next.weeklyGoalKm)
            .putFloat("monthly_goal_km", next.monthlyGoalKm)
            .putInt("daily_steps_goal", next.dailyStepsGoal)
            .putString("step_sensitivity", next.stepSensitivity.id)
            .putBoolean("pedometer_enabled", next.pedometerEnabled)
            .putBoolean("pedometer_notif_enabled", next.pedometerNotifEnabled)
            .putFloat("stride_calib", next.strideCalibrationFactor)
            .putBoolean("reminder_enabled", next.reminderEnabled)
            .putInt("reminder_hour", next.reminderHour)
            .putInt("reminder_minute", next.reminderMinute)
            .putBoolean("indoor_sensor_mode", next.indoorSensorMode)
            .putBoolean("haptic_splits", next.hapticSplits)
            .putBoolean("onboarding_done_v2", next.onboardingDone)
            .apply()
        _settings.value = next
    }

    // Persistent hardware TYPE_STEP_COUNTER baseline guarding against reboot & midnight rollover!
    var hwStepDateKey: String
        get() = prefs.getString("hw_step_date", "") ?: ""
        set(value) { prefs.edit().putString("hw_step_date", value).apply() }

    var hwStepLastRaw: Long
        get() = prefs.getLong("hw_step_last_raw", -1L)
        set(value) { prefs.edit().putLong("hw_step_last_raw", value).apply() }

    var pedometerPaused: Boolean
        get() = prefs.getBoolean("pedometer_paused", false)
        set(value) { prefs.edit().putBoolean("pedometer_paused", value).apply() }

    var goalCelebratedDate: String
        get() = prefs.getString("goal_celebrated_date", "") ?: ""
        set(value) { prefs.edit().putString("goal_celebrated_date", value).apply() }

    var autoBackupFolderUri: String
        get() = prefs.getString("auto_backup_folder_uri", "") ?: ""
        set(value) { prefs.edit().putString("auto_backup_folder_uri", value).apply() }

    var missingFaTtsNotified: Boolean
        get() = prefs.getBoolean("missing_fa_tts_notified", false)
        set(value) { prefs.edit().putBoolean("missing_fa_tts_notified", value).apply() }

    var legacySamplesPurged: Boolean
        get() = prefs.getBoolean("legacy_samples_purged_v2", false)
        set(value) { prefs.edit().putBoolean("legacy_samples_purged_v2", value).apply() }

    fun saveWidgetSnapshot(
        weekDistanceMeters: Double,
        weekGoalMeters: Double,
        streakDays: Int,
        weekRuns: Int,
        todaySteps: Int
    ) {
        prefs.edit()
            .putFloat("w_week_dist_m", weekDistanceMeters.toFloat())
            .putFloat("w_week_goal_m", weekGoalMeters.toFloat())
            .putInt("w_streak_days", streakDays)
            .putInt("w_week_runs", weekRuns)
            .putInt("w_today_steps", todaySteps)
            .apply()
    }

    fun readWidgetSnapshot(): WidgetSnapshot = WidgetSnapshot(
        weekDistanceMeters = prefs.getFloat("w_week_dist_m", 0f).toDouble(),
        weekGoalMeters = prefs.getFloat("w_week_goal_m", 25_000f).toDouble(),
        streakDays = prefs.getInt("w_streak_days", 0),
        weekRuns = prefs.getInt("w_week_runs", 0),
        todaySteps = prefs.getInt("w_today_steps", 0),
        unitSystem = UnitSystem.fromId(prefs.getString("unit_system", "METRIC") ?: "METRIC"),
        isFa = (prefs.getString("language", "en") ?: "en") == "fa"
    )
}

data class WidgetSnapshot(
    val weekDistanceMeters: Double,
    val weekGoalMeters: Double,
    val streakDays: Int,
    val weekRuns: Int,
    val todaySteps: Int,
    val unitSystem: UnitSystem,
    val isFa: Boolean
)
