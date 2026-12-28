package com.garminwidget.app.data.store

import com.garminwidget.app.model.MetricType
import com.garminwidget.app.model.WidgetConfig
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetConfigTest {
    @Test
    fun setSlotMetric_replacesWithUnusedMetricAndKeepsEightSlots() {
        val slots = WidgetConfig.DEFAULT_SLOTS
        val updated = WidgetConfigMutator.setSlotMetric(slots, 1, MetricType.SPO2)
        assertEquals(8, updated.size)
        assertEquals(8, updated.toSet().size)
        assertEquals(MetricType.SPO2, updated[1])
        assertEquals(MetricType.SLEEP_SCORE, updated[0])
    }

    @Test
    fun setSlotMetric_swapsWhenMetricAlreadyPresentInAnotherSlot() {
        val slots = WidgetConfig.DEFAULT_SLOTS // [SLEEP_SCORE, BODY_BATTERY, STEPS, HRV_STATUS, ...]
        val updated = WidgetConfigMutator.setSlotMetric(slots, 0, MetricType.STEPS)
        assertEquals(8, updated.size)
        assertEquals(8, updated.toSet().size)
        assertEquals(MetricType.STEPS, updated[0])
        assertEquals(MetricType.SLEEP_SCORE, updated[2])
    }

    @Test
    fun moveSlot_reordersAndHandlesOutOfBoundsSafely() {
        val slots = WidgetConfig.DEFAULT_SLOTS
        val moved = WidgetConfigMutator.moveSlot(slots, 0, 1)
        assertEquals(MetricType.BODY_BATTERY, moved[0])
        assertEquals(MetricType.SLEEP_SCORE, moved[1])
        assertEquals(slots, WidgetConfigMutator.moveSlot(slots, -1, 2))
        assertEquals(slots, WidgetConfigMutator.moveSlot(slots, 0, 99))
    }
}
