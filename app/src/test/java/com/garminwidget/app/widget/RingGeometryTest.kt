package com.garminwidget.app.widget

import com.garminwidget.app.model.DemoSnapshotFactory
import com.garminwidget.app.model.GarminSnapshot
import com.garminwidget.app.model.MetricType
import com.garminwidget.app.model.WidgetConfig
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RingGeometryTest {
    private val config = WidgetConfig()
    private val demo = DemoSnapshotFactory.create(LocalDate.of(2026, 12, 27))

    @Test
    fun defaultFourMetrics_matchScreenshotStylesAndAngles() {
        val sleep = RingGeometry.buildSpec(MetricType.SLEEP_SCORE, demo, config)
        assertEquals(RingStyle.FULL_GRADIENT, sleep.style)
        assertEquals(0.90f, sleep.progress, 0.001f)
        assertEquals(360f, sleep.maxSweepDeg, 0.001f)
        assertEquals("90", sleep.centerText)

        val bb = RingGeometry.buildSpec(MetricType.BODY_BATTERY, demo, config)
        assertEquals(RingStyle.OPEN_GAUGE, bb.style)
        assertEquals(0.58f, bb.progress, 0.001f)
        assertEquals(135f, bb.startAngleDeg, 0.001f)
        assertEquals(270f, bb.maxSweepDeg, 0.001f)

        val steps = RingGeometry.buildSpec(MetricType.STEPS, demo, config)
        assertEquals(RingStyle.GOAL_PROGRESS, steps.style)
        assertEquals(0.0996f, steps.progress, 0.001f)
        assertEquals("996", steps.centerText)

        val hrv = RingGeometry.buildSpec(MetricType.HRV_STATUS, demo, config)
        assertEquals(RingStyle.STATUS_BADGE, hrv.style)
        assertEquals("In Range", hrv.captionText)
        assertEquals(BadgeGlyph.CHECK, hrv.badgeGlyph)
    }

    @Test
    fun overGoalSteps_clampsProgressToOneAndFormatsCompact() {
        val highSteps = demo.copy(dailySummary = demo.dailySummary!!.copy(steps = 18500, stepGoal = 10000))
        val spec = RingGeometry.buildSpec(MetricType.STEPS, highSteps, config)
        assertEquals(1.0f, spec.progress, 0.001f)
        assertEquals("18.5k", spec.centerText)
    }

    @Test
    fun spo2AndHrvMs_scaleWithinConfiguredRanges() {
        val spo2 = RingGeometry.buildSpec(MetricType.SPO2, demo, config)
        assertEquals(0.85f, spo2.progress, 0.01f) // (97 - 80) / 20
        val hrvMs = RingGeometry.buildSpec(MetricType.HRV_MS, demo, config)
        assertEquals(RingStyle.OPEN_GAUGE, hrvMs.style)
        assertTrue(hrvMs.progress in 0f..1f)
    }

    @Test
    fun missingData_producesZeroProgressAndPlaceholder() {
        val empty = GarminSnapshot(calendarDate = "2026-12-27", syncedAtEpochMs = 0L, isDemo = false)
        val sleep = RingGeometry.buildSpec(MetricType.SLEEP_SCORE, empty, config)
        assertEquals(0f, sleep.progress, 0.001f)
        assertEquals("—", sleep.centerText)
        assertFalse(sleep.hasData)
    }
}
