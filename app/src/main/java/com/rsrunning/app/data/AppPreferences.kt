package com.rsrunning.app.data

import android.content.Context
import android.content.SharedPreferences
import com.rsrunning.app.domain.GlassTheme
import com.rsrunning.app.domain.GpsProfile
import com.rsrunning.app.domain.PerfMode
import com.rsrunning.app.domain.UnitSystem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class UserSettings(
    val userName: String = "Athlete",
    val weightKg: Float = 72f,
    val heightCm: Int = 176,
    val language: String = "en", // "en" or "fa"
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    val glassTheme: GlassTheme = GlassTheme.SLATE_QUARTZ,
    val perfMode: PerfMode = PerfMode.AUTO,
    val gpsProfile: GpsProfile = GpsProfile.ULTRA,
    val autoPauseEnabled: Boolean = true,
    val audioCoachEnabled: Boolean = true,
    val splitIntervalKm: Float = 1.0f,
    val weeklyGoalKm: Float = 30.0f,
    val monthlyGoalKm: Float = 100.0f,
    val dailyStepsGoal: Int = 8000,
    val reminderEnabled: Boolean = true,
    val reminderHour: Int = 18,
    val reminderMinute: Int = 30,
    val demoModeEnabled: Boolean = false,
    val hapticSplits: Boolean = true
) {
    val isFa: Boolean get() = language == "fa"
}

class AppPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("rs_running_prefs", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<UserSettings> = _settings.asStateFlow()

    val current: UserSettings get() = _settings.value

    private fun loadSettings(): UserSettings = UserSettings(
        userName = prefs.getString("user_name", "Athlete") ?: "Athlete",
        weightKg = prefs.getFloat("weight_kg", 72f),
        heightCm = prefs.getInt("height_cm", 176),
        language = prefs.getString("language", "en") ?: "en",
        unitSystem = UnitSystem.fromId(prefs.getString("unit_system", "METRIC") ?: "METRIC"),
        glassTheme = GlassTheme.fromId(prefs.getString("glass_theme", "SLATE") ?: "SLATE"),
        perfMode = PerfMode.fromId(prefs.getString("perf_mode", "AUTO") ?: "AUTO"),
        gpsProfile = GpsProfile.fromId(prefs.getString("gps_profile", "ULTRA") ?: "ULTRA"),
        autoPauseEnabled = prefs.getBoolean("auto_pause", true),
        audioCoachEnabled = prefs.getBoolean("audio_coach", true),
        splitIntervalKm = prefs.getFloat("split_interval_km", 1.0f),
        weeklyGoalKm = prefs.getFloat("weekly_goal_km", 30.0f),
        monthlyGoalKm = prefs.getFloat("monthly_goal_km", 100.0f),
        dailyStepsGoal = prefs.getInt("daily_steps_goal", 8000),
        reminderEnabled = prefs.getBoolean("reminder_enabled", true),
        reminderHour = prefs.getInt("reminder_hour", 18),
        reminderMinute = prefs.getInt("reminder_minute", 30),
        demoModeEnabled = prefs.getBoolean("demo_mode", false),
        hapticSplits = prefs.getBoolean("haptic_splits", true)
    )

    fun update(transform: (UserSettings) -> UserSettings) {
        val next = transform(_settings.value)
        prefs.edit()
            .putString("user_name", next.userName)
            .putFloat("weight_kg", next.weightKg)
            .putInt("height_cm", next.heightCm)
            .putString("language", next.language)
            .putString("unit_system", next.unitSystem.id)
            .putString("glass_theme", next.glassTheme.id)
            .putString("perf_mode", next.perfMode.id)
            .putString("gps_profile", next.gpsProfile.id)
            .putBoolean("auto_pause", next.autoPauseEnabled)
            .putBoolean("audio_coach", next.audioCoachEnabled)
            .putFloat("split_interval_km", next.splitIntervalKm)
            .putFloat("weekly_goal_km", next.weeklyGoalKm)
            .putFloat("monthly_goal_km", next.monthlyGoalKm)
            .putInt("daily_steps_goal", next.dailyStepsGoal)
            .putBoolean("reminder_enabled", next.reminderEnabled)
            .putInt("reminder_hour", next.reminderHour)
            .putInt("reminder_minute", next.reminderMinute)
            .putBoolean("demo_mode", next.demoModeEnabled)
            .putBoolean("haptic_splits", next.hapticSplits)
            .apply()
        _settings.value = next
    }

    var isSeeded: Boolean
        get() = prefs.getBoolean("sample_seeded_v1", false)
        set(value) { prefs.edit().putBoolean("sample_seeded_v1", value).apply() }

    // Cached widget snapshot for instant zero-lag RemoteViews rendering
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
        weekGoalMeters = prefs.getFloat("w_week_goal_m", 30_000f).toDouble(),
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
