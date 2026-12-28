package com.garminwidget.app.data.api

import com.garminwidget.app.model.ActivityData
import com.garminwidget.app.model.BodyBatteryPoint
import com.garminwidget.app.model.DailySummaryData
import com.garminwidget.app.model.HrvData
import com.garminwidget.app.model.HrvReadingPoint
import com.garminwidget.app.model.MetricFormatter
import com.garminwidget.app.model.SleepData
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

object GarminJsonParsers {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    private fun unwrapArray(element: JsonElement): JsonArray? {
        return when (element) {
            is JsonArray -> element
            is JsonObject -> element["data"] as? JsonArray
            else -> null
        }
    }

    private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject
    private fun JsonObject.arr(key: String): JsonArray? = this[key] as? JsonArray
    private fun JsonObject.str(key: String): String? =
        (this[key]?.takeUnless { it is JsonNull })?.jsonPrimitive?.contentOrNull
    private fun JsonObject.int(key: String): Int? =
        (this[key]?.takeUnless { it is JsonNull })?.jsonPrimitive?.intOrNull
            ?: (this[key]?.takeUnless { it is JsonNull })?.jsonPrimitive?.doubleOrNull?.toInt()
    private fun JsonObject.long(key: String): Long? =
        (this[key]?.takeUnless { it is JsonNull })?.jsonPrimitive?.longOrNull
            ?: (this[key]?.takeUnless { it is JsonNull })?.jsonPrimitive?.doubleOrNull?.toLong()
    private fun JsonObject.dbl(key: String): Double? =
        (this[key]?.takeUnless { it is JsonNull })?.jsonPrimitive?.doubleOrNull

    fun parseDailySummary(rawJson: String, targetDate: String): DailySummaryData? {
        if (rawJson.isBlank()) return null
        val root = json.parseToJsonElement(rawJson)
        val rows = unwrapArray(root) ?: return null
        val row = rows
            .mapNotNull { it as? JsonObject }
            .firstOrNull { it.str("calendarDate") == targetDate }
            ?: rows.firstOrNull() as? JsonObject
            ?: return null

        val movementSteps = row.obj("movement")?.obj("steps")
        val calories = row.obj("calories")
        val hr = row.obj("heartRate")
        val intensity = row.obj("intensityMinutes")
        val stress = row.obj("stress")
        val resp = row.obj("respiration")
        val bb = row.obj("bodyBattery")
        val pulseOx = row.obj("pulseOx")

        return DailySummaryData(
            calendarDate = row.str("calendarDate") ?: targetDate,
            steps = movementSteps?.int("value") ?: row.int("totalSteps"),
            stepGoal = movementSteps?.int("goal") ?: row.int("dailyStepGoal"),
            distanceMeters = movementSteps?.dbl("distanceInMeters") ?: row.dbl("totalDistanceMeters"),
            caloriesTotal = calories?.int("burnedTotal"),
            caloriesActive = calories?.int("burnedActive"),
            caloriesResting = calories?.int("burnedResting"),
            restingHeartRate = hr?.int("restingValue"),
            minHeartRate = hr?.int("minValue"),
            maxHeartRate = hr?.int("maxValue"),
            moderateMinutes = intensity?.int("moderate"),
            vigorousMinutes = intensity?.int("vigorous"),
            stressAvg = stress?.int("avgLevel"),
            stressMax = stress?.int("maxLevel"),
            stressRestMillis = stress?.long("restDurationInMillis"),
            stressActivityMillis = stress?.long("activityDurationInMillis"),
            stressLowMillis = stress?.long("lowStressDurationInMillis"),
            stressMediumMillis = stress?.long("mediumStressDurationInMillis"),
            stressHighMillis = stress?.long("highStressDurationInMillis"),
            respirationAvg = resp?.dbl("avgValue"),
            respirationMin = resp?.dbl("minValue"),
            respirationMax = resp?.dbl("maxValue"),
            respirationLatest = resp?.dbl("latestValue"),
            bodyBatteryLatest = bb?.int("latestValue"),
            bodyBatteryMin = bb?.int("minValue"),
            bodyBatteryMax = bb?.int("maxValue"),
            bodyBatteryCharged = bb?.int("chargedValue"),
            bodyBatteryDrained = bb?.int("drainedValue"),
            pulseOxAvg = pulseOx?.dbl("avgValue") ?: pulseOx?.dbl("averageSpO2"),
            pulseOxLatest = pulseOx?.dbl("latestValue") ?: pulseOx?.dbl("latestSpO2")
        )
    }

    fun parseDailyStepGoal(rawJson: String, targetDate: String): Pair<Int?, Int?> {
        if (rawJson.isBlank()) return null to null
        val root = json.parseToJsonElement(rawJson)
        val rows = unwrapArray(root) ?: return null to null
        val row = rows
            .mapNotNull { it as? JsonObject }
            .firstOrNull { it.str("calendarDate") == targetDate }
            ?: rows.firstOrNull() as? JsonObject
            ?: return null to null
        return row.int("totalSteps") to row.int("stepGoal")?.takeIf { it > 0 }
    }

