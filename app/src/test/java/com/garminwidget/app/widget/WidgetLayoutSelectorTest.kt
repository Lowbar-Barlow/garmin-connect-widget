package com.garminwidget.app.widget

import com.garminwidget.app.model.Layout4x3Mode
import com.garminwidget.app.model.WidgetConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetLayoutSelectorTest {
    @Test
    fun resolve_mapsBreakpointsToExpectedBuckets() {
        assertEquals(
            WidgetLayoutBucket.COMPACT_2X2,
            WidgetLayoutSelector.resolve(170f, 150f, Layout4x3Mode.METRICS_AND_ACTIVITY)
        )
        assertEquals(
            WidgetLayoutBucket.STANDARD_4X2,
            WidgetLayoutSelector.resolve(300f, 140f, Layout4x3Mode.METRICS_AND_ACTIVITY)
        )
        assertEquals(
            WidgetLayoutBucket.EXPANDED_4X3_ACTIVITY,
            WidgetLayoutSelector.resolve(300f, 220f, Layout4x3Mode.METRICS_AND_ACTIVITY)
        )
        assertEquals(
            WidgetLayoutBucket.EXPANDED_4X3_GRID,
            WidgetLayoutSelector.resolve(300f, 220f, Layout4x3Mode.EIGHT_METRICS)
        )
        assertEquals(
            WidgetLayoutBucket.LARGE_4X4,
            WidgetLayoutSelector.resolve(300f, 320f, Layout4x3Mode.METRICS_AND_ACTIVITY)
        )
    }

    @Test
    fun visibleSlots_returnsFourForCompactStandardAnd4x3ActivityAndEightForGridAndLarge() {
        val slots = WidgetConfig.DEFAULT_SLOTS
        assertEquals(4, WidgetLayoutSelector.visibleSlots(WidgetLayoutBucket.COMPACT_2X2, slots).size)
        assertEquals(4, WidgetLayoutSelector.visibleSlots(WidgetLayoutBucket.STANDARD_4X2, slots).size)
        assertEquals(4, WidgetLayoutSelector.visibleSlots(WidgetLayoutBucket.EXPANDED_4X3_ACTIVITY, slots).size)
        assertEquals(8, WidgetLayoutSelector.visibleSlots(WidgetLayoutBucket.EXPANDED_4X3_GRID, slots).size)
        assertEquals(8, WidgetLayoutSelector.visibleSlots(WidgetLayoutBucket.LARGE_4X4, slots).size)
    }

    @Test
    fun responsiveSizes_fitStandard4x2PhoneCellsAndMatchBreakpoints() {
        // Standard 4x2 cell on 360dp phone is ~250x120dp; STANDARD_SIZE must fit inside it
        assertTrue(GarminWidget.STANDARD_SIZE.width.value <= 250f)
        assertTrue(GarminWidget.STANDARD_SIZE.height.value <= 120f)
        assertEquals(
            WidgetLayoutBucket.STANDARD_4X2,
            WidgetLayoutSelector.resolve(
                GarminWidget.STANDARD_SIZE.width.value,
                GarminWidget.STANDARD_SIZE.height.value,
                Layout4x3Mode.METRICS_AND_ACTIVITY
            )
        )
        assertEquals(
            WidgetLayoutBucket.COMPACT_2X2,
            WidgetLayoutSelector.resolve(
                GarminWidget.COMPACT_SIZE.width.value,
                GarminWidget.COMPACT_SIZE.height.value,
                Layout4x3Mode.METRICS_AND_ACTIVITY
            )
        )
    }

    @Test
    fun needsActivities_reflectsPlacedWidgetBucketsNotJust4x3Mode() {
        assertFalse(WidgetLayoutSelector.needsActivities(listOf(WidgetLayoutBucket.STANDARD_4X2)))
        assertTrue(WidgetLayoutSelector.needsActivities(listOf(WidgetLayoutBucket.LARGE_4X4)))
        assertTrue(WidgetLayoutSelector.needsActivities(listOf(WidgetLayoutBucket.STANDARD_4X2, WidgetLayoutBucket.EXPANDED_4X3_ACTIVITY)))
        assertFalse(WidgetLayoutSelector.needsActivities(listOf(WidgetLayoutBucket.EXPANDED_4X3_GRID)))
    }
}
