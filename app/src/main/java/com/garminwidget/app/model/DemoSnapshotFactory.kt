package com.garminwidget.app.model

import java.time.LocalDate
import java.time.ZoneId

object DemoSnapshotFactory {
    fun create(date: LocalDate = LocalDate.now()): GarminSnapshot {
        val dateStr = date.toString()
        val zone = ZoneId.systemDefault()
        val dayStartMs = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val sleepStartMs = date.minusDays(1).atTime(23, 10).atZone(zone).toInstant().toEpochMilli()
        val sleepEndMs = date.atTime(7, 15).atZone(zone).toInstant().toEpochMilli()

        val batteryCurve = listOf(
            0 to 36, 2 to 54, 4 to 74, 6 to 88, 7 to 94,
            9 to 86, 11 to 79, 13 to 71, 15 to 64, 17 to 58
        ).map { (hour, level) ->
            BodyBatteryPoint(timestampMs = dayStartMs + hour * 3_600_000L, level = level)
        }

        val hrvReadings = listOf(
            "23:30" to 58, "00:30" to 62, "01:30" to 68, "02:30" to 65,
            "03:30" to 71, "04:30" to 66, "05:30" to 63, "06:30" to 60
        ).map { (label, value) -> HrvReadingPoint(label = label, value = value) }

        return GarminSnapshot(
            calendarDate = dateStr,
            syncedAtEpochMs = System.currentTimeMillis(),
            isDemo = true,
            dailySummary = DailySummaryData(
                calendarDate = dateStr,
                steps = 996,
                stepGoal = 10_000,
                distanceMeters = 780.0,
                caloriesTotal = 1840,
                caloriesActive = 340,
                caloriesResting = 1500,
                restingHeartRate = 52,
                minHeartRate = 48,
                maxHeartRate = 124,
                moderateMinutes = 18,
                vigorousMinutes = 8,
                stressAvg = 26,
                stressMax = 68,
                stressRestMillis = 32_400_000L,
                stressActivityMillis = 7_200_000L,
                stressLowMillis = 9_000_000L,
                stressMediumMillis = 3_600_000L,
                stressHighMillis = 900_000L,
                respirationAvg = 14.2,
                respirationMin = 11.0,
                respirationMax = 19.0,
                respirationLatest = 14.0,
                bodyBatteryLatest = 58,
                bodyBatteryMin = 36,
                bodyBatteryMax = 94,
                bodyBatteryCharged = 62,
                bodyBatteryDrained = 36,
                pulseOxAvg = 97.0,
                pulseOxLatest = null
            ),
            sleep = SleepData(
                calendarDate = dateStr,
                score = 90,
                durationSeconds = 28_200, // 7h 50m
                napSeconds = 0,
                deepSeconds = 5_700,      // 1h 35m
                lightSeconds = 15_600,    // 4h 20m
                remSeconds = 6_900,       // 1h 55m
                awakeSeconds = 900,       // 15m
                startTimestampGmtMs = sleepStartMs,
                endTimestampGmtMs = sleepEndMs,
                avgHeartRate = 51,
                avgSleepStress = 14.0,
                avgRespiration = 13.6,
                avgSpO2 = 96.0
            ),
            hrv = HrvData(
                calendarDate = dateStr,
                status = HrvStatus.BALANCED,
                lastNightAvg = 64,
                weeklyAvg = 62,
                baselineLowUpper = 46,
                baselineBalancedLow = 54,
                baselineBalancedUpper = 72,
                readings = hrvReadings
            ),
            bodyBatteryCurve = batteryCurve,
            recentActivities = listOf(
                ActivityData(
                    activityId = 1001L,
                    name = "Morning Run",
                    sportKey = "running",
                    startTimeLocal = "$dateStr 07:45:00",
                    durationSeconds = 1980.0,
                    distanceMeters = 6420.0,
                    averageSpeedMps = 3.24,
                    calories = 435.0,
                    averageHr = 148.0,
                    maxHr = 169.0,
                    aerobicTrainingEffect = 3.4,
                    anaerobicTrainingEffect = 0.6,
                    bodyBatteryDelta = -12
                ),
                ActivityData(
                    activityId = 1002L,
                    name = "Strength Training",
                    sportKey = "strength_training",
                    startTimeLocal = "${date.minusDays(1)} 17:20:00",
                    durationSeconds = 2700.0,
                    distanceMeters = 0.0,
                    averageSpeedMps = null,
                    calories = 310.0,
                    averageHr = 118.0,
                    maxHr = 149.0,
                    aerobicTrainingEffect = 2.1,
                    anaerobicTrainingEffect = 1.4,
                    bodyBatteryDelta = -9
                ),
                ActivityData(
                    activityId = 1003L,
                    name = "Evening Walk",
                    sportKey = "walking",
                    startTimeLocal = "${date.minusDays(2)} 18:10:00",
                    durationSeconds = 1620.0,
                    distanceMeters = 2450.0,
                    averageSpeedMps = 1.51,
                    calories = 142.0,
                    averageHr = 98.0,
                    maxHr = 112.0,
                    aerobicTrainingEffect = 1.2,
                    anaerobicTrainingEffect = 0.0,
                    bodyBatteryDelta = -4
                )
            )
        )
    }
}
