package com.rsrunning.app.tracking

import com.rsrunning.app.data.ActivityEntity
import com.rsrunning.app.domain.Achievement
import com.rsrunning.app.domain.ActivityType
import com.rsrunning.app.domain.DashboardStats
import java.util.Calendar
import kotlin.math.max

object MetricsCalculator {
    /**
     * MET-based calorie burn adjusted for activity type, current speed, and elevation grade.
     */
    fun caloriesForDelta(
        type: ActivityType,
        weightKg: Float,
        distanceDeltaM: Double,
        elevationGainDeltaM: Double,
        durationDeltaSec: Double
    ): Double {
        if (durationDeltaSec <= 0.0) return 0.0
        val w = weightKg.coerceIn(30f, 200f).toDouble()
        val speedMps = (distanceDeltaM / durationDeltaSec).coerceAtLeast(0.0)
        val met = when (type) {
            ActivityType.RUN, ActivityType.TRAIL -> {
                val base = if (speedMps > 0.5) (speedMps * 3.5).coerceIn(6.0, 18.0) else type.metBase
                if (type == ActivityType.TRAIL) base * 1.08 else base
            }
            ActivityType.WALK -> (2.5 + speedMps * 2.2).coerceIn(2.5, 6.5)
            ActivityType.HIKE -> (4.8 + speedMps * 2.4).coerceIn(4.5, 10.5)
            ActivityType.CYCLE -> (3.5 + speedMps * 1.05).coerceIn(3.5, 14.0)
        }
        val baseKcal = (met * 3.5 * w / 200.0) * (durationDeltaSec / 60.0)
        val climbBonus = (elevationGainDeltaM.coerceAtLeast(0.0) * w * 0.012)
        return (baseKcal + climbBonus).coerceAtLeast(0.0)
    }

    fun paceSecPerKm(distanceMeters: Double, durationMs: Long): Double {
        if (distanceMeters < 10.0 || durationMs < 1000L) return 0.0
        val sec = durationMs / 1000.0
        val km = distanceMeters / 1000.0
        return (sec / km).coerceIn(90.0, 3600.0)
    }

    fun computeDashboardStats(
        activities: List<ActivityEntity>,
        weeklyGoalKm: Float,
        monthlyGoalKm: Float,
        dailyStepsGoal: Int
    ): DashboardStats {
        val now = Calendar.getInstance()
        val weekStart = Calendar.getInstance().apply {
            firstDayOfWeek = Calendar.MONDAY
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis > now.timeInMillis) add(Calendar.DAY_OF_YEAR, -7)
        }.timeInMillis

        val monthStart = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val todayStart = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        var weekDist = 0.0
        var weekRuns = 0
        var weekDur = 0L
        var weekCal = 0.0
        var monthDist = 0.0
        var totalDist = 0.0
        var totalDur = 0L
        var totalElev = 0.0
        var todaySteps = 0
        val dailyMeters = MutableList(7) { 0.0 }
        val activeDays = mutableSetOf<Long>()

        activities.forEach { a ->
            totalDist += a.distanceMeters
            totalDur += a.movingDurationMs
            totalElev += a.elevationGainM

            val dayKey = dayEpoch(a.startTimeMs)
            activeDays.add(dayKey)

            if (a.startTimeMs >= weekStart) {
                weekDist += a.distanceMeters
                weekRuns++
                weekDur += a.movingDurationMs
                weekCal += a.caloriesKcal
                val idx = ((a.startTimeMs - weekStart) / 86_400_000L).toInt().coerceIn(0, 6)
                dailyMeters[idx] += a.distanceMeters
            }
            if (a.startTimeMs >= monthStart) {
                monthDist += a.distanceMeters
            }
            if (a.startTimeMs >= todayStart) {
                todaySteps += a.steps
            }
        }

        val (currentStreak, longestStreak) = computeStreaks(activeDays)
        val weekGoalM = (weeklyGoalKm * 1000.0).coerceAtLeast(1000.0)
        val monthGoalM = (monthlyGoalKm * 1000.0).coerceAtLeast(5000.0)
        val pct = ((weekDist / weekGoalM) * 100.0).toInt().coerceIn(0, 100)

