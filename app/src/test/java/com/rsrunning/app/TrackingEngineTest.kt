package com.rsrunning.app

import com.rsrunning.app.data.ActivityEntity
import com.rsrunning.app.domain.ActivityType
import com.rsrunning.app.domain.RouteLatLon
import com.rsrunning.app.domain.UnitSystem
import com.rsrunning.app.tracking.ElevationSmoother
import com.rsrunning.app.tracking.KalmanLocationFilter
import com.rsrunning.app.tracking.MetricsCalculator
import com.rsrunning.app.util.FormatUtils
import com.rsrunning.app.util.GpxExporter
import com.rsrunning.app.util.L
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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

        val normal = filter.process(35.757535, 51.4090, 4f, 3.5f, 2000L, 25f, 10.5)
        assertTrue(normal.accepted)
        assertTrue(normal.distanceDeltaM > 1.0)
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
    fun emptyDashboardStatsHaveZeroFakeNumbers() {
        val stats = MetricsCalculator.computeDashboardStats(emptyList(), 25f, 100f, 8000)
        assertEquals(0.0, stats.weekDistanceMeters, 0.001)
        assertEquals(0, stats.streakDays)
        assertEquals(0, stats.totalActivities)
        assertEquals(0, stats.progressPercent)
        assertEquals(0, stats.todaySteps)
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
        val activity = ActivityEntity(
            id = 42L,
            title = "Park <Tempo>",
            type = "RUN",
            startTimeMs = 1_700_000_000_000L,
            endTimeMs = 1_700_000_600_000L,
            movingDurationMs = 600_000L,
            elapsedDurationMs = 600_000L,
            distanceMeters = 2000.0,
            avgPaceSecPerKm = 300.0,
            bestPaceSecPerKm = 270.0,
            avgSpeedMps = 3.33,
            caloriesKcal = 140.0,
            elevationGainM = 20.0,
            elevationLossM = 18.0,
            steps = 2200,
            avgCadenceSpm = 175,
            strideLengthM = 0.91
        )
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
}
