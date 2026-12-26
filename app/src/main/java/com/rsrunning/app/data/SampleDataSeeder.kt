package com.rsrunning.app.data

import com.rsrunning.app.domain.RouteLatLon
import com.rsrunning.app.util.FormatUtils
import kotlin.math.cos
import kotlin.math.sin

object SampleDataSeeder {
    suspend fun seedIfEmpty(db: RsRunningDatabase, prefs: AppPreferences) {
        if (prefs.isSeeded) return
        if (db.activityDao().count() > 0) {
            prefs.isSeeded = true
            return
        }

        val shoeId = db.gearDao().insert(
            GearEntity(
                name = "VaporGlide Carbon 3",
                brand = "RS Lab",
                type = "SHOES",
                distanceMeters = 184_500.0,
                maxDistanceMeters = 600_000.0,
                isDefault = true
            )
        )

        val now = System.currentTimeMillis()
        val hour = 3_600_000L
        val day = 86_400_000L

        val samples = listOf(
            createSampleActivity(
                title = "Morning Tempo Run",
                notes = "Crisp sunrise pace through the park loop. Legs felt light and responsive.",
                type = "RUN",
                startTimeMs = now - 3 * hour,
                distanceMeters = 10_350.0,
                durationMs = 52 * 60_000L + 12_000L,
                elevationGainM = 120.0,
                steps = 11_240,
                cadence = 174,
                calories = 642.0,
                temp = 19,
                shoeId = shoeId,
                isPr = true,
                likes = 25,
                route = generateScenicLoop(35.7575, 51.4090, 0.015, 0.011, 1.0, 48, 302.0)
            ),
            createSampleActivity(
                title = "Evening Recovery Ride",
                notes = "Easy cadence spin along the avenue.",
                type = "CYCLE",
                startTimeMs = now - day + 2 * hour,
                distanceMeters = 24_500.0,
                durationMs = 72 * 60_000L + 15_000L,
                elevationGainM = 215.0,
                steps = 0,
                cadence = 86,
                calories = 590.0,
                temp = 24,
                shoeId = null,
                isPr = false,
                likes = 14,
                route = generateScenicLoop(35.7440, 51.3920, 0.026, 0.017, 1.7, 56, 177.0)
            ),
            createSampleActivity(
                title = "Sunset Ridge Walk",
                notes = "Active recovery walk focusing on posture and steady breathing.",
                type = "WALK",
                startTimeMs = now - 2 * day - 4 * hour,
                distanceMeters = 5_420.0,
                durationMs = 56 * 60_000L + 40_000L,
                elevationGainM = 84.0,
                steps = 7_180,
                cadence = 126,
                calories = 285.0,
                temp = 21,
                shoeId = shoeId,
                isPr = false,
                likes = 9,
                route = generateScenicLoop(35.7680, 51.4210, 0.009, 0.007, 2.5, 42, 627.0)
            ),
            createSampleActivity(
                title = "Foothills Trail Progression",
                notes = "Strong climb on kilometer 4, held controlled form on the descent.",
                type = "TRAIL",
                startTimeMs = now - 3 * day - 6 * hour,
                distanceMeters = 8_820.0,
                durationMs = 45 * 60_000L + 32_000L,
                elevationGainM = 342.0,
                steps = 9_640,
                cadence = 169,
                calories = 618.0,
                temp = 17,
                shoeId = shoeId,
                isPr = true,
                likes = 31,
                route = generateScenicLoop(35.8020, 51.4280, 0.013, 0.014, 0.4, 52, 310.0)
            ),
            createSampleActivity(
                title = "Negative Split 5K",
                notes = "Fast final kilometer kicking below 4:20/km.",
                type = "RUN",
                startTimeMs = now - 5 * day - 2 * hour,
                distanceMeters = 5_060.0,
                durationMs = 23 * 60_000L + 18_000L,
                elevationGainM = 42.0,
                steps = 5_380,
                cadence = 181,
                calories = 344.0,
                temp = 20,
                shoeId = shoeId,
                isPr = true,
                likes = 42,
                route = generateScenicLoop(35.7350, 51.4180, 0.008, 0.009, 3.1, 36, 276.0)
            )
        )

        samples.forEach { sample ->
            val id = db.activityDao().insert(sample)
            val route = FormatUtils.decodeRoute(sample.routeJson)
            val splitCount = (sample.distanceMeters / 1000.0).toInt().coerceAtLeast(1)
            val basePace = sample.avgPaceSecPerKm
            val splits = (1..splitCount).map { idx ->
                val jitter = sin(idx * 1.9) * 14.0
                val p = (basePace + jitter).coerceAtLeast(210.0)
                SplitEntity(
                    activityId = id,
                    splitIndex = idx,
                    distanceMeters = 1000.0,
                    durationMs = (p * 1000.0).toLong(),
                    paceSecPerKm = p,
                    elevationDiffM = sin(idx * 1.3) * 18.0,
                    avgCadenceSpm = sample.avgCadenceSpm + ((idx % 3) - 1) * 2
                )
            }
            db.activityDao().insertSplits(splits)

            if (sample.isPersonalRecord && sample.type == "RUN" && sample.distanceMeters >= 5000.0) {
                db.personalRecordDao().upsert(
                    PersonalRecordEntity(
                        category = "FASTEST_5K",
                        value = (sample.avgPaceSecPerKm * 5.0),
                        activityId = id,
                        achievedAtMs = sample.startTimeMs
                    )
                )
            }
            if (sample.distanceMeters >= 10_000.0) {
                db.personalRecordDao().upsert(
                    PersonalRecordEntity(
                        category = "FASTEST_10K",
                        value = (sample.avgPaceSecPerKm * 10.0),
                        activityId = id,
                        achievedAtMs = sample.startTimeMs
                    )
                )
                db.personalRecordDao().upsert(
                    PersonalRecordEntity(
                        category = "LONGEST_RUN",
                        value = sample.distanceMeters,
                        activityId = id,
                        achievedAtMs = sample.startTimeMs
                    )
                )
            }
            if (sample.type == "TRAIL") {
                db.personalRecordDao().upsert(
                    PersonalRecordEntity(
                        category = "MOST_ELEVATION",
                        value = sample.elevationGainM,
                        activityId = id,
                        achievedAtMs = sample.startTimeMs
                    )
                )
            }
            if (route.isNotEmpty() && sample.type == "RUN") {
                db.personalRecordDao().upsert(
                    PersonalRecordEntity(
                        category = "FASTEST_1K",
                        value = (sample.bestPaceSecPerKm).coerceAtLeast(225.0),
                        activityId = id,
                        achievedAtMs = sample.startTimeMs
                    )
                )
            }
        }

        db.notificationDao().insert(
            AppNotificationEntity(
                titleEn = "New 10K Personal Record",
                titleFa = "رکورد جدید ۱۰ کیلومتر",
                bodyEn = "You crushed Morning Tempo Run with 10.35 km at 5:02/km pace!",
                bodyFa = "تمرین دویدن صبحگاهی با مسافت ۱۰.۳۵ کیلومتر و پیس عالی ثبت شد!",
                timestampMs = now - 2 * hour,
                type = "PR"
            )
        )
        db.notificationDao().insert(
            AppNotificationEntity(
                titleEn = "4-Day Active Streak",
                titleFa = "استریک فعال ۴ روزه",
                bodyEn = "Keep moving today to hit your weekly Liquid Glass ring goal.",
                bodyFa = "امروز هم حرکت کنید تا حلقه هدف هفتگی خود را کامل کنید.",
                timestampMs = now - 8 * hour,
                type = "STREAK"
            )
        )
        db.notificationDao().insert(
            AppNotificationEntity(
                titleEn = "100% Local Privacy Enabled",
                titleFa = "حریم خصوصی ۱۰۰٪ محلی فعال است",
                bodyEn = "All GPS tracks, metrics, and backups stay strictly on your phone. Sample workouts can be cleared anytime in Settings.",
                bodyFa = "تمامی مسیرها و داده‌های شما فقط روی گوشی ذخیره می‌شوند. داده‌های نمونه هر زمان از تنظیمات قابل حذف هستند.",
                timestampMs = now - day,
                type = "SYSTEM"
            )
        )

        prefs.isSeeded = true
    }