        return DashboardStats(
            weekDistanceMeters = weekDist,
            weekGoalMeters = weekGoalM,
            weekRunsCount = weekRuns,
            weekDurationMs = weekDur,
            weekCalories = weekCal,
            monthDistanceMeters = monthDist,
            monthGoalMeters = monthGoalM,
            totalDistanceMeters = totalDist,
            totalDurationMs = totalDur,
            totalActivities = activities.size,
            totalElevationM = totalElev,
            todaySteps = todaySteps,
            dailyStepsGoal = dailyStepsGoal.coerceAtLeast(1000),
            streakDays = currentStreak,
            longestStreakDays = longestStreak,
            weeklyDailyMeters = dailyMeters,
            progressPercent = pct
        )
    }

    fun computeStreaks(activeDayEpochs: Set<Long>, todayEpoch: Long = dayEpoch(System.currentTimeMillis())): Pair<Int, Int> {
        if (activeDayEpochs.isEmpty()) return 0 to 0
        val sorted = activeDayEpochs.sorted()
        var longest = 1
        var run = 1
        for (i in 1 until sorted.size) {
            if (sorted[i] - sorted[i - 1] == 1L) {
                run++
                longest = max(longest, run)
            } else {
                run = 1
            }
        }
        // Current streak counts backwards from today or yesterday
        var cursor = if (activeDayEpochs.contains(todayEpoch)) todayEpoch
        else if (activeDayEpochs.contains(todayEpoch - 1L)) todayEpoch - 1L
        else return 0 to longest
        var current = 0
        while (activeDayEpochs.contains(cursor)) {
            current++
            cursor--
        }
        return current to longest
    }

    fun evaluateAchievements(activities: List<ActivityEntity>, stats: DashboardStats): List<Achievement> {
        val totalKm = stats.totalDistanceMeters / 1000.0
        val maxSingleKm = activities.maxOfOrNull { it.distanceMeters / 1000.0 } ?: 0.0
        val hasEarly = activities.any {
            val h = Calendar.getInstance().apply { timeInMillis = it.startTimeMs }.get(Calendar.HOUR_OF_DAY)
            h in 4..7
        }
        val hasNight = activities.any {
            val h = Calendar.getInstance().apply { timeInMillis = it.startTimeMs }.get(Calendar.HOUR_OF_DAY)
            h >= 20 || h <= 2
        }
        return listOf(
            Achievement("first", "First Stride", "اولین گام", "Complete your first local workout", "اولین تمرین خود را ثبت کنید", activities.isNotEmpty(), if (activities.isNotEmpty()) 1f else 0f),
            Achievement("5k", "5K Finisher", "پایان‌دهنده ۵K", "Cover 5 km in a single session", "۵ کیلومتر در یک جلسه", maxSingleKm >= 5.0, (maxSingleKm / 5.0).toFloat().coerceIn(0f, 1f)),
            Achievement("10k", "10K Club", "باشگاه ۱۰K", "Cover 10 km in a single session", "۱۰ کیلومتر در یک جلسه", maxSingleKm >= 10.0, (maxSingleKm / 10.0).toFloat().coerceIn(0f, 1f)),
            Achievement("streak7", "7-Day Flame", "شعله ۷ روزه", "Keep a 7-day active streak", "۷ روز پیاپی فعالیت", stats.longestStreakDays >= 7, (stats.longestStreakDays / 7f).coerceIn(0f, 1f)),
            Achievement("50km", "50 km Voyager", "مسافر ۵۰ کیلومتر", "Log 50 total kilometers", "ثبت مجموع ۵۰ کیلومتر", totalKm >= 50.0, (totalKm / 50.0).toFloat().coerceIn(0f, 1f)),
            Achievement("100km", "Century Runner", "دونده صد کیلومتری", "Log 100 total kilometers", "ثبت مجموع ۱۰۰ کیلومتر", totalKm >= 100.0, (totalKm / 100.0).toFloat().coerceIn(0f, 1f)),
            Achievement("climb", "Mountain Goat", "فاتح ارتفاع", "Gain 500 m total elevation", "صعود مجموع ۵۰۰ متر", stats.totalElevationM >= 500.0, (stats.totalElevationM / 500.0).toFloat().coerceIn(0f, 1f)),
            Achievement("early", "Early Bird", "سحرخیز", "Finish a morning session before 8 AM", "یک تمرین صبحگاهی قبل از ساعت ۸", hasEarly, if (hasEarly) 1f else 0f),
            Achievement("night", "Night Owl", "شب‌رو", "Complete a workout after 8 PM", "یک تمرین بعد از ساعت ۲۰", hasNight, if (hasNight) 1f else 0f)
        )
    }

    private fun dayEpoch(timestampMs: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = timestampMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return (cal.timeInMillis + cal.timeZone.getOffset(cal.timeInMillis)) / 86_400_000L
    }
}
