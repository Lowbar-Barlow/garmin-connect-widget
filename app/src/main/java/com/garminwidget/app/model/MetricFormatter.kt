package com.garminwidget.app.model

import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

object MetricFormatter {
    const val MISSING_VALUE = "—"
    const val DEFAULT_STEP_GOAL = 10_000

    fun formatStepsCompact(steps: Int): String {
        val clamped = steps.coerceAtLeast(0)
        return if (clamped >= 10_000) {
            String.format(Locale.US, "%.1fk", clamped / 1000.0)
        } else {
            NumberFormat.getIntegerInstance(Locale.US).format(clamped)
        }
    }

    fun mapHrvStatus(raw: String?): HrvStatus {
        return when (raw?.trim()?.uppercase(Locale.US)) {
            "BALANCED" -> HrvStatus.BALANCED
            "UNBALANCED" -> HrvStatus.UNBALANCED
            "LOW" -> HrvStatus.LOW
            "POOR" -> HrvStatus.POOR
            "CALIBRATING" -> HrvStatus.CALIBRATING
            else -> HrvStatus.NONE
        }
    }

    fun hrvStatusCaption(status: HrvStatus): String {
        return when (status) {
            HrvStatus.BALANCED -> "In Range"
            HrvStatus.UNBALANCED -> "Unbalanced"
            HrvStatus.LOW -> "Low"
            HrvStatus.POOR -> "Poor"
            HrvStatus.CALIBRATING -> "Calibrating"
            HrvStatus.NONE -> "No Data"
        }
    }

    fun weightedIntensityMinutes(summary: DailySummaryData?): Int? {
        if (summary == null) return null
        val mod = summary.moderateMinutes
        val vig = summary.vigorousMinutes
        if (mod == null && vig == null) return null
        return (mod ?: 0) + 2 * (vig ?: 0)
    }

    fun effectiveSpO2(snapshot: GarminSnapshot): Int? {
        val daily = snapshot.dailySummary?.pulseOxAvg ?: snapshot.dailySummary?.pulseOxLatest
        val sleep = snapshot.sleep?.avgSpO2
        return (daily ?: sleep)?.roundToInt()
    }

    fun formatWidgetValue(metric: MetricType, snapshot: GarminSnapshot): String {
        val summary = snapshot.dailySummary
        return when (metric) {
            MetricType.SLEEP_SCORE -> snapshot.sleep?.score?.toString() ?: MISSING_VALUE
            MetricType.BODY_BATTERY -> summary?.bodyBatteryLatest?.toString() ?: MISSING_VALUE
            MetricType.STEPS -> summary?.steps?.let(::formatStepsCompact) ?: MISSING_VALUE
            MetricType.HRV_STATUS -> hrvStatusCaption(snapshot.hrv?.status ?: HrvStatus.NONE)
            MetricType.STRESS -> summary?.stressAvg?.toString() ?: MISSING_VALUE
            MetricType.RESTING_HR -> summary?.restingHeartRate?.toString() ?: MISSING_VALUE
            MetricType.ACTIVE_CALORIES -> summary?.caloriesActive?.toString() ?: MISSING_VALUE
            MetricType.INTENSITY_MINUTES -> weightedIntensityMinutes(summary)?.toString() ?: MISSING_VALUE
            MetricType.HRV_MS -> snapshot.hrv?.lastNightAvg?.toString() ?: MISSING_VALUE
            MetricType.RESPIRATION -> (summary?.respirationLatest ?: summary?.respirationAvg)
                ?.roundToInt()?.toString() ?: MISSING_VALUE
            MetricType.SPO2 -> effectiveSpO2(snapshot)?.let { "$it%" } ?: MISSING_VALUE
        }
    }

    fun formatDurationSeconds(seconds: Int): String {
        if (seconds <= 0) return "0m"
        val totalMinutes = seconds / 60
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
            hours > 0 -> "${hours}h"
            else -> "${minutes}m"
        }
    }

    fun formatDistance(meters: Double, unitSystem: UnitSystem): String {
        if (meters <= 0.0) return "—"
        return when (unitSystem) {
            UnitSystem.METRIC -> String.format(Locale.US, "%.2f km", meters / 1000.0)
            UnitSystem.IMPERIAL -> String.format(Locale.US, "%.2f mi", meters / 1609.344)
        }
    }

    fun formatPace(speedMps: Double?, unitSystem: UnitSystem): String {
        if (speedMps == null || speedMps <= 0.05) return "—"
        val metersPerUnit = if (unitSystem == UnitSystem.IMPERIAL) 1609.344 else 1000.0
        val secondsPerUnit = (metersPerUnit / speedMps).roundToInt()
        val mins = secondsPerUnit / 60
        val secs = secondsPerUnit % 60
        val suffix = if (unitSystem == UnitSystem.IMPERIAL) "/mi" else "/km"
        return String.format(Locale.US, "%d:%02d %s", mins, secs, suffix)
    }

    fun formatTimeOfDay(epochMs: Long?, zoneId: ZoneId = ZoneId.systemDefault()): String {
        if (epochMs == null) return "—"
        return Instant.ofEpochMilli(epochMs)
            .atZone(zoneId)
            .format(DateTimeFormatter.ofPattern("h:mm a", Locale.US))
    }

    fun formatRelativeSync(syncedAtEpochMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (syncedAtEpochMs <= 0L) return "Not synced yet"
        val diffMin = ((nowMs - syncedAtEpochMs) / 60_000L).coerceAtLeast(0L)
        return when {
            diffMin < 1L -> "Synced just now"
            diffMin < 60L -> "Synced ${diffMin}m ago"
            else -> "Synced ${diffMin / 60L}h ago"
        }
    }
}