    fun parseDailySleep(rawJson: String): SleepData? {
        if (rawJson.isBlank()) return null
        val rootObj = json.parseToJsonElement(rawJson) as? JsonObject ?: return null
        val dto = rootObj.obj("dailySleepDTO") ?: rootObj

        val score = dto.obj("sleepScores")?.obj("overall")?.int("value")
            ?: rootObj.obj("sleepScores")?.obj("overall")?.int("value")
        val duration = dto.int("sleepTimeSeconds")
        val nap = dto.int("napTimeSeconds")
        val deep = dto.int("deepSleepSeconds")
        val light = dto.int("lightSleepSeconds")
        val rem = dto.int("remSleepSeconds")
        val awake = dto.int("awakeSleepSeconds")

        if (score == null && duration == null && nap == null) return null

        return SleepData(
            calendarDate = dto.str("calendarDate") ?: dto.obj("sleepNeed")?.str("calendarDate"),
            score = score,
            durationSeconds = duration,
            napSeconds = nap,
            deepSeconds = deep,
            lightSeconds = light,
            remSeconds = rem,
            awakeSeconds = awake,
            startTimestampGmtMs = dto.long("sleepStartTimestampGMT"),
            endTimestampGmtMs = dto.long("sleepEndTimestampGMT"),
            avgHeartRate = dto.int("avgHeartRate"),
            avgSleepStress = dto.dbl("avgSleepStress"),
            avgRespiration = dto.dbl("averageRespirationValue"),
            avgSpO2 = dto.dbl("averageSpO2Value")
        )
    }

    fun parseDailyHrv(rawJson: String): HrvData? {
        if (rawJson.isBlank()) return null
        val rootObj = json.parseToJsonElement(rawJson) as? JsonObject ?: return null
        val summary = rootObj.obj("hrvSummary") ?: rootObj
        val baseline = summary.obj("baseline")
        val readings = rootObj.arr("hrvReadings")?.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val value = obj.int("hrvValue") ?: return@mapNotNull null
            val rawTime = obj.str("readingTimeLocal") ?: obj.str("readingTimeGMT") ?: ""
            val label = rawTime.substringAfter('T', rawTime).take(5)
            HrvReadingPoint(label = label, value = value)
        } ?: emptyList()

        val status = MetricFormatter.mapHrvStatus(summary.str("status"))
        val lastNight = summary.int("lastNightAvg")
        val weekly = summary.int("weeklyAvg")
        if (lastNight == null && weekly == null && status == com.garminwidget.app.model.HrvStatus.NONE) {
            return null
        }

        return HrvData(
            calendarDate = summary.str("calendarDate"),
            status = status,
            lastNightAvg = lastNight,
            weeklyAvg = weekly,
            baselineLowUpper = baseline?.int("lowUpper"),
            baselineBalancedLow = baseline?.int("balancedLow"),
            baselineBalancedUpper = baseline?.int("balancedUpper"),
            readings = readings
        )
    }

    fun parseBodyBatteryCurve(rawJson: String): List<BodyBatteryPoint> {
        if (rawJson.isBlank()) return emptyList()
        val root = json.parseToJsonElement(rawJson)
        val rows = unwrapArray(root) ?: return emptyList()
        val firstRow = rows.firstOrNull() as? JsonObject ?: return emptyList()
        val valuesArray = firstRow.arr("bodyBatteryValuesArray") ?: return emptyList()

        return valuesArray.mapNotNull { entry ->
            val pair = entry as? JsonArray ?: return@mapNotNull null
            if (pair.size < 2) return@mapNotNull null
            val ts = pair[0].takeUnless { it is JsonNull }?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
            val level = pair[1].takeUnless { it is JsonNull }?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
            BodyBatteryPoint(timestampMs = ts, level = level.coerceIn(0, 100))
        }.sortedBy { it.timestampMs }
    }

    fun parseRecentActivities(rawJson: String): List<ActivityData> {
        if (rawJson.isBlank()) return emptyList()
        val root = json.parseToJsonElement(rawJson)
        val rows = unwrapArray(root) ?: return emptyList()

        return rows.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val id = obj.long("activityId") ?: return@mapNotNull null
            val sportKey = obj.obj("activityType")?.str("typeKey") ?: "other"
            val name = obj.str("activityName")?.takeIf { it.isNotBlank() }
                ?: sportKey.replace('_', ' ').replaceFirstChar { it.uppercase() }
            ActivityData(
                activityId = id,
                name = name,
                sportKey = sportKey,
                startTimeLocal = obj.str("startTimeLocal"),
                durationSeconds = obj.dbl("duration") ?: 0.0,
                distanceMeters = obj.dbl("distance") ?: 0.0,
                averageSpeedMps = obj.dbl("averageSpeed"),
                calories = obj.dbl("calories"),
                averageHr = obj.dbl("averageHR"),
                maxHr = obj.dbl("maxHR"),
                aerobicTrainingEffect = obj.dbl("aerobicTrainingEffect"),
                anaerobicTrainingEffect = obj.dbl("anaerobicTrainingEffect"),
                bodyBatteryDelta = obj.int("differenceBodyBattery")
            )
        }
    }
}
