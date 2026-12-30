package com.rsrunning.app.domain

import com.rsrunning.app.data.ActivityEntity
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Pure Kotlin, 100% offline Sports Science & Adaptive Running Coach Engine.
 *
 * Formulas and training models inspired by:
 * - open-running-coach (CTL/ATL/TSB, ACWR, 80/20 Polarized split, VDOT & race predictor)
 * - GoldenCheetah / race-planner / TrainingLoad (Banister TRIMP & PMC exponential decay)
 * - runmate / vtrain / runlog / run-lab (Jack Daniels VDOT pace zones)
 * - openrun (10% weekly progression guardrail)
 * - RunnerUp (guided interval workout presets)
 */
data class PmcDayPoint(
    val dayIndex: Int,
    val ctl: Double,
    val atl: Double,
    val tsb: Double,
    val trimp: Double
)

data class PaceZone(
    val code: String,
    val nameEn: String,
    val nameFa: String,
    val minSecPerKm: Double,
    val maxSecPerKm: Double
)

data class RacePrediction(
    val label: String,
    val distanceMeters: Double,
    val predictedSec: Double
)

data class CoachRecommendation(
    val titleEn: String,
    val titleFa: String,
    val bodyEn: String,
    val bodyFa: String,
    val suggestedType: ActivityType,
    val intensityTagEn: String,
    val intensityTagFa: String,
    val presetId: String? = null
)

data class TrainingLoadReport(
    val ctl: Double = 0.0,         // Fitness (42-day EMA)
    val atl: Double = 0.0,         // Fatigue (7-day EMA)
    val tsb: Double = 0.0,         // Form = CTL - ATL
    val acwr: Double = 0.0,        // Acute:Chronic Workload Ratio
    val weeklyTrimp: Double = 0.0,
    val easyPercent: Int = 80,     // 80/20 polarized ratio
    val hardPercent: Int = 20,
    val weekChangePct: Int = 0,    // 10% progression rule check
    val overProgressionWarning: Boolean = false,
    val vdot: Double = 0.0,
    val paceZones: List<PaceZone> = emptyList(),
    val racePredictions: List<RacePrediction> = emptyList(),
    val pmcHistory: List<PmcDayPoint> = emptyList(),
    val recommendation: CoachRecommendation = TrainingCoachEngine.defaultStarterRecommendation(),
    val hasEnoughData: Boolean = false
)

enum class IntervalPhaseType { WARMUP, HARD, RECOVERY, COOLDOWN }

data class IntervalStep(
    val type: IntervalPhaseType,
    val durationSec: Int,
    val labelEn: String,
    val labelFa: String
)

data class IntervalPreset(
    val id: String,
    val titleEn: String,
    val titleFa: String,
    val subtitleEn: String,
    val subtitleFa: String,
    val activityType: ActivityType,
    val steps: List<IntervalStep>
) {
    val totalDurationSec: Int get() = steps.sumOf { it.durationSec }
    fun title(isFa: Boolean) = if (isFa) titleFa else titleEn
    fun subtitle(isFa: Boolean) = if (isFa) subtitleFa else subtitleEn
}

