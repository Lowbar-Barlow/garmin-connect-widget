package com.garminwidget.app.widget

import androidx.annotation.DrawableRes
import com.garminwidget.app.R
import com.garminwidget.app.model.MetricType

object MetricIconMapper {
    @DrawableRes
    fun iconRes(metric: MetricType): Int = when (metric) {
        MetricType.SLEEP_SCORE -> R.drawable.ic_metric_sleep
        MetricType.BODY_BATTERY -> R.drawable.ic_metric_body_battery
        MetricType.STEPS -> R.drawable.ic_metric_steps
        MetricType.HRV_STATUS -> R.drawable.ic_metric_hrv_status
        MetricType.STRESS -> R.drawable.ic_metric_stress
        MetricType.RESTING_HR -> R.drawable.ic_metric_resting_hr
        MetricType.ACTIVE_CALORIES -> R.drawable.ic_metric_active_calories
        MetricType.INTENSITY_MINUTES -> R.drawable.ic_metric_intensity_minutes
        MetricType.HRV_MS -> R.drawable.ic_metric_hrv_ms
        MetricType.RESPIRATION -> R.drawable.ic_metric_respiration
        MetricType.SPO2 -> R.drawable.ic_metric_spo2
    }
}
