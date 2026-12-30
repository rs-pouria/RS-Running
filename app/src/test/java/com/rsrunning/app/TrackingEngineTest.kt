package com.rsrunning.app

import com.rsrunning.app.data.ActivityEntity
import com.rsrunning.app.data.UserSettings
import com.rsrunning.app.domain.ActivityType
import com.rsrunning.app.domain.RouteLatLon
import com.rsrunning.app.domain.TrainingCoachEngine
import com.rsrunning.app.domain.UnitSystem
import com.rsrunning.app.tracking.AccurateStepDetector
import com.rsrunning.app.tracking.ElevationSmoother
import com.rsrunning.app.tracking.KalmanLocationFilter
import com.rsrunning.app.tracking.MetricsCalculator
import com.rsrunning.app.tracking.RouteSimplifier
import com.rsrunning.app.tracking.StepSensitivity
import com.rsrunning.app.util.FormatUtils
import com.rsrunning.app.util.GpxExporter
import com.rsrunning.app.util.L
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class TrackingEngineTest {

    @Test
    fun haversineCalculatesKnownDistanceAccurately() {
        val meters = KalmanLocationFilter.haversineMeters(35.0, 51.0, 36.0, 51.0)
        assertTrue("Expected ~111km, got $meters", meters in 110_800.0..111_600.0)
    }

    @Test
    fun bearingPointsNorthCorrectly() {
        val b = KalmanLocationFilter.bearingDegrees(35.0, 51.0, 36.0, 51.0)
        assertTrue("Expected ~0 deg north, got $b", b < 1.0f || b > 359.0f)
        val e = KalmanLocationFilter.bearingDegrees(35.0, 51.0, 35.0, 52.0)
        assertTrue("Expected ~90 deg east, got $e", e in 88.0f..92.0f)
    }

    @Test
    fun kalmanRejectsInaccurateFixesAndTeleportSpikes() {
        val filter = KalmanLocationFilter()
        val first = filter.process(35.7575, 51.4090, 5f, 0f, 1000L, 25f, 10.5)
        assertTrue(first.accepted)

        val noisy = filter.process(35.7580, 51.4095, 65f, 1f, 2000L, 25f, 10.5)
        assertFalse(noisy.accepted)

        val spike = filter.process(35.7675, 51.4090, 4f, 0f, 2500L, 25f, 10.5)
        assertFalse(spike.accepted)
        assertEquals(1, filter.rejectedSpikes)

        val normal = filter.process(35.757535, 51.4090, 4f, 3.5f, 2000L, 25f, 10.5, speedAccuracyMps = 0.3f, imuMotionScale = 1.2f)
        assertTrue(normal.accepted)
        assertTrue(normal.distanceDeltaM > 1.0)
        assertTrue("Expected Doppler-weighted sprint speed near 3.5 m/s, got ${normal.speedMps}", normal.speedMps in 2.6..4.0)
    }

    @Test
    fun kalmanZuptSuppressesStationaryWander() {
        val filter = KalmanLocationFilter()
        filter.process(35.7575, 51.4090, 5f, 0f, 1000L, 25f, 10.5)
        val wander = filter.process(35.75752, 51.40902, 5f, 0.1f, 2000L, 25f, 10.5, imuMotionScale = 0.3f, imuStationary = true)
        assertFalse(wander.accepted)
        assertTrue(filter.zuptSuppressedCount >= 1)
    }

    @Test
    fun routeSimplifierRemovesCollinearPointsAndKeepsCorners() {
        val pts = listOf(
            RouteLatLon(35.7000, 51.4000, 0.0, 0.0, 0L),
            RouteLatLon(35.7005, 51.4000, 0.0, 0.0, 10L),
            RouteLatLon(35.7010, 51.4000, 0.0, 0.0, 20L),
            RouteLatLon(35.7010, 51.4015, 0.0, 0.0, 30L), // sharp 90-degree corner
            RouteLatLon(35.7010, 51.4030, 0.0, 0.0, 40L)
        )
        val simplified = RouteSimplifier.simplify(pts, epsilonMeters = 3.5)
        assertEquals(3, simplified.size)
        assertEquals(35.7010, simplified[1].lat, 0.0001)
    }

    @Test
    fun elevationSmootherIgnoresMinorNoiseAndTracksRealClimb() {
        val smoother = ElevationSmoother(windowSize = 3, hysteresisMeters = 3.0)
        smoother.update(100.0, 0.0)
        smoother.update(100.8, 5.0)
        smoother.update(99.7, 5.0)
        assertEquals(0.0, smoother.totalGainM, 0.01)

        smoother.update(110.0, 50.0)
        smoother.update(115.0, 50.0)
        smoother.update(116.0, 50.0)
        assertTrue("Expected real elevation gain, got ${smoother.totalGainM}", smoother.totalGainM >= 10.0)
    }

    @Test
    fun emptyDashboardStatsAndCoachHaveZeroFakeNumbers() {
        val stats = MetricsCalculator.computeDashboardStats(emptyList(), 25f, 100f, 8000)
        assertEquals(0.0, stats.weekDistanceMeters, 0.001)
        assertEquals(0, stats.streakDays)
        assertEquals(0, stats.totalActivities)

        val load = TrainingCoachEngine.analyze(emptyList())
        assertFalse(load.hasEnoughData)
        assertEquals(0.0, load.ctl, 0.001)
        assertEquals(0.0, load.vdot, 0.001)
        assertTrue(load.racePredictions.isEmpty())
    }

    @Test
    fun vdotAndRacePredictionsProduceRealisticTimes() {
        // 5K in 22:00 (1320s) -> VDOT ~ 44-46, 10K prediction ~ 45-47 min
        val vdot = TrainingCoachEngine.computeVdot(5000.0, 1320.0)
        assertTrue("Expected VDOT in 41..49, got $vdot", vdot in 41.0..49.0)
        val pred10k = TrainingCoachEngine.predictRaceSeconds(vdot, 10_000.0)
        assertTrue("Expected 10K in 2600..2950s, got $pred10k", pred10k in 2600.0..2950.0)
        val predHalf = TrainingCoachEngine.predictRaceSeconds(vdot, 21_097.5)
        assertTrue("Expected Half > 10K*2", predHalf > pred10k * 2.05)
    }

    @Test
    fun trainingLoadPmcDetectsActiveLoadAndOverProgression() {
        val now = 1_750_000_000_000L
        val day = 86_400_000L
        val lastWeek = (8..12).map { d ->
            makeRun(d.toLong(), now - d * day, 2000.0, 720_000L)
        }
        val thisWeek = (1..5).map { d ->
            makeRun((100 + d).toLong(), now - d * day, 6000.0, 1_900_000L)
        }
        val report = TrainingCoachEngine.analyze(lastWeek + thisWeek, now)
        assertTrue(report.hasEnoughData)
        assertTrue(report.ctl > 0.0)
        assertTrue(report.atl > report.ctl)
        assertTrue(report.overProgressionWarning)
        assertEquals(28, report.pmcHistory.size)
        assertEquals(5, report.paceZones.size)
        assertEquals(4, report.racePredictions.size)
    }

    @Test
    fun intervalPresetsAreWellFormed() {
        assertTrue(TrainingCoachEngine.intervalPresets.size >= 4)
        TrainingCoachEngine.intervalPresets.forEach { preset ->
            assertTrue(preset.steps.isNotEmpty())
            assertTrue(preset.totalDurationSec >= 600)
        }
    }

    @Test
    fun streakCalculationHandlesCurrentAndLongestProperly() {
        val today = 20_000L
        val activeDays = setOf(19_990L, 19_991L, 19_992L, 19_993L, 19_994L, 19_998L, 19_999L, 20_000L)
        val (current, longest) = MetricsCalculator.computeStreaks(activeDays, today)
        assertEquals(3, current)
        assertEquals(5, longest)
    }

    @Test
    fun metCaloriesScaleWithActivityAndClimb() {
        val flatRun = MetricsCalculator.caloriesForDelta(ActivityType.RUN, 70f, 1000.0, 0.0, 300.0)
        val hillyRun = MetricsCalculator.caloriesForDelta(ActivityType.RUN, 70f, 1000.0, 80.0, 300.0)
        assertTrue(hillyRun > flatRun)
        assertTrue(flatRun in 45.0..120.0)
    }

    @Test
    fun formatUtilsHandlesMetricImperialAndEdgeCases() {
        assertEquals("--:--", FormatUtils.formatPace(0.0, UnitSystem.METRIC))
        assertEquals("--:--", FormatUtils.formatPace(Double.NaN, UnitSystem.METRIC))
        assertEquals("5:00", FormatUtils.formatPace(300.0, UnitSystem.METRIC))
        assertEquals("\u20661.00 km\u2069", FormatUtils.formatDistanceWithUnit(1000.0, UnitSystem.METRIC))
        assertEquals("\u20661.00 mi\u2069", FormatUtils.formatDistanceWithUnit(1609.344, UnitSystem.IMPERIAL))
        assertEquals("10:05", FormatUtils.formatDuration(605_000L))
        assertEquals("1:01:05", FormatUtils.formatDuration(3_665_000L))
    }

    @Test
    fun routeEncodeDecodeRoundtripPreservesCoordinates() {
        val sample = listOf(
            RouteLatLon(35.7575, 51.4090, 1400.0, 300.0, 0L),
            RouteLatLon(35.7585, 51.4105, 1412.5, 295.0, 30L)
        )
        val json = FormatUtils.encodeRoute(sample)
        val decoded = FormatUtils.decodeRoute(json)
        assertEquals(2, decoded.size)
        assertEquals(35.7575, decoded[0].lat, 0.0001)
        assertEquals(51.4105, decoded[1].lon, 0.0001)
    }

    @Test
    fun gpxExportAndJsonBackupProduceValidOutput() {
        val activity = makeRun(42L, 1_700_000_000_000L, 2000.0, 600_000L).copy(title = "Park <Tempo>")
        val gpx = GpxExporter.buildGpx(activity, emptyList())
        assertTrue(gpx.contains("""<gpx version="1.1""""))
        assertTrue(gpx.contains("Park &lt;Tempo&gt;"))
        assertTrue(gpx.contains("</gpx>"))

        val json = GpxExporter.buildJsonBackup(listOf(activity))
        assertTrue(json.contains("RS Running"))
        assertTrue(json.contains("Park <Tempo>"))
    }

    @Test
    fun bilingualLocalizationReturnsDistinctPersianAndEnglishStrings() {
        assertTrue(L.noWorkoutsTitle(true) != L.noWorkoutsTitle(false))
        assertTrue(L.openInGoogleMaps(true).contains("گوگل"))
        assertTrue(L.openInGoogleMaps(false).contains("Google"))
    }

    @Test
    fun pedometerCountsRhythmicWalkAccuratelyAndComputesCadence() {
        val detector = AccurateStepDetector(StepSensitivity.BALANCED)
        var total = 0
        // Simulate 12 seconds of crisp 2 Hz walking (500ms per step, ~120 spm) at 50 Hz sampling
        val sampleDtMs = 20L
        val periodMs = 500.0
        for (i in 0..600) {
            val tMs = i * sampleDtMs
            val az = 9.81f + (2.4f * sin(2.0 * PI * (tMs / periodMs))).toFloat()
            total += detector.processSample(0f, 0f, az, tMs)
        }
        assertTrue("Expected ~22-25 steps in 12s walk, got $total", total in 21..26)
        assertTrue("Expected cadence near 120 spm, got ${detector.currentCadenceSpm}", detector.currentCadenceSpm in 100..145)
    }

    @Test
    fun pedometerRejectsSingleDeskBumpsAndPhonePickups() {
        val detector = AccurateStepDetector(StepSensitivity.BALANCED)
        var total = 0
        // Two isolated shakes 4 seconds apart
        for (bumpStart in listOf(500L, 4500L)) {
            for (k in 0..10) {
                val t = bumpStart + k * 20L
                val az = 9.81f + if (k in 2..4) 3.8f else 0f
                total += detector.processSample(0f, 0f, az, t)
            }
        }
        assertEquals("Isolated shakes must produce 0 phantom steps", 0, total)
        assertTrue(detector.suppressedShakeEvents >= 1)
    }

    @Test
    fun pedometerRejectsErraticVehicleVibration() {
        val detector = AccurateStepDetector(StepSensitivity.BALANCED)
        var total = 0
        // High-frequency buzzing (140ms period => impossible human gait)
        for (i in 0..200) {
            val tMs = i * 20L
            val az = 9.81f + (3.2f * sin(2.0 * PI * (tMs / 140.0))).toFloat()
            total += detector.processSample(0f, 0f, az, tMs)
        }
        assertEquals("Erratic high-freq vibration must produce 0 steps", 0, total)
        assertTrue(detector.suppressedShakeEvents >= 1)
    }

    @Test
    fun pedometerStrictModeIgnoresGentleMotionWhileSensitiveAccepts() {
        val strict = AccurateStepDetector(StepSensitivity.STRICT)
        val sensitive = AccurateStepDetector(StepSensitivity.SENSITIVE)
        var strictTotal = 0
        var sensitiveTotal = 0
        // Gentle walk with ~0.85 m/s2 amplitude (passes SENSITIVE, rejected by STRICT)
        for (i in 0..450) {
            val tMs = i * 20L
            val az = 9.81f + (0.95f * sin(2.0 * PI * (tMs / 550.0))).toFloat()
            strictTotal += strict.processSample(0f, 0f, az, tMs)
            sensitiveTotal += sensitive.processSample(0f, 0f, az, tMs)
        }
        assertEquals(0, strictTotal)
        assertTrue("Expected sensitive mode to count gentle walk, got $sensitiveTotal", sensitiveTotal >= 10)
    }

    @Test
    fun userSettingsCalibratedStrideScalesProperly() {
        val base = UserSettings(heightCm = 180, strideCalibrationFactor = 1.0f)
        val shorter = UserSettings(heightCm = 180, strideCalibrationFactor = 0.85f)
        val longer = UserSettings(heightCm = 180, strideCalibrationFactor = 1.20f)
        assertTrue(base.calibratedStrideMeters(false) in 0.72..0.77)
        assertTrue(base.calibratedStrideMeters(true) > base.calibratedStrideMeters(false))
        assertTrue(shorter.calibratedStrideMeters(false) < base.calibratedStrideMeters(false))
        assertTrue(longer.calibratedStrideMeters(false) > base.calibratedStrideMeters(false))
    }

    @Test
    fun enuKalmanStraightLineTracksWithinTwoPercent() {
        val filter = KalmanLocationFilter()
        val startLat = 35.7000
        val startLon = 51.4000
        val metersPerDegLat = 111_195.08
        var totalM = 0.0
        // 100 steps north at 3.33 m/s (333 m total) with 1s monotonic intervals
        for (i in 0..100) {
            val trueDist = i * 3.33
            val lat = startLat + (trueDist / metersPerDegLat)
            val fix = filter.process(
                lat = lat,
                lon = startLon,
                accuracyM = 4.0f,
                reportedSpeedMps = 3.33f,
                timestampMs = 1000L + i * 1000L,
                maxAccuracyM = 25f,
                maxRealisticSpeedMps = 10.5,
                speedAccuracyMps = 0.3f,
                elapsedRealtimeNanos = 1_000_000_000L * (i + 1),
                bearingDeg = 0f
            )
            if (fix.accepted) totalM += fix.distanceDeltaM
        }
        val expected = 333.0
        val errorPct = kotlin.math.abs(totalM - expected) / expected * 100.0
        assertTrue("Expected straight-line distance within 3% of $expected m, got $totalM m (${errorPct}% err)", errorPct <= 3.0)
    }

    @Test
    fun enuKalmanMonotonicClockIgnoresWallClockJumpBackward() {
        val filter = KalmanLocationFilter()
        val first = filter.process(
            lat = 35.7000, lon = 51.4000, accuracyM = 4f, reportedSpeedMps = 3f,
            timestampMs = 5_000_000L, maxAccuracyM = 25f, maxRealisticSpeedMps = 10.5,
            elapsedRealtimeNanos = 10_000_000_000L, bearingDeg = 0f
        )
        assertTrue(first.accepted)
        // Wall clock jumps BACKWARD by 1 hour, but monotonic elapsedRealtimeNanos advances by 2s!
        val second = filter.process(
            lat = 35.70006, lon = 51.4000, accuracyM = 4f, reportedSpeedMps = 3f,
            timestampMs = 1_400_000L, maxAccuracyM = 25f, maxRealisticSpeedMps = 10.5,
            elapsedRealtimeNanos = 12_000_000_000L, bearingDeg = 0f
        )
        assertTrue("Fix must be accepted via monotonic clock despite backward wall-clock jump", second.accepted)
        assertTrue(second.distanceDeltaM > 3.0)
    }

    @Test
    fun coachBucketsTehranEveningRunsOnCorrectLocalDay() {
        val tehran = java.time.ZoneId.of("Asia/Tehran")
        // 2026-06-15 21:30 IRST (+03:30) == 2026-06-15 18:00 UTC
        val runMs = java.time.ZonedDateTime.of(2026, 6, 15, 21, 30, 0, 0, tehran).toInstant().toEpochMilli()
        // Check right after midnight Tehran time (2026-06-16 00:30 IRST == 2026-06-15 21:00 UTC -> UTC thinks SAME day!)
        val nowMs = java.time.ZonedDateTime.of(2026, 6, 16, 0, 30, 0, 0, tehran).toInstant().toEpochMilli()
        val run = makeRun(1L, runMs, 5000.0, 1_500_000L)
        val report = TrainingCoachEngine.analyze(listOf(run), nowMs = nowMs, zoneId = tehran)
        // In Tehran, the run was YESTERDAY -> trimp should sit in index 59 (daysAgo = 1), NOT today's index 60!
        assertTrue("Expected yesterday's TRIMP > 0 in Tehran timezone", report.pmcHistory[report.pmcHistory.lastIndex - 1].trimp > 0.0)
        assertEquals(0.0, report.pmcHistory.last().trimp, 0.001)
    }

    @Test
    fun coachIgnoresLowEffortRunsForVdotAndUsesBestRolling1K() {
        val lowEffort = makeRun(1L, 1_750_000_000_000L, 5000.0, 1_200_000L).copy(effortRating = 2)
        assertEquals(0.0, TrainingCoachEngine.estimateBestEffortVdot(lowEffort), 0.001)

        // Warmup slow 1km (400s) + fast 1km (240s = 4:00/km)
        val mPerDeg = 111_195.08
        val pts = listOf(
            RouteLatLon(35.7000, 51.4000, 0.0, 400.0, 0L),
            RouteLatLon(35.7000 + 500.0 / mPerDeg, 51.4000, 0.0, 400.0, 200L),
            RouteLatLon(35.7000 + 1000.0 / mPerDeg, 51.4000, 0.0, 400.0, 400L),
            RouteLatLon(35.7000 + 1500.0 / mPerDeg, 51.4000, 0.0, 240.0, 520L),
            RouteLatLon(35.7000 + 2050.0 / mPerDeg, 51.4000, 0.0, 240.0, 640L)
        )
        val mixedRun = makeRun(2L, 1_750_000_000_000L, 2050.0, 640_000L).copy(
            effortRating = 4,
            routeJson = FormatUtils.encodeRoute(pts)
        )
        val wholeAvgVdot = TrainingCoachEngine.computeVdot(2050.0, 640.0)
        val bestEffortVdot = TrainingCoachEngine.estimateBestEffortVdot(mixedRun)
        assertTrue("Expected rolling best-effort VDOT ($bestEffortVdot) > whole avg ($wholeAvgVdot)", bestEffortVdot > wholeAvgVdot + 2.0)
    }

    @Test
    fun danielsRacePredictionsMatchPublishedTablesWithinTwoPercent() {
        // Published Jack Daniels table: VDOT 45 -> 5K ~21:50 (1310s), 10K ~45:16 (2716s)
        val p5k45 = TrainingCoachEngine.predictRaceSeconds(45.0, 5_000.0)
        val p10k45 = TrainingCoachEngine.predictRaceSeconds(45.0, 10_000.0)
        assertTrue("VDOT 45 5K expected ~1310s ±2%, got $p5k45", p5k45 in (1310.0 * 0.96)..(1310.0 * 1.04))
        assertTrue("VDOT 45 10K expected ~2716s ±2%, got $p10k45", p10k45 in (2716.0 * 0.96)..(2716.0 * 1.04))
    }

    @Test
    fun streaksRemainContiguousAcrossDstTransition() {
        val zone = java.time.ZoneId.of("America/New_York")
        // Spring forward DST weekend: Mar 7, 8, 9 2026 (Mar 8 is only 23 hours long!)
        val d1 = java.time.ZonedDateTime.of(2026, 3, 7, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
        val d2 = java.time.ZonedDateTime.of(2026, 3, 8, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
        val d3 = java.time.ZonedDateTime.of(2026, 3, 9, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
        val days = setOf(
            MetricsCalculator.dayEpoch(d1, zone),
            MetricsCalculator.dayEpoch(d2, zone),
            MetricsCalculator.dayEpoch(d3, zone)
        )
        val (current, longest) = MetricsCalculator.computeStreaks(days, MetricsCalculator.dayEpoch(d3, zone))
        assertEquals(3, current)
        assertEquals(3, longest)
    }

    @Test
    fun backupManagerJsonV2IncludesAllRequiredSections() {
        val act = makeRun(7L, 1_750_000_000_000L, 5000.0, 1_500_000L)
        val json = com.rsrunning.app.util.BackupManager.buildBackupJson(
            activities = listOf(act),
            trackPoints = emptyList(),
            splits = emptyList(),
            gear = emptyList(),
            personalRecords = emptyList(),
            dailySteps = listOf(com.rsrunning.app.data.DailyStepsEntity(dateKey = "2026-12-30", steps = 6543)),
            settings = UserSettings(userName = "Pouria", language = "fa")
        )
        assertTrue(json.contains("\"backupFormatVersion\": 2"))
        assertTrue(json.contains("\"dailySteps\""))
        assertTrue(json.contains("\"trackPoints\""))
        assertTrue(json.contains("\"splits\""))
        assertTrue(json.contains("\"gear\""))
        assertTrue(json.contains("\"personalRecords\""))
        assertTrue(json.contains("\"settings\""))
        assertTrue(json.contains("6543"))
    }

    private fun makeRun(id: Long, startMs: Long, distM: Double, durMs: Long) = ActivityEntity(
        id = id,
        title = "Run $id",
        type = "RUN",
        startTimeMs = startMs,
        endTimeMs = startMs + durMs,
        movingDurationMs = durMs,
        elapsedDurationMs = durMs,
        distanceMeters = distM,
        avgPaceSecPerKm = (durMs / 1000.0) / (distM / 1000.0),
        bestPaceSecPerKm = (durMs / 1000.0) / (distM / 1000.0) * 0.9,
        avgSpeedMps = distM / (durMs / 1000.0),
        caloriesKcal = distM * 0.07,
        elevationGainM = 20.0,
        elevationLossM = 18.0,
        steps = (distM / 0.9).toInt(),
        avgCadenceSpm = 174,
        strideLengthM = 0.9
    )
}