object TrainingCoachEngine {
    val intervalPresets: List<IntervalPreset> = listOf(
        IntervalPreset(
            id = "speed_4x400",
            titleEn = "4 × 2 min Speed",
            titleFa = "اینتروال ۴×۲ دقیقه سرعت",
            subtitleEn = "VO2max boost • ~20 min",
            subtitleFa = "تقویت VO2max • حدود ۲۰ دقیقه",
            activityType = ActivityType.RUN,
            steps = buildList {
                add(IntervalStep(IntervalPhaseType.WARMUP, 240, "Warm-up Jog", "گرم‌کردن سبک"))
                repeat(4) { i ->
                    add(IntervalStep(IntervalPhaseType.HARD, 120, "Fast #${i + 1}", "سریع #${i + 1}"))
                    add(IntervalStep(IntervalPhaseType.RECOVERY, 90, "Easy Recovery", "ریکاوری آرام"))
                }
                add(IntervalStep(IntervalPhaseType.COOLDOWN, 180, "Cool-down", "سرد کردن"))
            }
        ),
        IntervalPreset(
            id = "threshold_3x5",
            titleEn = "3 × 5 min Tempo",
            titleFa = "تمپو ۳×۵ دقیقه آستانه",
            subtitleEn = "Lactate threshold • ~27 min",
            subtitleFa = "افزایش استقامت سرعت • ۲۷ دقیقه",
            activityType = ActivityType.RUN,
            steps = buildList {
                add(IntervalStep(IntervalPhaseType.WARMUP, 300, "Warm-up", "گرم‌کردن"))
                repeat(3) { i ->
                    add(IntervalStep(IntervalPhaseType.HARD, 300, "Tempo #${i + 1}", "تمپو #${i + 1}"))
                    add(IntervalStep(IntervalPhaseType.RECOVERY, 120, "Float Jog", "دویدن ریکاوری"))
                }
                add(IntervalStep(IntervalPhaseType.COOLDOWN, 180, "Cool-down", "سرد کردن"))
            }
        ),
        IntervalPreset(
            id = "sprint_30_30",
            titleEn = "6 × 30/30 Sprint",
            titleFa = "اسپرینت ۶×۳۰/۳۰",
            subtitleEn = "Neuromuscular power • ~14 min",
            subtitleFa = "انفجار و شتاب • ۱۴ دقیقه",
            activityType = ActivityType.RUN,
            steps = buildList {
                add(IntervalStep(IntervalPhaseType.WARMUP, 240, "Warm-up", "گرم‌کردن"))
                repeat(6) { i ->
                    add(IntervalStep(IntervalPhaseType.HARD, 30, "Sprint #${i + 1}", "اسپرینت #${i + 1}"))
                    add(IntervalStep(IntervalPhaseType.RECOVERY, 30, "Walk / Jog", "آرام"))
                }
                add(IntervalStep(IntervalPhaseType.COOLDOWN, 240, "Cool-down", "سرد کردن"))
            }
        ),
        IntervalPreset(
            id = "walk_run_start",
            titleEn = "Beginner Walk/Run",
            titleFa = "شروع پیاده‌روی / دویدن",
            subtitleEn = "Gentle cardio builder • ~18 min",
            subtitleFa = "مناسب شروع بدون فشار • ۱۸ دقیقه",
            activityType = ActivityType.WALK,
            steps = buildList {
                add(IntervalStep(IntervalPhaseType.WARMUP, 180, "Brisk Walk", "پیاده‌روی تند"))
                repeat(5) { i ->
                    add(IntervalStep(IntervalPhaseType.HARD, 60, "Light Jog #${i + 1}", "دویدن سبک #${i + 1}"))
                    add(IntervalStep(IntervalPhaseType.RECOVERY, 90, "Easy Walk", "پیاده‌روی آرام"))
                }
                add(IntervalStep(IntervalPhaseType.COOLDOWN, 150, "Cool-down Walk", "سرد کردن"))
            }
        )
    )

    fun presetById(id: String?): IntervalPreset? = intervalPresets.firstOrNull { it.id == id }

    /**
     * Jack Daniels / Gilbert VDOT approximation from any distance (meters) & time (seconds).
     */
    fun computeVdot(distanceMeters: Double, timeSeconds: Double): Double {
        if (distanceMeters < 800.0 || timeSeconds < 120.0) return 0.0
        val tMin = timeSeconds / 60.0
        val velocity = distanceMeters / tMin // m/min
        val vo2 = -4.60 + 0.182258 * velocity + 0.000104 * velocity * velocity
        val pctMax = 0.8 + 0.1894393 * exp(-0.012778 * tMin) + 0.2989558 * exp(-0.1932605 * tMin)
        if (pctMax <= 0.2) return 0.0
        return (vo2 / pctMax).coerceIn(22.0, 85.0)
    }

    /**
     * Estimates finish time (seconds) for target race distance from athlete's VDOT using
     * Riegel-calibrated oxygen-cost inversion.
     */
    fun predictRaceSeconds(vdot: Double, distanceMeters: Double): Double {
        if (vdot <= 15.0 || distanceMeters <= 0.0) return 0.0
        // Binary search time tSec such that computeVdot(distanceMeters, tSec) ~= vdot
        var lo = distanceMeters / 8.5   // faster than world record
        var hi = distanceMeters / 1.1   // slow walk
        repeat(28) {
            val mid = (lo + hi) * 0.5
            val est = computeVdot(distanceMeters, mid)
            if (est > vdot) lo = mid else hi = mid
        }
        return (lo + hi) * 0.5
    }

