package com.garminwidget.app.model

import kotlinx.serialization.Serializable
import java.util.Locale

@Serializable
enum class MetricType(
    val displayName: String,
    val shortName: String,
    val unitLabel: String
) {
    SLEEP_SCORE("Sleep Score", "Sleep", "score"),
    BODY_BATTERY("Body Battery", "Battery", "/ 100"),
    STEPS("Steps", "Steps", "steps"),
    HRV_STATUS("HRV Status", "HRV", "status"),
    STRESS("Stress", "Stress", "avg"),
    RESTING_HR("Resting HR", "RHR", "bpm"),
    ACTIVE_CALORIES("Active Calories", "Active", "kcal"),
    INTENSITY_MINUTES("Intensity Minutes", "Intensity", "min"),
    HRV_MS("Overnight HRV", "HRV ms", "ms"),
    RESPIRATION("Respiration", "Resp", "brpm"),
    SPO2("Pulse Ox (SpO2)", "SpO2", "%");
}

@Serializable
enum class HrvStatus {
    BALANCED,
    UNBALANCED,
    LOW,
    POOR,
    CALIBRATING,
    NONE
}

@Serializable
enum class GarminRegion(val displayName: String, val baseUrl: String) {
    GLOBAL("Global (garmin.com)", "https://personal.connectapi.garmin.com"),
    CHINA("China (garmin.cn)", "https://personal.connectapi.garmin.cn")
}

@Serializable
enum class Layout4x3Mode(val displayName: String) {
    METRICS_AND_ACTIVITY("4 Metrics + Latest Activity"),
    EIGHT_METRICS("8 Metrics Grid")
}

@Serializable
enum class RefreshInterval(val displayName: String, val minutes: Long?) {
    MIN_15("15 min", 15L),
    MIN_30("30 min", 30L),
    MIN_60("60 min", 60L),
    MANUAL("Manual only", null)
}

@Serializable
enum class UnitSystem(val displayName: String) {
    METRIC("Metric (km)"),
    IMPERIAL("Imperial (mi)");

    companion object {
        fun defaultForLocale(locale: Locale = Locale.getDefault()): UnitSystem {
            return when (locale.country.uppercase(Locale.US)) {
                "US", "LR", "MM" -> IMPERIAL
                else -> METRIC
            }
        }
    }
}

@Serializable
enum class AuthStatus {
    NOT_CONFIGURED,
    VALID,
    EXPIRED_OR_INVALID
}

@Serializable
data class WidgetConfig(
    val slots: List<MetricType> = DEFAULT_SLOTS,
    val layout4x3Mode: Layout4x3Mode = Layout4x3Mode.METRICS_AND_ACTIVITY,
    val refreshInterval: RefreshInterval = RefreshInterval.MIN_30,
    val unitSystem: UnitSystem = UnitSystem.defaultForLocale(),
    val region: GarminRegion = GarminRegion.GLOBAL,
    val activeCaloriesGoal: Int = 500,
    val intensityMinutesGoal: Int = 30,
    val demoModeEnabled: Boolean = true
) {
    companion object {
        val DEFAULT_SLOTS: List<MetricType> = listOf(
            MetricType.SLEEP_SCORE,
            MetricType.BODY_BATTERY,
            MetricType.STEPS,
            MetricType.HRV_STATUS,
            MetricType.STRESS,
            MetricType.RESTING_HR,
            MetricType.ACTIVE_CALORIES,
            MetricType.INTENSITY_MINUTES
        )
    }
}

@Serializable
data class DailySummaryData(
    val calendarDate: String? = null,
    val steps: Int? = null,
    val stepGoal: Int? = null,
    val distanceMeters: Double? = null,
    val caloriesTotal: Int? = null,
    val caloriesActive: Int? = null,
    val caloriesResting: Int? = null,
    val restingHeartRate: Int? = null,
    val minHeartRate: Int? = null,
    val maxHeartRate: Int? = null,
    val moderateMinutes: Int? = null,
    val vigorousMinutes: Int? = null,
    val stressAvg: Int? = null,
    val stressMax: Int? = null,
    val stressRestMillis: Long? = null,
    val stressActivityMillis: Long? = null,
    val stressLowMillis: Long? = null,
    val stressMediumMillis: Long? = null,
    val stressHighMillis: Long? = null,
    val respirationAvg: Double? = null,
    val respirationMin: Double? = null,
    val respirationMax: Double? = null,
    val respirationLatest: Double? = null,
    val bodyBatteryLatest: Int? = null,
    val bodyBatteryMin: Int? = null,
    val bodyBatteryMax: Int? = null,
    val bodyBatteryCharged: Int? = null,
    val bodyBatteryDrained: Int? = null,
    val pulseOxAvg: Double? = null,
    val pulseOxLatest: Double? = null
)

@Serializable
data class SleepData(
    val calendarDate: String? = null,
    val score: Int? = null,
    val durationSeconds: Int? = null,
    val napSeconds: Int? = null,
    val deepSeconds: Int? = null,
    val lightSeconds: Int? = null,
    val remSeconds: Int? = null,
    val awakeSeconds: Int? = null,
    val startTimestampGmtMs: Long? = null,
    val endTimestampGmtMs: Long? = null,
    val avgHeartRate: Int? = null,
    val avgSleepStress: Double? = null,
    val avgRespiration: Double? = null,
    val avgSpO2: Double? = null
)

@Serializable
data class HrvReadingPoint(
    val label: String,
    val value: Int
)

@Serializable
data class HrvData(
    val calendarDate: String? = null,
    val status: HrvStatus = HrvStatus.NONE,
    val lastNightAvg: Int? = null,
    val weeklyAvg: Int? = null,
    val baselineLowUpper: Int? = null,
    val baselineBalancedLow: Int? = null,
    val baselineBalancedUpper: Int? = null,
    val readings: List<HrvReadingPoint> = emptyList()
)

@Serializable
data class BodyBatteryPoint(
    val timestampMs: Long,
    val level: Int
)

@Serializable
data class ActivityData(
    val activityId: Long,
    val name: String,
    val sportKey: String,
    val startTimeLocal: String? = null,
    val durationSeconds: Double = 0.0,
    val distanceMeters: Double = 0.0,
    val averageSpeedMps: Double? = null,
    val calories: Double? = null,
    val averageHr: Double? = null,
    val maxHr: Double? = null,
    val aerobicTrainingEffect: Double? = null,
    val anaerobicTrainingEffect: Double? = null,
    val bodyBatteryDelta: Int? = null
)

@Serializable
data class GarminSnapshot(
    val calendarDate: String,
    val syncedAtEpochMs: Long,
    val isDemo: Boolean = false,
    val dailySummary: DailySummaryData? = null,
    val sleep: SleepData? = null,
    val hrv: HrvData? = null,
    val bodyBatteryCurve: List<BodyBatteryPoint> = emptyList(),
    val recentActivities: List<ActivityData> = emptyList()
)
