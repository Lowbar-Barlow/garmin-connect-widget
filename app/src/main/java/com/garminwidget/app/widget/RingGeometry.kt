package com.garminwidget.app.widget

import com.garminwidget.app.model.GarminSnapshot
import com.garminwidget.app.model.HrvStatus
import com.garminwidget.app.model.MetricFormatter
import com.garminwidget.app.model.MetricType
import com.garminwidget.app.model.WidgetConfig

enum class RingStyle {
    FULL_GRADIENT,
    OPEN_GAUGE,
    GOAL_PROGRESS,
    STATUS_BADGE
}

enum class BadgeGlyph {
    CHECK,
    EXCLAMATION,
    DOWN_ARROW,
    ELLIPSIS,
    DASH
}

data class RingRenderSpec(
    val style: RingStyle,
    val progress: Float,
    val startAngleDeg: Float,
    val maxSweepDeg: Float,
    val primaryColorArgb: Int,
    val gradientStartArgb: Int? = null,
    val gradientEndArgb: Int? = null,
    val centerText: String,
    val captionText: String? = null,
    val badgeGlyph: BadgeGlyph? = null,
    val hasData: Boolean
)

object WidgetColors {
    const val OUTER_SURFACE: Int = 0xFF16171A.toInt()
    const val INNER_TILE: Int = 0xFF202226.toInt()
    const val TRACK: Int = 0xFF34373D.toInt()
    const val ACCENT_BLUE: Int = 0xFF4A8CFF.toInt()
    const val SLEEP_PURPLE: Int = 0xFFC04BFF.toInt()
    const val STRESS_ORANGE: Int = 0xFFFFA726.toInt()
    const val HR_RED: Int = 0xFFEF5350.toInt()
    const val CALORIES_CORAL: Int = 0xFFFF7043.toInt()
    const val INTENSITY_TEAL: Int = 0xFF26C6DA.toInt()
    const val RESPIRATION_GREEN: Int = 0xFF66BB6A.toInt()
    const val SPO2_SKY: Int = 0xFF42A5F5.toInt()
    const val AMBER: Int = 0xFFF5A623.toInt()
    const val MUTED_GRAY: Int = 0xFF5F6368.toInt()
    const val TEXT_PRIMARY: Int = 0xFFF1F3F4.toInt()
    const val TEXT_SECONDARY: Int = 0xFF9AA0A6.toInt()
}

object RingGeometry {
    private fun normalize(value: Float, min: Float, max: Float): Float {
        if (max <= min) return 0f
        return ((value - min) / (max - min)).coerceIn(0f, 1f)
    }

    private fun hrvColor(status: HrvStatus): Int = when (status) {
        HrvStatus.BALANCED -> WidgetColors.ACCENT_BLUE
        HrvStatus.UNBALANCED -> WidgetColors.AMBER
        HrvStatus.LOW, HrvStatus.POOR -> WidgetColors.HR_RED
        HrvStatus.CALIBRATING, HrvStatus.NONE -> WidgetColors.MUTED_GRAY
    }

    private fun hrvGlyph(status: HrvStatus): BadgeGlyph = when (status) {
        HrvStatus.BALANCED -> BadgeGlyph.CHECK
        HrvStatus.UNBALANCED -> BadgeGlyph.EXCLAMATION
        HrvStatus.LOW, HrvStatus.POOR -> BadgeGlyph.DOWN_ARROW
        HrvStatus.CALIBRATING -> BadgeGlyph.ELLIPSIS
        HrvStatus.NONE -> BadgeGlyph.DASH
    }