    /**
     * Estimates Banister-inspired session TRIMP (Training Impulse) purely from workout duration,
     * speed intensity, elevation gain, and activity type (zero HR strap required!).
     */
    fun computeSessionTrimp(activity: ActivityEntity, referenceThresholdSpeedMps: Double = 3.2): Double {
        val durMin = (activity.movingDurationMs / 60_000.0).coerceAtLeast(0.0)
        if (durMin <= 0.0) return 0.0
        val ref = referenceThresholdSpeedMps.coerceIn(1.6, 5.8)
        val rawSpeed = activity.avgSpeedMps.coerceAtLeast(0.3)
        val typeWeight = when (activity.type) {
            "RUN", "TRAIL" -> 1.0
            "HIKE" -> 0.72
            "CYCLE" -> 0.78
            else -> 0.45
        }
        val intensityRatio = ((rawSpeed / ref) * typeWeight).coerceIn(0.32, 1.35)
        // Banister exponential weighting k*t*r*exp(1.92*r) scaled to standard 0..150 TRIMP
        val baseTrimp = durMin * intensityRatio * (0.64 * exp(1.92 * intensityRatio)) * 0.34
        val climbBonus = (activity.elevationGainM / 100.0) * 6.5
        val effortMultiplier = 0.8 + (activity.effortRating.coerceIn(1, 5) * 0.1)
        return ((baseTrimp + climbBonus) * effortMultiplier).coerceIn(1.0, 420.0)
    }

    fun estimateBestEffortVdot(activity: ActivityEntity): Double {
        if (activity.type != "RUN" && activity.type != "TRAIL") return 0.0
        if (activity.effortRating <= 2) return 0.0
        if (activity.distanceMeters < 800.0 || activity.movingDurationMs < 120_000L) return 0.0

        val wholeVdot = computeVdot(activity.distanceMeters, activity.movingDurationMs / 1000.0)
        val route = com.rsrunning.app.util.FormatUtils.decodeRoute(activity.routeJson)
        if (route.size < 4) return wholeVdot

        val cumDist = DoubleArray(route.size)
        for (i in 1 until route.size) {
            val seg = com.rsrunning.app.tracking.KalmanLocationFilter.haversineMeters(
                route[i - 1].lat, route[i - 1].lon, route[i].lat, route[i].lon
            )
            cumDist[i] = cumDist[i - 1] + seg
        }
        val best1k = bestRollingSegmentVdot(route, cumDist, 1000.0)
        val best5k = bestRollingSegmentVdot(route, cumDist, 5000.0)
        return maxOf(wholeVdot, best1k, best5k)
    }

    private fun bestRollingSegmentVdot(
        route: List<RouteLatLon>,
        cumDist: DoubleArray,
        targetM: Double
    ): Double {
        if (cumDist.last() < targetM) return 0.0
        var best = 0.0
        var startIdx = 0
        for (endIdx in 1 until route.size) {
            while (startIdx < endIdx && cumDist[endIdx] - cumDist[startIdx + 1] >= targetM) {
                startIdx++
            }
            val dist = cumDist[endIdx] - cumDist[startIdx]
            val dtSec = (route[endIdx].timeOffsetSec - route[startIdx].timeOffsetSec).toDouble()
            if (dist >= targetM && dtSec >= targetM / 8.0) {
                val candidate = computeVdot(dist, dtSec)
                if (candidate > best) best = candidate
            }
        }
        return best
    }

