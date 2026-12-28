package com.garminwidget.app.widget

import com.garminwidget.app.model.Layout4x3Mode
import com.garminwidget.app.model.MetricType

enum class WidgetLayoutBucket {
    COMPACT_2X2,
    STANDARD_4X2,
    EXPANDED_4X3_ACTIVITY,
    EXPANDED_4X3_GRID,
    LARGE_4X4
}

object WidgetLayoutSelector {
    fun resolve(
        widthDp: Float,
        heightDp: Float,
        mode4x3: Layout4x3Mode
    ): WidgetLayoutBucket {
        if (widthDp < 220f) return WidgetLayoutBucket.COMPACT_2X2
        return when {
            heightDp < 200f -> WidgetLayoutBucket.STANDARD_4X2
            heightDp < 300f -> when (mode4x3) {
                Layout4x3Mode.METRICS_AND_ACTIVITY -> WidgetLayoutBucket.EXPANDED_4X3_ACTIVITY
                Layout4x3Mode.EIGHT_METRICS -> WidgetLayoutBucket.EXPANDED_4X3_GRID
            }
            else -> WidgetLayoutBucket.LARGE_4X4
        }
    }

    fun visibleSlots(
        bucket: WidgetLayoutBucket,
        slots: List<MetricType>
    ): List<MetricType> {
        val count = when (bucket) {
            WidgetLayoutBucket.COMPACT_2X2,
            WidgetLayoutBucket.STANDARD_4X2,
            WidgetLayoutBucket.EXPANDED_4X3_ACTIVITY -> 4
            WidgetLayoutBucket.EXPANDED_4X3_GRID,
            WidgetLayoutBucket.LARGE_4X4 -> 8
        }
        return slots.take(count)
    }

    fun needsActivities(buckets: Collection<WidgetLayoutBucket>): Boolean {
        return buckets.any {
            it == WidgetLayoutBucket.EXPANDED_4X3_ACTIVITY || it == WidgetLayoutBucket.LARGE_4X4
        }
    }
}
