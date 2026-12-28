package com.garminwidget.app.data.repository

import com.garminwidget.app.data.api.GarminApiException
import com.garminwidget.app.data.api.GarminDataSource
import com.garminwidget.app.data.store.CredentialSessionStore
import com.garminwidget.app.data.store.SnapshotCache
import com.garminwidget.app.data.store.WidgetConfigRepository
import com.garminwidget.app.model.DailySummaryData
import com.garminwidget.app.model.DemoSnapshotFactory
import com.garminwidget.app.model.GarminRegion
import com.garminwidget.app.model.GarminSnapshot
import com.garminwidget.app.model.MetricFormatter
import java.time.LocalDate
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.supervisorScope

enum class SyncTrigger {
    BACKGROUND,
    MANUAL,
    APP_OPEN
}

sealed class SyncOutcome {
    data class Success(val snapshot: GarminSnapshot) : SyncOutcome()
    data class AuthExpired(val cached: GarminSnapshot?) : SyncOutcome()
    data class Error(val message: String, val cached: GarminSnapshot?) : SyncOutcome()
}

class GarminRepository(
    private val apiClient: GarminDataSource,
    private val credentialStore: CredentialSessionStore,
    private val configStore: WidgetConfigRepository,
    private val snapshotStore: SnapshotCache,
    private val dateProvider: () -> LocalDate = { LocalDate.now() },
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    val snapshotFlow: Flow<GarminSnapshot> = combine(
        snapshotStore.snapshotFlow,
        configStore.configFlow
    ) { cached, config ->
        when {
            config.demoModeEnabled -> DemoSnapshotFactory.create(dateProvider())
            cached != null -> cached
            else -> DemoSnapshotFactory.create(dateProvider())
        }
    }

    suspend fun sync(
        trigger: SyncTrigger,
        includeActivitiesInBackground: Boolean = false
    ): SyncOutcome {
        val config = configStore.configFlow.first()
        val cached = snapshotStore.snapshotFlow.first()
        val today = dateProvider()
        val todayStr = today.toString()

        if (config.demoModeEnabled) {
            return SyncOutcome.Success(DemoSnapshotFactory.create(today))
        }

        val apiKey = credentialStore.getApiKey()
        if (apiKey.isNullOrBlank()) {
            credentialStore.markAuthExpired()
            return SyncOutcome.AuthExpired(cached)
        }

        val isSameDayCache = cached != null && !cached.isDemo && cached.calendarDate == todayStr
        val fetchStepGoal = trigger != SyncTrigger.BACKGROUND || !isSameDayCache || cached?.dailySummary?.stepGoal == null
        val fetchSleep = trigger != SyncTrigger.BACKGROUND || !isSameDayCache || cached?.sleep == null
        val fetchHrv = trigger != SyncTrigger.BACKGROUND || !isSameDayCache || cached?.hrv == null
        val fetchCurve = trigger != SyncTrigger.BACKGROUND
        val fetchActivities = trigger != SyncTrigger.BACKGROUND || includeActivitiesInBackground

        return try {
            val result = supervisorScope {
                val summaryDef = async { runCatching { apiClient.fetchDailySummary(todayStr) } }
                val stepGoalDef = if (fetchStepGoal) async { runCatching { apiClient.fetchDailyStepGoal(todayStr) } } else null
                val sleepDef = if (fetchSleep) async { runCatching { apiClient.fetchDailySleep(todayStr) } } else null
                val hrvDef = if (fetchHrv) async { runCatching { apiClient.fetchDailyHrv(todayStr) } } else null
                val curveDef = if (fetchCurve) async { runCatching { apiClient.fetchBodyBatteryCurve(todayStr) } } else null
                val activitiesDef = if (fetchActivities) async { runCatching { apiClient.fetchRecentActivities(limit = 5) } } else null

                val summaryRes = summaryDef.await()
                val stepGoalRes = stepGoalDef?.await()
                val sleepRes = sleepDef?.await()
                val hrvRes = hrvDef?.await()
                val curveRes = curveDef?.await()
                val activitiesRes = activitiesDef?.await()

                val allFailures = listOfNotNull(
                    summaryRes.exceptionOrNull(),
                    stepGoalRes?.exceptionOrNull(),
                    sleepRes?.exceptionOrNull(),
                    hrvRes?.exceptionOrNull(),
                    curveRes?.exceptionOrNull(),
                    activitiesRes?.exceptionOrNull()
                )
                val authError = allFailures.firstOrNull { it is GarminApiException.AuthExpiredException }
                if (authError != null) {
                    throw authError
                }

                val anySucceeded = summaryRes.isSuccess ||
                    (sleepRes?.isSuccess == true) ||
                    (hrvRes?.isSuccess == true) ||
                    (stepGoalRes?.isSuccess == true)

                if (!anySucceeded) {
                    val primaryErr = allFailures.firstOrNull()
                    throw primaryErr ?: IllegalStateException("Sync failed.")
                }

                val stepPair = stepGoalRes?.getOrNull()
                val mergedSummary = mergeDailySummary(
                    fresh = summaryRes.getOrNull(),
                    cached = if (isSameDayCache) cached?.dailySummary else null,
                    stepsFromStats = stepPair?.first,
                    goalFromStats = stepPair?.second,
                    dateStr = todayStr
                )

                val mergedSleep = when {
                    sleepRes != null && sleepRes.isSuccess -> sleepRes.getOrNull()
                    isSameDayCache -> cached?.sleep
                    else -> null
                }
                val mergedHrv = when {
                    hrvRes != null && hrvRes.isSuccess -> hrvRes.getOrNull()
                    isSameDayCache -> cached?.hrv
                    else -> null
                }
                val mergedCurve = when {
                    curveRes != null && curveRes.isSuccess -> curveRes.getOrNull().orEmpty()
                    isSameDayCache -> cached?.bodyBatteryCurve.orEmpty()
                    else -> emptyList()
                }
                val mergedActivities = when {
                    activitiesRes != null && activitiesRes.isSuccess -> activitiesRes.getOrNull().orEmpty()
                    cached != null && !cached.isDemo -> cached.recentActivities
                    else -> emptyList()
                }

                GarminSnapshot(
                    calendarDate = todayStr,
                    syncedAtEpochMs = clockMs(),
                    isDemo = false,
                    dailySummary = mergedSummary,
                    sleep = mergedSleep,
                    hrv = mergedHrv,
                    bodyBatteryCurve = mergedCurve,
                    recentActivities = mergedActivities
                )
            }

            snapshotStore.saveSnapshot(result)
            SyncOutcome.Success(result)
        } catch (_: GarminApiException.AuthExpiredException) {
            credentialStore.markAuthExpired()
            SyncOutcome.AuthExpired(cached)
        } catch (e: Exception) {
            SyncOutcome.Error(e.message ?: "Unable to sync Garmin Connect data.", cached)
        }
    }

    suspend fun testAndSaveApiKey(apiKey: String, region: GarminRegion): Result<GarminSnapshot> {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return Result.failure(IllegalArgumentException("Please enter your Garmin Personal API Key."))
        }
        return try {
            val (jwt, exp) = apiClient.exchangeApiKeyForJwt(cleanKey, region.baseUrl)
            configStore.setRegion(region)
            credentialStore.saveApiKey(cleanKey)
            credentialStore.saveCachedJwt(jwt, exp)
            configStore.setDemoModeEnabled(false)
            when (val outcome = sync(SyncTrigger.MANUAL)) {
                is SyncOutcome.Success -> Result.success(outcome.snapshot)
                is SyncOutcome.AuthExpired -> Result.failure(GarminApiException.AuthExpiredException("API key was rejected."))
                is SyncOutcome.Error -> Result.failure(IllegalStateException(outcome.message))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun mergeDailySummary(
        fresh: DailySummaryData?,
        cached: DailySummaryData?,
        stepsFromStats: Int?,
        goalFromStats: Int?,
        dateStr: String
    ): DailySummaryData? {
        val base = fresh ?: cached ?: if (stepsFromStats != null || goalFromStats != null) {
            DailySummaryData(calendarDate = dateStr)
        } else {
            return null
        }
        return base.copy(
            calendarDate = base.calendarDate ?: dateStr,
            steps = base.steps ?: stepsFromStats ?: cached?.steps,
            stepGoal = goalFromStats ?: base.stepGoal ?: cached?.stepGoal ?: MetricFormatter.DEFAULT_STEP_GOAL
        )
    }
}