    fun analyze(
        activities: List<ActivityEntity>,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: java.time.ZoneId = java.time.ZoneId.systemDefault()
    ): TrainingLoadReport {
        if (activities.isEmpty()) return TrainingLoadReport(recommendation = defaultStarterRecommendation())

        val todayLocalDate = java.time.Instant.ofEpochMilli(nowMs).atZone(zoneId).toLocalDate()

        // Estimate athlete's best VDOT strictly from real RUN/TRAIL best efforts (ignoring effortRating <= 2)
        val bestVdot = activities.maxOfOrNull { estimateBestEffortVdot(it) } ?: 0.0

        val thresholdSpeedMps = if (bestVdot > 20.0) {
            (10_000.0 / predictRaceSeconds(bestVdot, 10_000.0)).coerceIn(1.8, 5.8)
        } else 2.85

        // Build daily TRIMP bins over last 60 local calendar days (DST- & timezone-safe)
        val dailyTrimp = DoubleArray(61)
        var thisWeekDist = 0.0
        var lastWeekDist = 0.0
        var weeklyTrimp = 0.0
        var easyMinutes = 0.0
        var hardMinutes = 0.0

        activities.forEach { a ->
            val actDate = java.time.Instant.ofEpochMilli(a.startTimeMs).atZone(zoneId).toLocalDate()
            val daysAgo = java.time.temporal.ChronoUnit.DAYS.between(actDate, todayLocalDate).toInt()
            val trimp = computeSessionTrimp(a, thresholdSpeedMps)
            if (daysAgo in 0..60) {
                dailyTrimp[60 - daysAgo] += trimp
            }
            if (daysAgo in 0..6) {
                thisWeekDist += a.distanceMeters
                weeklyTrimp += trimp
            } else if (daysAgo in 7..13) {
                lastWeekDist += a.distanceMeters
            }
            // 80/20 Polarized classification over last 28 days
            if (daysAgo in 0..27) {
                val mins = a.movingDurationMs / 60_000.0
                val isHard = a.avgSpeedMps >= thresholdSpeedMps * 0.90 || a.effortRating >= 4
                if (isHard) hardMinutes += mins else easyMinutes += mins
            }
        }

        val ctlAlpha = 1.0 - exp(-1.0 / 42.0)
        val atlAlpha = 1.0 - exp(-1.0 / 7.0)
        var ctl = 0.0
        var atl = 0.0
        val pmc = ArrayList<PmcDayPoint>(28)
        for (i in 0..60) {
            val t = dailyTrimp[i]
            ctl += (t - ctl) * ctlAlpha
            atl += (t - atl) * atlAlpha
            if (i >= 33) { // last 28 days
                pmc.add(PmcDayPoint(dayIndex = i - 33, ctl = ctl, atl = atl, tsb = ctl - atl, trimp = t))
            }
        }

        val tsb = ctl - atl
        val acwr = if (ctl >= 6.0) (atl / ctl).coerceIn(0.0, 3.0) else if (atl > 10.0) 1.2 else 0.0
        val totalMin = (easyMinutes + hardMinutes).coerceAtLeast(1.0)
        val easyPct = ((easyMinutes / totalMin) * 100.0).roundToInt().coerceIn(0, 100)
        val hardPct = 100 - easyPct

        val weekChange = if (lastWeekDist >= 1000.0) {
            (((thisWeekDist - lastWeekDist) / lastWeekDist) * 100.0).roundToInt()
        } else 0
        val overProg = lastWeekDist >= 5000.0 && weekChange > 10

        val paceZones = if (bestVdot > 20.0) buildPaceZones(bestVdot) else emptyList()
        val predictions = if (bestVdot > 20.0) {
            listOf(
                RacePrediction("5K", 5_000.0, predictRaceSeconds(bestVdot, 5_000.0)),
                RacePrediction("10K", 10_000.0, predictRaceSeconds(bestVdot, 10_000.0)),
                RacePrediction("21.1K", 21_097.5, predictRaceSeconds(bestVdot, 21_097.5)),
                RacePrediction("42.2K", 42_195.0, predictRaceSeconds(bestVdot, 42_195.0))
            )
        } else emptyList()

        val rec = buildRecommendation(tsb, acwr, overProg, easyPct, activities.size)

        return TrainingLoadReport(
            ctl = ctl,
            atl = atl,
            tsb = tsb,
            acwr = acwr,
            weeklyTrimp = weeklyTrimp,
            easyPercent = easyPct,
            hardPercent = hardPct,
            weekChangePct = weekChange,
            overProgressionWarning = overProg,
            vdot = bestVdot,
            paceZones = paceZones,
            racePredictions = predictions,
            pmcHistory = pmc,
            recommendation = rec,
            hasEnoughData = true
        )
    }

    private fun buildPaceZones(vdot: Double): List<PaceZone> {
        // Derived from approximate % of vVO2max pace (Danield's E/M/T/I/R ratios)
        val v10k = 10_000.0 / predictRaceSeconds(vdot, 10_000.0) // m/s ~ threshold neighborhood
        val tPace = 1000.0 / (v10k * 1.02)
        return listOf(
            PaceZone("E", "Easy", "آسان (هوازی)", tPace * 1.18, tPace * 1.32),
            PaceZone("M", "Marathon", "ماراتن", tPace * 1.06, tPace * 1.13),
            PaceZone("T", "Threshold", "آستانه (تمپو)", tPace * 0.98, tPace * 1.03),
            PaceZone("I", "Interval", "اینتروال VO2", tPace * 0.88, tPace * 0.94),
            PaceZone("R", "Repetition", "اسپرینت", tPace * 0.80, tPace * 0.86)
        )
    }