    fun buildSpec(
        metric: MetricType,
        snapshot: GarminSnapshot,
        config: WidgetConfig
    ): RingRenderSpec {
        val summary = snapshot.dailySummary
        val centerText = MetricFormatter.formatWidgetValue(metric, snapshot)

        return when (metric) {
            MetricType.SLEEP_SCORE -> {
                val score = snapshot.sleep?.score
                RingRenderSpec(
                    style = RingStyle.FULL_GRADIENT,
                    progress = if (score != null) normalize(score.toFloat(), 0f, 100f) else 0f,
                    startAngleDeg = -90f,
                    maxSweepDeg = 360f,
                    primaryColorArgb = WidgetColors.ACCENT_BLUE,
                    gradientStartArgb = WidgetColors.SLEEP_PURPLE,
                    gradientEndArgb = WidgetColors.ACCENT_BLUE,
                    centerText = centerText,
                    hasData = score != null
                )
            }

            MetricType.BODY_BATTERY -> {
                val level = summary?.bodyBatteryLatest
                RingRenderSpec(
                    style = RingStyle.OPEN_GAUGE,
                    progress = if (level != null) normalize(level.toFloat(), 0f, 100f) else 0f,
                    startAngleDeg = 135f,
                    maxSweepDeg = 270f,
                    primaryColorArgb = WidgetColors.ACCENT_BLUE,
                    centerText = centerText,
                    hasData = level != null
                )
            }

            MetricType.STEPS -> {
                val steps = summary?.steps
                val goal = (summary?.stepGoal ?: MetricFormatter.DEFAULT_STEP_GOAL).coerceAtLeast(1)
                RingRenderSpec(
                    style = RingStyle.GOAL_PROGRESS,
                    progress = if (steps != null) (steps.toFloat() / goal.toFloat()).coerceIn(0f, 1f) else 0f,
                    startAngleDeg = -90f,
                    maxSweepDeg = 360f,
                    primaryColorArgb = WidgetColors.ACCENT_BLUE,
                    centerText = centerText,
                    hasData = steps != null
                )
            }

            MetricType.HRV_STATUS -> {
                val status = snapshot.hrv?.status ?: HrvStatus.NONE
                RingRenderSpec(
                    style = RingStyle.STATUS_BADGE,
                    progress = if (status == HrvStatus.NONE) 0f else 1f,
                    startAngleDeg = -90f,
                    maxSweepDeg = 360f,
                    primaryColorArgb = hrvColor(status),
                    centerText = "",
                    captionText = MetricFormatter.hrvStatusCaption(status),
                    badgeGlyph = hrvGlyph(status),
                    hasData = status != HrvStatus.NONE
                )
            }

            MetricType.STRESS -> {
                val stress = summary?.stressAvg
                RingRenderSpec(
                    style = RingStyle.OPEN_GAUGE,
                    progress = if (stress != null) normalize(stress.toFloat(), 0f, 100f) else 0f,
                    startAngleDeg = 135f,
                    maxSweepDeg = 270f,
                    primaryColorArgb = WidgetColors.STRESS_ORANGE,
                    centerText = centerText,
                    hasData = stress != null
                )
            }

            MetricType.RESTING_HR -> {
                val rhr = summary?.restingHeartRate
                RingRenderSpec(
                    style = RingStyle.OPEN_GAUGE,
                    progress = if (rhr != null) normalize(rhr.toFloat(), 35f, 100f) else 0f,
                    startAngleDeg = 135f,
                    maxSweepDeg = 270f,
                    primaryColorArgb = WidgetColors.HR_RED,
                    centerText = centerText,
                    hasData = rhr != null
                )
            }

            MetricType.ACTIVE_CALORIES -> {
                val active = summary?.caloriesActive
                val goal = config.activeCaloriesGoal.coerceAtLeast(1)
                RingRenderSpec(
                    style = RingStyle.GOAL_PROGRESS,
                    progress = if (active != null) (active.toFloat() / goal.toFloat()).coerceIn(0f, 1f) else 0f,
                    startAngleDeg = -90f,
                    maxSweepDeg = 360f,
                    primaryColorArgb = WidgetColors.CALORIES_CORAL,
                    centerText = centerText,
                    hasData = active != null
                )
            }

            MetricType.INTENSITY_MINUTES -> {
                val mins = MetricFormatter.weightedIntensityMinutes(summary)
                val goal = config.intensityMinutesGoal.coerceAtLeast(1)
                RingRenderSpec(
                    style = RingStyle.GOAL_PROGRESS,
                    progress = if (mins != null) (mins.toFloat() / goal.toFloat()).coerceIn(0f, 1f) else 0f,
                    startAngleDeg = -90f,
                    maxSweepDeg = 360f,
                    primaryColorArgb = WidgetColors.INTENSITY_TEAL,
                    centerText = centerText,
                    hasData = mins != null
                )
            }

            MetricType.HRV_MS -> {
                val hrv = snapshot.hrv
                val value = hrv?.lastNightAvg
                val low = (hrv?.baselineLowUpper ?: 20).toFloat()
                val high = (hrv?.baselineBalancedUpper ?: 100).toFloat().coerceAtLeast(low + 10f)
                RingRenderSpec(
                    style = RingStyle.OPEN_GAUGE,
                    progress = if (value != null) normalize(value.toFloat(), low, high) else 0f,
                    startAngleDeg = 135f,
                    maxSweepDeg = 270f,
                    primaryColorArgb = hrvColor(hrv?.status ?: HrvStatus.BALANCED),
                    centerText = centerText,
                    hasData = value != null
                )
            }

            MetricType.RESPIRATION -> {
                val resp = summary?.respirationLatest ?: summary?.respirationAvg
                RingRenderSpec(
                    style = RingStyle.OPEN_GAUGE,
                    progress = if (resp != null) normalize(resp.toFloat(), 10f, 25f) else 0f,
                    startAngleDeg = 135f,
                    maxSweepDeg = 270f,
                    primaryColorArgb = WidgetColors.RESPIRATION_GREEN,
                    centerText = centerText,
                    hasData = resp != null
                )
            }

            MetricType.SPO2 -> {
                val spo2 = MetricFormatter.effectiveSpO2(snapshot)
                RingRenderSpec(
                    style = RingStyle.OPEN_GAUGE,
                    progress = if (spo2 != null) normalize(spo2.toFloat(), 80f, 100f) else 0f,
                    startAngleDeg = 135f,
                    maxSweepDeg = 270f,
                    primaryColorArgb = WidgetColors.SPO2_SKY,
                    centerText = centerText,
                    hasData = spo2 != null
                )
            }
        }
    }
}
