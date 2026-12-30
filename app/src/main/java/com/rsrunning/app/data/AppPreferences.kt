package com.rsrunning.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.rsrunning.app.domain.GlassTheme
import com.rsrunning.app.domain.GpsProfile
import com.rsrunning.app.domain.PerfMode
import com.rsrunning.app.domain.UnitSystem
import com.rsrunning.app.tracking.StepSensitivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.util.Locale

private const val LEGACY_PREFS_NAME = "rs_running_prefs"

private val Context.rsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "rs_running_settings",
    produceMigrations = { context ->
        listOf(SharedPreferencesMigration(context, LEGACY_PREFS_NAME))
    }
)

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

/**
 * Local settings & runtime state backed by Jetpack DataStore (Preferences) with automatic
 * one-time migration from legacy SharedPreferences ("rs_running_prefs").
 *
 * Exposes synchronous cached snapshots for Widgets, Receivers, and Services while persisting
 * asynchronously on IO via DataStore transactions.
 */
class AppPreferences(context: Context) {
    private val appContext = context.applicationContext
    private val dataStore = appContext.rsDataStore
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var cachedPrefs: Preferences = runBlocking(Dispatchers.IO) { dataStore.data.first() }

    private val _settings = MutableStateFlow(parseSettings(cachedPrefs))
    val settings: StateFlow<UserSettings> = _settings.asStateFlow()

    val current: UserSettings get() = _settings.value

    init {
        ioScope.launch {
            dataStore.data.collect { prefs ->
                cachedPrefs = prefs
                _settings.value = parseSettings(prefs)
            }
        }
    }

    private fun parseSettings(p: Preferences): UserSettings {
        val deviceIsFa = Locale.getDefault().language.equals("fa", ignoreCase = true)
        val defaults = UserSettings(language = if (deviceIsFa) "fa" else "en")
        return defaults.copy(
            userName = p[Keys.USER_NAME] ?: defaults.userName,
            weightKg = p[Keys.WEIGHT_KG] ?: defaults.weightKg,
            heightCm = p[Keys.HEIGHT_CM] ?: defaults.heightCm,
            language = p[Keys.LANGUAGE] ?: defaults.language,
            unitSystem = UnitSystem.fromId(p[Keys.UNIT_SYSTEM] ?: defaults.unitSystem.id),
            glassTheme = GlassTheme.fromId(p[Keys.GLASS_THEME] ?: defaults.glassTheme.id),
            mapStyle = MapStyle.fromId(p[Keys.MAP_STYLE] ?: defaults.mapStyle.id),
            perfMode = PerfMode.fromId(p[Keys.PERF_MODE] ?: defaults.perfMode.id),
            gpsProfile = GpsProfile.fromId(p[Keys.GPS_PROFILE] ?: defaults.gpsProfile.id)
        ).let { applyTrackingAndGoalPrefs(it, p) }
    }

    private fun applyTrackingAndGoalPrefs(base: UserSettings, p: Preferences): UserSettings = base.copy(
        autoPauseEnabled = p[Keys.AUTO_PAUSE] ?: base.autoPauseEnabled,
        audioCoachEnabled = p[Keys.AUDIO_COACH] ?: base.audioCoachEnabled,
        splitIntervalKm = p[Keys.SPLIT_INTERVAL_KM] ?: base.splitIntervalKm,
        weeklyGoalKm = p[Keys.WEEKLY_GOAL_KM] ?: base.weeklyGoalKm,
        monthlyGoalKm = p[Keys.MONTHLY_GOAL_KM] ?: base.monthlyGoalKm,
        dailyStepsGoal = p[Keys.DAILY_STEPS_GOAL] ?: base.dailyStepsGoal,
        stepSensitivity = StepSensitivity.fromId(p[Keys.STEP_SENSITIVITY] ?: base.stepSensitivity.id),
        pedometerEnabled = p[Keys.PEDOMETER_ENABLED] ?: base.pedometerEnabled,
        pedometerNotifEnabled = p[Keys.PEDOMETER_NOTIF_ENABLED] ?: base.pedometerNotifEnabled,
        strideCalibrationFactor = p[Keys.STRIDE_CALIB] ?: base.strideCalibrationFactor,
        reminderEnabled = p[Keys.REMINDER_ENABLED] ?: base.reminderEnabled,
        reminderHour = p[Keys.REMINDER_HOUR] ?: base.reminderHour,
        reminderMinute = p[Keys.REMINDER_MINUTE] ?: base.reminderMinute,
        indoorSensorMode = p[Keys.INDOOR_SENSOR_MODE] ?: base.indoorSensorMode,
        hapticSplits = p[Keys.HAPTIC_SPLITS] ?: base.hapticSplits,
        onboardingDone = p[Keys.ONBOARDING_DONE] ?: base.onboardingDone
    )