    private fun buildRecommendation(
        tsb: Double,
        acwr: Double,
        overProg: Boolean,
        easyPct: Int,
        totalRuns: Int
    ): CoachRecommendation = when {
        acwr > 1.45 || overProg -> CoachRecommendation(
            titleEn = "Smart Recovery Walk",
            titleFa = "پیاده‌روی ریکاوری هوشمند",
            bodyEn = "Your acute load jumped sharply (ACWR ${"%.2f".format(acwr)}). Take an easy 25 min walk today to protect tendons and absorb gains.",
            bodyFa = "بار تمرینی هفته اخیر بیشتر از ۱۰٪ جهش داشته است. یک پیاده‌روی سبک ۲۵ دقیقه‌ای بهترین انتخاب برای ریکاوری و پیشگیری از آسیب است.",
            suggestedType = ActivityType.WALK,
            intensityTagEn = "RECOVERY",
            intensityTagFa = "ریکاوری"
        )
        tsb >= 8.0 && totalRuns >= 3 -> CoachRecommendation(
            titleEn = "4 × 2 min Speed Session",
            titleFa = "تمرین سرعت ۴×۲ دقیقه",
            bodyEn = "Your form is fresh (TSB +${tsb.roundToInt()}). Perfect day for a guided VO2max interval session!",
            bodyFa = "بدن شما کاملاً سرحال و آماده است (فرم +${tsb.roundToInt()}). بهترین زمان برای یک تمرین اینتروال سرعتی هدایت‌شده!",
            suggestedType = ActivityType.RUN,
            intensityTagEn = "INTERVALS",
            intensityTagFa = "اینتروال",
            presetId = "speed_4x400"
        )
        easyPct < 70 && totalRuns >= 4 -> CoachRecommendation(
            titleEn = "Easy Aerobic Run (80/20)",
            titleFa = "دویدن آرام هوازی (قانون ۸۰/۲۰)",
            bodyEn = "Keep today relaxed! Adding easy volume improves mitochondrial endurance and balances your ${easyPct}/${100 - easyPct} split.",
            bodyFa = "برای تعادل نسبت ۸۰/۲۰، امروز یک جلسه آرام و پیوسته با تنفس راحت انجام دهید تا استقامت پایه افزایش یابد.",
            suggestedType = ActivityType.RUN,
            intensityTagEn = "EASY ZONE",
            intensityTagFa = "هوازی آرام"
        )
        tsb in -10.0..8.0 && totalRuns >= 2 -> CoachRecommendation(
            titleEn = "3 × 5 min Threshold Tempo",
            titleFa = "تمپو ۳×۵ دقیقه آستانه",
            bodyEn = "Productive training load! Build sustained race speed with controlled threshold blocks.",
            bodyFa = "در ناحیه سازنده هستید؛ با تمپو کنترل‌شده سرعت پایدار خود را ارتقا دهید.",
            suggestedType = ActivityType.RUN,
            intensityTagEn = "THRESHOLD",
            intensityTagFa = "تمپو آستانه",
            presetId = "threshold_3x5"
        )
        else -> defaultStarterRecommendation()
    }

    fun defaultStarterRecommendation() = CoachRecommendation(
        titleEn = "Beginner Walk / Run",
        titleFa = "شروع هوشمند پیاده‌روی / دویدن",
        bodyEn = "Start gently with 1-minute light jogs and 90-second easy walks. Your VDOT, fitness curve, and custom paces unlock automatically after your first run!",
        bodyFa = "با ترکیب ملایم ۱ دقیقه دویدن سبک و ۹۰ ثانیه پیاده‌روی شروع کنید. بعد از اولین تمرین واقعی، VDOT، فرم آمادگی و پیس‌های اختصاصی شما خودکار فعال می‌شوند!",
        suggestedType = ActivityType.WALK,
        intensityTagEn = "GUIDED",
        intensityTagFa = "هدایت‌شده",
        presetId = "walk_run_start"
    )
}
