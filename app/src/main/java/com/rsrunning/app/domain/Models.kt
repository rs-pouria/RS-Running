package com.rsrunning.app.domain

enum class ActivityType(
    val id: String,
    val labelEn: String,
    val labelFa: String,
    val maxRealisticSpeedMps: Double,
    val minMoveSpeedMps: Double,
    val metBase: Double
) {
    RUN("RUN", "Running", "دویدن", 10.5, 0.75, 9.8),
    WALK("WALK", "Walking", "پیاده‌روی", 4.2, 0.45, 3.8),
    TRAIL("TRAIL", "Trail Run", "تریل رانینگ", 8.5, 0.65, 10.6),
    HIKE("HIKE", "Hiking", "کوهپیمایی", 4.8, 0.40, 6.2),
    CYCLE("CYCLE", "Cycling", "دوچرخه‌سواری", 26.0, 1.10, 7.5);

    fun label(isFa: Boolean): String = if (isFa) labelFa else labelEn

    companion object {
        fun fromId(id: String): ActivityType = entries.firstOrNull { it.id == id } ?: RUN
    }
}

enum class GlassTheme(val id: String, val labelEn: String, val labelFa: String) {
    SLATE_QUARTZ("SLATE", "Slate Quartz", "کوارتز دودی"),
    MIDNIGHT_OBSIDIAN("OBSIDIAN", "Midnight Obsidian", "ابسیدین شب"),
    ALPINE_FROST("FROST", "Alpine Frost", "یخ آلپ"),
    CARBON_GOLD("CARBON", "Carbon Gold", "کربن طلایی");

    fun label(isFa: Boolean): String = if (isFa) labelFa else labelEn

    companion object {
        fun fromId(id: String): GlassTheme = entries.firstOrNull { it.id == id } ?: SLATE_QUARTZ
    }
}

enum class GpsProfile(
    val id: String,
    val labelEn: String,
    val labelFa: String,
    val intervalMs: Long,
    val minDistanceM: Float,
    val maxAccuracyM: Float
) {
    ULTRA("ULTRA", "Ultra Precise (1s)", "فوق‌دقیق (۱ ثانیه)", 1000L, 1.5f, 25f),
    BALANCED("BALANCED", "Balanced (2s)", "متعادل (۲ ثانیه)", 2000L, 3.0f, 35f),
    ECO("ECO", "Eco Battery (4s)", "کم‌مصرف (۴ ثانیه)", 4000L, 5.0f, 45f);

    fun label(isFa: Boolean): String = if (isFa) labelFa else labelEn

    companion object {
        fun fromId(id: String): GpsProfile = entries.firstOrNull { it.id == id } ?: ULTRA
    }
}

enum class PerfMode(val id: String, val labelEn: String, val labelFa: String) {
    AUTO("AUTO", "Auto (Recommended)", "خودکار (پیشنهادی)"),
    QUALITY("QUALITY", "Max Liquid Glass", "حداکثر شیشه مایع"),
    BATTERY("BATTERY", "Smooth Battery Saver", "روان و کم‌مصرف");

    fun label(isFa: Boolean): String = if (isFa) labelFa else labelEn

    companion object {
        fun fromId(id: String): PerfMode = entries.firstOrNull { it.id == id } ?: AUTO
    }
}

enum class UnitSystem(val id: String) {
    METRIC("METRIC"),
    IMPERIAL("IMPERIAL");

    val isImperial: Boolean get() = this == IMPERIAL
    val distanceUnit: String get() = if (isImperial) "mi" else "km"
    val paceUnit: String get() = if (isImperial) "/mi" else "/km"
    val elevUnit: String get() = if (isImperial) "ft" else "m"

    companion object {
        fun fromId(id: String): UnitSystem = if (id == "IMPERIAL") IMPERIAL else METRIC
    }
}

enum class TrackingStatus {
    IDLE,
    TRACKING,
    PAUSED,
    AUTO_PAUSED
}

data class RouteLatLon(
    val lat: Double,
    val lon: Double,
    val altM: Double = 0.0,
    val paceSecPerKm: Double = 0.0,
    val timeOffsetSec: Long = 0L
)

data class LiveSplit(
    val index: Int,
    val distanceM: Double,
    val durationMs: Long,
    val paceSecPerKm: Double,
    val elevationDiffM: Double,
    val avgCadenceSpm: Int
)

data class LiveTrackingState(
    val status: TrackingStatus = TrackingStatus.IDLE,
    val activityType: ActivityType = ActivityType.RUN,
    val isIndoorMode: Boolean = false,
    val hasGpsFix: Boolean = false,
    val startTimeMs: Long = 0L,
    val movingDurationMs: Long = 0L,
    val elapsedDurationMs: Long = 0L,
    val distanceMeters: Double = 0.0,
    val currentPaceSecPerKm: Double = 0.0,
    val avgPaceSecPerKm: Double = 0.0,
    val bestPaceSecPerKm: Double = 0.0,
    val currentSpeedMps: Double = 0.0,
    val caloriesKcal: Double = 0.0,
    val elevationGainM: Double = 0.0,
    val elevationLossM: Double = 0.0,
    val currentAltitudeM: Double = 0.0,
    val currentGradePct: Double = 0.0,
    val steps: Int = 0,
    val cadenceSpm: Int = 0,
    val strideLengthM: Double = 0.0,
    val headingDeg: Float = 0f,
    val satellitesUsed: Int = 0,
    val satellitesVisible: Int = 0,
    val gpsAccuracyM: Float = 0f,
    val currentLat: Double? = null,
    val currentLon: Double? = null,
    val routePoints: List<RouteLatLon> = emptyList(),
    val splits: List<LiveSplit> = emptyList(),
    val isPrPace: Boolean = false,
    val weatherTempC: Int? = null,
    val gpsConfidencePct: Int = 0,
    val rejectedSpikes: Int = 0,
    val activeIntervalPresetId: String? = null,
    val intervalStepIndex: Int = 0,
    val intervalTotalSteps: Int = 0,
    val intervalRemainingSec: Int = 0,
    val intervalLabelEn: String = "",
    val intervalLabelFa: String = "",
    val intervalPhaseType: IntervalPhaseType? = null
)

data class Achievement(
    val id: String,
    val titleEn: String,
    val titleFa: String,
    val descEn: String,
    val descFa: String,
    val unlocked: Boolean,
    val progress: Float
)

data class DashboardStats(
    val weekDistanceMeters: Double = 0.0,
    val weekGoalMeters: Double = 30_000.0,
    val weekRunsCount: Int = 0,
    val weekDurationMs: Long = 0L,
    val weekCalories: Double = 0.0,
    val monthDistanceMeters: Double = 0.0,
    val monthGoalMeters: Double = 100_000.0,
    val totalDistanceMeters: Double = 0.0,
    val totalDurationMs: Long = 0L,
    val totalActivities: Int = 0,
    val totalElevationM: Double = 0.0,
    val todaySteps: Int = 0,
    val dailyStepsGoal: Int = 8000,
    val streakDays: Int = 0,
    val longestStreakDays: Int = 0,
    val weeklyDailyMeters: List<Double> = List(7) { 0.0 },
    val progressPercent: Int = 0
)

data class AppNotificationItem(
    val id: String,
    val titleEn: String,
    val titleFa: String,
    val bodyEn: String,
    val bodyFa: String,
    val timestampMs: Long,
    val type: String // PR, STREAK, SPLIT, GOAL, SYSTEM
)