    fun update(transform: (UserSettings) -> UserSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        ioScope.launch {
            dataStore.edit { e ->
                e[Keys.USER_NAME] = next.userName
                e[Keys.WEIGHT_KG] = next.weightKg
                e[Keys.HEIGHT_CM] = next.heightCm
                e[Keys.LANGUAGE] = next.language
                e[Keys.UNIT_SYSTEM] = next.unitSystem.id
                e[Keys.GLASS_THEME] = next.glassTheme.id
                e[Keys.MAP_STYLE] = next.mapStyle.id
                e[Keys.PERF_MODE] = next.perfMode.id
                e[Keys.GPS_PROFILE] = next.gpsProfile.id
                e[Keys.AUTO_PAUSE] = next.autoPauseEnabled
                e[Keys.AUDIO_COACH] = next.audioCoachEnabled
                e[Keys.SPLIT_INTERVAL_KM] = next.splitIntervalKm
                e[Keys.WEEKLY_GOAL_KM] = next.weeklyGoalKm
                e[Keys.MONTHLY_GOAL_KM] = next.monthlyGoalKm
                e[Keys.DAILY_STEPS_GOAL] = next.dailyStepsGoal
                e[Keys.STEP_SENSITIVITY] = next.stepSensitivity.id
                e[Keys.PEDOMETER_ENABLED] = next.pedometerEnabled
                e[Keys.PEDOMETER_NOTIF_ENABLED] = next.pedometerNotifEnabled
                e[Keys.STRIDE_CALIB] = next.strideCalibrationFactor
                e[Keys.REMINDER_ENABLED] = next.reminderEnabled
                e[Keys.REMINDER_HOUR] = next.reminderHour
                e[Keys.REMINDER_MINUTE] = next.reminderMinute
                e[Keys.INDOOR_SENSOR_MODE] = next.indoorSensorMode
                e[Keys.HAPTIC_SPLITS] = next.hapticSplits
                e[Keys.ONBOARDING_DONE] = next.onboardingDone
            }
        }
    }

    var hwStepDateKey: String
        get() = cachedPrefs[Keys.HW_STEP_DATE] ?: ""
        set(value) { editAsync { it[Keys.HW_STEP_DATE] = value } }

    var hwStepLastRaw: Long
        get() = cachedPrefs[Keys.HW_STEP_LAST_RAW] ?: -1L
        set(value) { editAsync { it[Keys.HW_STEP_LAST_RAW] = value } }

    var pedometerPaused: Boolean
        get() = cachedPrefs[Keys.PEDOMETER_PAUSED] ?: false
        set(value) { editAsync { it[Keys.PEDOMETER_PAUSED] = value } }

    var goalCelebratedDate: String
        get() = cachedPrefs[Keys.GOAL_CELEBRATED_DATE] ?: ""
        set(value) { editAsync { it[Keys.GOAL_CELEBRATED_DATE] = value } }

    var autoBackupFolderUri: String
        get() = cachedPrefs[Keys.AUTO_BACKUP_FOLDER_URI] ?: ""
        set(value) { editAsync { it[Keys.AUTO_BACKUP_FOLDER_URI] = value } }

    var missingFaTtsNotified: Boolean
        get() = cachedPrefs[Keys.MISSING_FA_TTS_NOTIFIED] ?: false
        set(value) { editAsync { it[Keys.MISSING_FA_TTS_NOTIFIED] = value } }

    var legacySamplesPurged: Boolean
        get() = cachedPrefs[Keys.LEGACY_SAMPLES_PURGED] ?: false
        set(value) { editAsync { it[Keys.LEGACY_SAMPLES_PURGED] = value } }

