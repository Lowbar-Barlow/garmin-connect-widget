package com.garminwidget.app.data.api

import com.garminwidget.app.model.HrvStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GarminJsonParsersTest {
    @Test
    fun parseDailySummary_unwrapsDataObjectAndBareArrayAndEmptyList() {
        val rowJson = """
            {
              "calendarDate": "2026-12-27",
              "movement": { "steps": { "value": 996, "distanceInMeters": 780.5 } },
              "calories": { "burnedTotal": 1820, "burnedActive": 320, "burnedResting": 1500 },
              "heartRate": { "restingValue": 52, "minValue": 48, "maxValue": 132 },
              "intensityMinutes": { "moderate": 15, "vigorous": 10 },
              "stress": { "avgLevel": 28, "maxLevel": 74, "restDurationInMillis": 28800000 },
              "respiration": { "avgValue": 14.2 },
              "bodyBattery": { "latestValue": 58, "minValue": 24, "maxValue": 94, "chargedValue": 65, "drainedValue": 41 },
              "pulseOx": { "avgValue": 97.0 }
            }
        """.trimIndent()

        val wrapped = GarminJsonParsers.parseDailySummary("""{"data": [$rowJson]}""", "2026-12-27")
        assertNotNull(wrapped)
        assertEquals(996, wrapped!!.steps)
        assertEquals(58, wrapped.bodyBatteryLatest)
        assertEquals(52, wrapped.restingHeartRate)
        assertEquals(320, wrapped.caloriesActive)
        assertEquals(15, wrapped.moderateMinutes)
        assertEquals(10, wrapped.vigorousMinutes)
        assertEquals(97.0, wrapped.pulseOxAvg!!, 0.01)

        val bare = GarminJsonParsers.parseDailySummary("""[$rowJson]""", "2026-12-27")
        assertNotNull(bare)
        assertEquals(996, bare!!.steps)

        assertNull(GarminJsonParsers.parseDailySummary("""{"data": []}""", "2026-12-27"))
    }

    @Test
    fun parseDailySleep_handlesRootAndNestedDailySleepDto() {
        val rootJson = """
            {
              "calendarDate": "2026-12-27",
              "sleepStartTimestampGMT": 1766790600000,
              "sleepEndTimestampGMT": 1766819700000,
              "sleepTimeSeconds": 28200,
              "deepSleepSeconds": 5700,
              "lightSleepSeconds": 15600,
              "remSleepSeconds": 6900,
              "awakeSleepSeconds": 900,
              "sleepScores": { "overall": { "value": 90 } },
              "avgHeartRate": 51,
              "avgSleepStress": 14.0,
              "averageRespirationValue": 13.6,
              "averageSpO2Value": 96.0
            }
        """.trimIndent()

        val fromRoot = GarminJsonParsers.parseDailySleep(rootJson)
        assertNotNull(fromRoot)
        assertEquals(90, fromRoot!!.score)
        assertEquals(28200, fromRoot.durationSeconds)
        assertEquals(1766790600000L, fromRoot.startTimestampGmtMs)

        val fromNested = GarminJsonParsers.parseDailySleep("""{"dailySleepDTO": $rootJson}""")
        assertNotNull(fromNested)
        assertEquals(90, fromNested!!.score)
        assertEquals(5700, fromNested.deepSeconds)
    }

    @Test
    fun parseDailyHrv_extractsSummaryBaselineAndReadings() {
        val hrvJson = """
            {
              "hrvSummary": {
                "calendarDate": "2026-12-27",
                "weeklyAvg": 61,
                "lastNightAvg": 64,
                "status": "BALANCED",
                "baseline": {
                  "lowUpper": 46,
                  "balancedLow": 54,
                  "balancedUpper": 72
                }
              },
              "hrvReadings": [
                { "hrvValue": 60, "readingTimeLocal": "2026-12-27T01:00:00" },
                { "hrvValue": 68, "readingTimeLocal": "2026-12-27T02:00:00" }
              ]
            }
        """.trimIndent()

        val hrv = GarminJsonParsers.parseDailyHrv(hrvJson)
        assertNotNull(hrv)
        assertEquals(HrvStatus.BALANCED, hrv!!.status)
        assertEquals(64, hrv.lastNightAvg)
        assertEquals(61, hrv.weeklyAvg)
        assertEquals(54, hrv.baselineBalancedLow)
        assertEquals(2, hrv.readings.size)
        assertEquals(60, hrv.readings[0].value)
    }

    @Test
    fun parseBodyBatteryCurve_skipsNullLevels() {
        val json = """
            [
              {
                "date": "2026-12-27",
                "bodyBatteryValuesArray": [
                  [1766800000000, 94],
                  [1766803600000, null],
                  [1766807200000, 58]
                ]
              }
            ]
        """.trimIndent()

        val points = GarminJsonParsers.parseBodyBatteryCurve(json)
        assertEquals(2, points.size)
        assertEquals(94, points[0].level)
        assertEquals(58, points[1].level)
    }

    @Test
    fun parseRecentActivities_mapsUnitsAndFields() {
        val json = """
            [
              {
                "activityId": 42,
                "activityName": "Morning Run",
                "activityType": { "typeKey": "running" },
                "startTimeLocal": "2026-12-27 07:45:00",
                "duration": 1800.0,
                "distance": 5000.0,
                "averageSpeed": 2.78,
                "calories": 380.0,
                "averageHR": 146.0,
                "maxHR": 168.0,
                "aerobicTrainingEffect": 3.2,
                "differenceBodyBattery": -10
              }
            ]
        """.trimIndent()

        val activities = GarminJsonParsers.parseRecentActivities(json)
        assertEquals(1, activities.size)
        assertEquals("Morning Run", activities[0].name)
        assertEquals("running", activities[0].sportKey)
        assertEquals(5000.0, activities[0].distanceMeters, 0.01)
        assertEquals(-10, activities[0].bodyBatteryDelta)
    }

    @Test
    fun parsers_handleNonPrimitiveFieldTypesSpaceTimestampsEpochHrvAndFloatBattery() {
        val weirdSummary = """
            {
              "data": [{
                "calendarDate": "2026-12-27",
                "movement": { "steps": { "value": 420, "distanceInMeters": {"unexpected": 1} } },
                "bodyBattery": { "latestValue": [1, 2] }
              }]
            }
        """.trimIndent()
        val summary = GarminJsonParsers.parseDailySummary(weirdSummary, "2026-12-27")
        assertNotNull(summary)
        assertEquals(420, summary!!.steps)
        assertNull(summary.distanceMeters)
        assertNull(summary.bodyBatteryLatest)

        val hrvJson = """
            {
              "hrvSummary": { "status": "BALANCED", "lastNightAvg": 62 },
              "hrvReadings": [
                { "hrvValue": 61, "readingTimeLocal": "2026-12-27 01:30:00" },
                { "hrvValue": 65, "readingTimeGMT": 1766800000000 }
              ]
            }
        """.trimIndent()
        val hrv = GarminJsonParsers.parseDailyHrv(hrvJson)
        assertNotNull(hrv)
        assertEquals("01:30", hrv!!.readings[0].label)
        assertTrue(hrv.readings[1].label.contains(":"))

        val floatBattery = """[{"bodyBatteryValuesArray": [[1766800000000, 58.4], [1766803600000, {"bad":1}]]}]"""
        val curve = GarminJsonParsers.parseBodyBatteryCurve(floatBattery)
        assertEquals(1, curve.size)
        assertEquals(58, curve[0].level)
    }
}
