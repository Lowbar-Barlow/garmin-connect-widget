package com.garminwidget.app.model

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class MetricFormatterTest {
    @Test
    fun formatStepsCompact_formatsBelowAndAboveTenThousand() {
        assertEquals("996", MetricFormatter.formatStepsCompact(996))
        assertEquals("9,999", MetricFormatter.formatStepsCompact(9999))
        assertEquals("10.0k", MetricFormatter.formatStepsCompact(10000))
        assertEquals("18.5k", MetricFormatter.formatStepsCompact(18500))
    }

    @Test
    fun mapHrvStatus_mapsAllKnownAndUnknownStatuses() {
        assertEquals("In Range", MetricFormatter.hrvStatusCaption(MetricFormatter.mapHrvStatus("BALANCED")))
        assertEquals("Unbalanced", MetricFormatter.hrvStatusCaption(MetricFormatter.mapHrvStatus("UNBALANCED")))
        assertEquals("Low", MetricFormatter.hrvStatusCaption(MetricFormatter.mapHrvStatus("LOW")))
        assertEquals("Poor", MetricFormatter.hrvStatusCaption(MetricFormatter.mapHrvStatus("POOR")))
        assertEquals("Calibrating", MetricFormatter.hrvStatusCaption(MetricFormatter.mapHrvStatus("CALIBRATING")))
        assertEquals("No Data", MetricFormatter.hrvStatusCaption(MetricFormatter.mapHrvStatus("NONE")))
        assertEquals("No Data", MetricFormatter.hrvStatusCaption(MetricFormatter.mapHrvStatus(null)))
    }

    @Test
    fun weightedIntensityMinutes_doublesVigorous() {
        val summary = DailySummaryData(moderateMinutes = 15, vigorousMinutes = 12)
        assertEquals(39, MetricFormatter.weightedIntensityMinutes(summary))
    }

    @Test
    fun effectiveSpO2_prefersDailyPulseOxAndFallsBackToSleep() {
        val withBoth = DemoSnapshotFactory.create(LocalDate.of(2026, 12, 27))
        assertEquals(97, MetricFormatter.effectiveSpO2(withBoth))
        val sleepOnly = withBoth.copy(dailySummary = withBoth.dailySummary?.copy(pulseOxAvg = null))
        assertEquals(96, MetricFormatter.effectiveSpO2(sleepOnly))
    }

    @Test
    fun demoSnapshot_matchesReferenceScreenshotValues() {
        val demo = DemoSnapshotFactory.create(LocalDate.of(2026, 12, 27))
        assertEquals("90", MetricFormatter.formatWidgetValue(MetricType.SLEEP_SCORE, demo))
        assertEquals("58", MetricFormatter.formatWidgetValue(MetricType.BODY_BATTERY, demo))
        assertEquals("996", MetricFormatter.formatWidgetValue(MetricType.STEPS, demo))
        assertEquals("In Range", MetricFormatter.formatWidgetValue(MetricType.HRV_STATUS, demo))
    }

    @Test
    fun missingData_rendersEmDashPlaceholder() {
        val empty = GarminSnapshot(calendarDate = "2026-12-27", syncedAtEpochMs = 0L, isDemo = false)
        assertEquals("—", MetricFormatter.formatWidgetValue(MetricType.SLEEP_SCORE, empty))
        assertEquals("—", MetricFormatter.formatWidgetValue(MetricType.STEPS, empty))
        assertEquals("No Data", MetricFormatter.formatWidgetValue(MetricType.HRV_STATUS, empty))
    }
}