    private fun createSampleActivity(
        title: String,
        notes: String,
        type: String,
        startTimeMs: Long,
        distanceMeters: Double,
        durationMs: Long,
        elevationGainM: Double,
        steps: Int,
        cadence: Int,
        calories: Double,
        temp: Int,
        shoeId: Long?,
        isPr: Boolean,
        likes: Int,
        route: List<RouteLatLon>
    ): ActivityEntity {
        val avgPace = if (distanceMeters > 0) (durationMs / 1000.0) / (distanceMeters / 1000.0) else 0.0
        val avgSpeed = if (durationMs > 0) distanceMeters / (durationMs / 1000.0) else 0.0
        return ActivityEntity(
            title = title,
            notes = notes,
            type = type,
            startTimeMs = startTimeMs,
            endTimeMs = startTimeMs + durationMs,
            movingDurationMs = durationMs,
            elapsedDurationMs = durationMs + 75_000L,
            distanceMeters = distanceMeters,
            avgPaceSecPerKm = avgPace,
            bestPaceSecPerKm = avgPace * 0.87,
            avgSpeedMps = avgSpeed,
            caloriesKcal = calories,
            elevationGainM = elevationGainM,
            elevationLossM = elevationGainM * 0.92,
            steps = steps,
            avgCadenceSpm = cadence,
            strideLengthM = if (steps > 0) distanceMeters / steps else 0.0,
            weatherTempC = temp,
            shoeId = shoeId,
            effortRating = if (isPr) 5 else 3,
            liked = isPr,
            likesCount = likes,
            isPersonalRecord = isPr,
            isSample = true,
            routeJson = FormatUtils.encodeRoute(route)
        )
    }

    private fun generateScenicLoop(
        centerLat: Double,
        centerLon: Double,
        radiusLat: Double,
        radiusLon: Double,
        phase: Double,
        count: Int,
        basePace: Double
    ): List<RouteLatLon> {
        return List(count) { i ->
            val t = (i.toDouble() / (count - 1)) * Math.PI * 1.92 + phase
            val wobble = 1.0 + 0.22 * sin(t * 3.0 + phase) + 0.11 * cos(t * 5.0)
            RouteLatLon(
                lat = centerLat + sin(t) * radiusLat * wobble,
                lon = centerLon + cos(t) * radiusLon * wobble,
                altM = 1380.0 + sin(t * 2.0) * 42.0 + cos(t * 3.0) * 18.0,
                paceSecPerKm = basePace + sin(t * 4.0) * 26.0,
                timeOffsetSec = i * 45L
            )
        }
    }
}
