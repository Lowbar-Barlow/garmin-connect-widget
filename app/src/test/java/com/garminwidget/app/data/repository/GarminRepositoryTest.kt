package com.garminwidget.app.data.repository

import com.garminwidget.app.data.api.GarminApiException
import com.garminwidget.app.data.api.GarminDataSource
import com.garminwidget.app.data.store.CredentialSessionStore
import com.garminwidget.app.data.store.SnapshotCache
import com.garminwidget.app.data.store.WidgetConfigRepository
import com.garminwidget.app.model.ActivityData
import com.garminwidget.app.model.AuthStatus
import com.garminwidget.app.model.BodyBatteryPoint
import com.garminwidget.app.model.DailySummaryData
import com.garminwidget.app.model.GarminRegion
import com.garminwidget.app.model.GarminSnapshot
import com.garminwidget.app.model.HrvData
import com.garminwidget.app.model.HrvStatus
import com.garminwidget.app.model.Layout4x3Mode
import com.garminwidget.app.model.MetricType
import com.garminwidget.app.model.RefreshInterval
import com.garminwidget.app.model.SleepData
import com.garminwidget.app.model.UnitSystem
import com.garminwidget.app.model.WidgetConfig
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GarminRepositoryTest {
    private class FakeDataSource : GarminDataSource {
        var summaryCalls = 0
        var stepGoalCalls = 0
        var sleepCalls = 0
        var hrvCalls = 0
        var batteryCurveCalls = 0
        var activityCalls = 0

        var throwAuthOnSummary = false
        var throwErrorOnActivities = false

        var summaryResult: DailySummaryData? = DailySummaryData(
            calendarDate = "2026-12-27",
            steps = 2500,
            bodyBatteryLatest = 72
        )
        var stepGoalResult: Pair<Int?, Int?> = 2500 to 10_000
        var sleepResult: SleepData? = SleepData(calendarDate = "2026-12-27", score = 88)
        var hrvResult: HrvData? = HrvData(calendarDate = "2026-12-27", status = HrvStatus.BALANCED, lastNightAvg = 64)
        var curveResult: List<BodyBatteryPoint> = listOf(BodyBatteryPoint(1000L, 72))
        var activitiesResult: List<ActivityData> = listOf(ActivityData(1L, "Run", "running"))

        override suspend fun exchangeApiKeyForJwt(apiKey: String, baseUrl: String): Pair<String, Long> =
            "jwt-token" to 9_999_999_999L

        override suspend fun fetchDailySummary(date: String): DailySummaryData? {
            summaryCalls++
            if (throwAuthOnSummary) throw GarminApiException.AuthExpiredException("expired")
            return summaryResult?.copy(calendarDate = date)
        }

        override suspend fun fetchDailyStepGoal(date: String): Pair<Int?, Int?> {
            stepGoalCalls++
            return stepGoalResult
        }

        override suspend fun fetchDailySleep(date: String): SleepData? {
            sleepCalls++
            return sleepResult?.copy(calendarDate = date)
        }

        override suspend fun fetchDailyHrv(date: String): HrvData? {
            hrvCalls++
            return hrvResult?.copy(calendarDate = date)
        }

        override suspend fun fetchBodyBatteryCurve(date: String): List<BodyBatteryPoint> {
            batteryCurveCalls++
            return curveResult
        }

        override suspend fun fetchRecentActivities(limit: Int): List<ActivityData> {
            activityCalls++
            if (throwErrorOnActivities) throw GarminApiException.HttpFailureException(500, "boom")
            return activitiesResult
        }
    }

    private class FakeCredentialStore(
        var key: String? = "valid-key"
    ) : CredentialSessionStore {
        private val statusFlow = MutableStateFlow(if (key != null) AuthStatus.VALID else AuthStatus.NOT_CONFIGURED)
        private var cachedJwt: Pair<String, Long>? = null
        override val authStatus: Flow<AuthStatus> = statusFlow
        override suspend fun getApiKey(): String? = key
        override suspend fun getCachedJwt(): Pair<String, Long>? = cachedJwt
        override suspend fun saveCachedJwt(jwt: String, expEpochSeconds: Long) { cachedJwt = jwt to expEpochSeconds }
        override suspend fun clearCachedJwt() { cachedJwt = null }
        override suspend fun saveApiKey(apiKey: String) {
            key = apiKey
            statusFlow.value = AuthStatus.VALID
        }
        override suspend fun markAuthExpired() {
            statusFlow.value = AuthStatus.EXPIRED_OR_INVALID
        }
        override suspend fun clearAll() {
            key = null
            cachedJwt = null
            statusFlow.value = AuthStatus.NOT_CONFIGURED
        }
        fun currentStatus(): AuthStatus = statusFlow.value
    }

    private class FakeConfigStore(initial: WidgetConfig = WidgetConfig(demoModeEnabled = false)) : WidgetConfigRepository {
        private val state = MutableStateFlow(initial)
        override val configFlow: Flow<WidgetConfig> = state
        override suspend fun updateSlots(slots: List<MetricType>) { state.value = state.value.copy(slots = slots) }
        override suspend fun setLayout4x3Mode(mode: Layout4x3Mode) { state.value = state.value.copy(layout4x3Mode = mode) }
        override suspend fun setRefreshInterval(interval: RefreshInterval) { state.value = state.value.copy(refreshInterval = interval) }
        override suspend fun setUnitSystem(unitSystem: UnitSystem) { state.value = state.value.copy(unitSystem = unitSystem) }
        override suspend fun setRegion(region: GarminRegion) { state.value = state.value.copy(region = region) }
        override suspend fun setActiveCaloriesGoal(goal: Int) { state.value = state.value.copy(activeCaloriesGoal = goal) }
        override suspend fun setIntensityMinutesGoal(goal: Int) { state.value = state.value.copy(intensityMinutesGoal = goal) }
        override suspend fun setDemoModeEnabled(enabled: Boolean) { state.value = state.value.copy(demoModeEnabled = enabled) }
    }

    private class FakeSnapshotStore(initial: GarminSnapshot? = null) : SnapshotCache {
        val state = MutableStateFlow(initial)
        override val snapshotFlow: Flow<GarminSnapshot?> = state
        override suspend fun saveSnapshot(snapshot: GarminSnapshot) { state.value = snapshot }
        override suspend fun clear() { state.value = null }
    }

    @Test
    fun backgroundSync_skipsSleepHrvCurveAndActivitiesWhenAlreadyPopulatedToday() = runTest {
        val cached = GarminSnapshot(
            calendarDate = "2026-12-27",
            syncedAtEpochMs = 100L,
            isDemo = false,
            dailySummary = DailySummaryData(calendarDate = "2026-12-27", steps = 996, stepGoal = 10_000),
            sleep = SleepData(calendarDate = "2026-12-27", score = 90),
            hrv = HrvData(calendarDate = "2026-12-27", status = HrvStatus.BALANCED, lastNightAvg = 64)
        )
        val api = FakeDataSource()
        val snapshots = FakeSnapshotStore(cached)
        val repo = GarminRepository(
            apiClient = api,
            credentialStore = FakeCredentialStore(),
            configStore = FakeConfigStore(),
            snapshotStore = snapshots,
            dateProvider = { LocalDate.of(2026, 12, 27) },
            clockMs = { 5000L }
        )

        val outcome = repo.sync(SyncTrigger.BACKGROUND, includeActivitiesInBackground = false)
        assertTrue(outcome is SyncOutcome.Success)
        assertEquals(1, api.summaryCalls)
        assertEquals(0, api.stepGoalCalls)
        assertEquals(0, api.sleepCalls)
        assertEquals(0, api.hrvCalls)
        assertEquals(0, api.batteryCurveCalls)
        assertEquals(0, api.activityCalls)
        assertEquals(90, snapshots.state.value?.sleep?.score)
        assertEquals(2500, snapshots.state.value?.dailySummary?.steps)
        assertEquals(10_000, snapshots.state.value?.dailySummary?.stepGoal)
    }

    @Test
    fun manualSync_fetchesAllSixEndpointsEvenWhenCachedToday() = runTest {
        val cached = GarminSnapshot(
            calendarDate = "2026-12-27",
            syncedAtEpochMs = 100L,
            dailySummary = DailySummaryData(calendarDate = "2026-12-27", steps = 996, stepGoal = 10_000),
            sleep = SleepData(calendarDate = "2026-12-27", score = 90),
            hrv = HrvData(calendarDate = "2026-12-27", status = HrvStatus.BALANCED, lastNightAvg = 64)
        )
        val api = FakeDataSource()
        val repo = GarminRepository(
            apiClient = api,
            credentialStore = FakeCredentialStore(),
            configStore = FakeConfigStore(),
            snapshotStore = FakeSnapshotStore(cached),
            dateProvider = { LocalDate.of(2026, 12, 27) },
            clockMs = { 5000L }
        )

        val outcome = repo.sync(SyncTrigger.MANUAL)
        assertTrue(outcome is SyncOutcome.Success)
        assertEquals(1, api.summaryCalls)
        assertEquals(1, api.stepGoalCalls)
        assertEquals(1, api.sleepCalls)
        assertEquals(1, api.hrvCalls)
        assertEquals(1, api.batteryCurveCalls)
        assertEquals(1, api.activityCalls)
    }

    @Test
    fun backgroundSync_onNewDate_refetchesSleepAndHrv() = runTest {
        val yesterdayCached = GarminSnapshot(
            calendarDate = "2026-12-26",
            syncedAtEpochMs = 100L,
            dailySummary = DailySummaryData(calendarDate = "2026-12-26", steps = 8000, stepGoal = 10_000),
            sleep = SleepData(calendarDate = "2026-12-26", score = 80),
            hrv = HrvData(calendarDate = "2026-12-26", status = HrvStatus.BALANCED, lastNightAvg = 60)
        )
        val api = FakeDataSource()
        val repo = GarminRepository(
            apiClient = api,
            credentialStore = FakeCredentialStore(),
            configStore = FakeConfigStore(),
            snapshotStore = FakeSnapshotStore(yesterdayCached),
            dateProvider = { LocalDate.of(2026, 12, 27) },
            clockMs = { 5000L }
        )

        val outcome = repo.sync(SyncTrigger.BACKGROUND, includeActivitiesInBackground = true)
        assertTrue(outcome is SyncOutcome.Success)
        assertEquals(1, api.sleepCalls)
        assertEquals(1, api.hrvCalls)
        assertEquals(1, api.stepGoalCalls)
        assertEquals(1, api.activityCalls)
    }

    @Test
    fun partialEndpointFailure_stillSavesSuccessfulMetrics() = runTest {
        val api = FakeDataSource().apply { throwErrorOnActivities = true }
        val snapshots = FakeSnapshotStore()
        val repo = GarminRepository(
            apiClient = api,
            credentialStore = FakeCredentialStore(),
            configStore = FakeConfigStore(),
            snapshotStore = snapshots,
            dateProvider = { LocalDate.of(2026, 12, 27) },
            clockMs = { 5000L }
        )

        val outcome = repo.sync(SyncTrigger.MANUAL)
        assertTrue(outcome is SyncOutcome.Success)
        assertEquals(2500, snapshots.state.value?.dailySummary?.steps)
        assertEquals(88, snapshots.state.value?.sleep?.score)
    }

    @Test
    fun authExpired_marksCredentialsExpiredAndPreservesCachedSnapshot() = runTest {
        val cached = GarminSnapshot(
            calendarDate = "2026-12-27",
            syncedAtEpochMs = 100L,
            dailySummary = DailySummaryData(calendarDate = "2026-12-27", steps = 996)
        )
        val api = FakeDataSource().apply { throwAuthOnSummary = true }
        val creds = FakeCredentialStore()
        val snapshots = FakeSnapshotStore(cached)
        val repo = GarminRepository(
            apiClient = api,
            credentialStore = creds,
            configStore = FakeConfigStore(),
            snapshotStore = snapshots,
            dateProvider = { LocalDate.of(2026, 12, 27) },
            clockMs = { 5000L }
        )

        val outcome = repo.sync(SyncTrigger.MANUAL)
        assertTrue(outcome is SyncOutcome.AuthExpired)
        assertEquals(AuthStatus.EXPIRED_OR_INVALID, creds.currentStatus())
        assertNotNull(snapshots.state.value)
        assertEquals(996, snapshots.state.value?.dailySummary?.steps)
    }

    @Test
    fun sync_marksAuthExpiredWhenKeyDecryptionFails() = runTest {
        val creds = FakeCredentialStore(key = "valid-key").apply {
            // Simulate ciphertext exists (status VALID) but getApiKey() returns null due to keystore invalidation
            key = null
        }
        val repo = GarminRepository(
            apiClient = FakeDataSource(),
            credentialStore = creds,
            configStore = FakeConfigStore(),
            snapshotStore = FakeSnapshotStore(),
            dateProvider = { LocalDate.of(2026, 12, 27) },
            clockMs = { 5000L }
        )

        val outcome = repo.sync(SyncTrigger.MANUAL)
        assertTrue(outcome is SyncOutcome.AuthExpired)
        assertEquals(AuthStatus.EXPIRED_OR_INVALID, creds.currentStatus())
    }
}