    fun saveWidgetSnapshot(
        weekDistanceMeters: Double,
        weekGoalMeters: Double,
        streakDays: Int,
        weekRuns: Int,
        todaySteps: Int
    ) {
        editAsync { e ->
            e[Keys.W_WEEK_DIST_M] = weekDistanceMeters.toFloat()
            e[Keys.W_WEEK_GOAL_M] = weekGoalMeters.toFloat()
            e[Keys.W_STREAK_DAYS] = streakDays
            e[Keys.W_WEEK_RUNS] = weekRuns
            e[Keys.W_TODAY_STEPS] = todaySteps
        }
    }

    fun readWidgetSnapshot(): WidgetSnapshot {
        val p = cachedPrefs
        return WidgetSnapshot(
            weekDistanceMeters = (p[Keys.W_WEEK_DIST_M] ?: 0f).toDouble(),
            weekGoalMeters = (p[Keys.W_WEEK_GOAL_M] ?: 25_000f).toDouble(),
            streakDays = p[Keys.W_STREAK_DAYS] ?: 0,
            weekRuns = p[Keys.W_WEEK_RUNS] ?: 0,
            todaySteps = p[Keys.W_TODAY_STEPS] ?: 0,
            unitSystem = UnitSystem.fromId(p[Keys.UNIT_SYSTEM] ?: "METRIC"),
            isFa = (p[Keys.LANGUAGE] ?: "en") == "fa"
        )
    }

    private fun editAsync(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        val updated = cachedPrefs.toMutablePreferences().apply(block)
        cachedPrefs = updated.toPreferences()
        ioScope.launch {
            dataStore.edit { block(it) }
        }
    }

    private object Keys {
        val USER_NAME = stringPreferencesKey("user_name")
        val WEIGHT_KG = floatPreferencesKey("weight_kg")
        val HEIGHT_CM = intPreferencesKey("height_cm")
        val LANGUAGE = stringPreferencesKey("language")
        val UNIT_SYSTEM = stringPreferencesKey("unit_system")
        val GLASS_THEME = stringPreferencesKey("glass_theme")
        val MAP_STYLE = stringPreferencesKey("map_style")
        val PERF_MODE = stringPreferencesKey("perf_mode")
        val GPS_PROFILE = stringPreferencesKey("gps_profile")
        val AUTO_PAUSE = booleanPreferencesKey("auto_pause")
        val AUDIO_COACH = booleanPreferencesKey("audio_coach")
        val SPLIT_INTERVAL_KM = floatPreferencesKey("split_interval_km")
        val WEEKLY_GOAL_KM = floatPreferencesKey("weekly_goal_km")
        val MONTHLY_GOAL_KM = floatPreferencesKey("monthly_goal_km")
        val DAILY_STEPS_GOAL = intPreferencesKey("daily_steps_goal")
        val STEP_SENSITIVITY = stringPreferencesKey("step_sensitivity")
        val PEDOMETER_ENABLED = booleanPreferencesKey("pedometer_enabled")
        val PEDOMETER_NOTIF_ENABLED = booleanPreferencesKey("pedometer_notif_enabled")
        val STRIDE_CALIB = floatPreferencesKey("stride_calib")
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val INDOOR_SENSOR_MODE = booleanPreferencesKey("indoor_sensor_mode")
        val HAPTIC_SPLITS = booleanPreferencesKey("haptic_splits")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done_v2")

        val HW_STEP_DATE = stringPreferencesKey("hw_step_date")
        val HW_STEP_LAST_RAW = longPreferencesKey("hw_step_last_raw")
        val PEDOMETER_PAUSED = booleanPreferencesKey("pedometer_paused")
        val GOAL_CELEBRATED_DATE = stringPreferencesKey("goal_celebrated_date")
        val AUTO_BACKUP_FOLDER_URI = stringPreferencesKey("auto_backup_folder_uri")
        val MISSING_FA_TTS_NOTIFIED = booleanPreferencesKey("missing_fa_tts_notified")
        val LEGACY_SAMPLES_PURGED = booleanPreferencesKey("legacy_samples_purged_v2")

        val W_WEEK_DIST_M = floatPreferencesKey("w_week_dist_m")
        val W_WEEK_GOAL_M = floatPreferencesKey("w_week_goal_m")
        val W_STREAK_DAYS = intPreferencesKey("w_streak_days")
        val W_WEEK_RUNS = intPreferencesKey("w_week_runs")
        val W_TODAY_STEPS = intPreferencesKey("w_today_steps")
    }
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
