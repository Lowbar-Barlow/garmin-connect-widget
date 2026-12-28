# Garmin Connect Android Widget & Companion App Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a native Android home-screen widget and companion app powered by the official Garmin Connect Personal API, matching the reference dark 4-tile widget design by default while supporting swappable metrics, responsive multi-size layouts, and in-app detail views.

**Architecture:** Single-module Kotlin Android app (`com.garminwidget.app`) using Jetpack Compose (Material 3 dark theme) for the companion dashboard, detail views, widget customizer, and Personal API Key setup; Jetpack Glance (`SizeMode.Responsive`) with an offscreen Canvas `RingBitmapRenderer` for the home-screen widget (`2×2`, `4×2`, `4×3`, `4×4`); OkHttp + `kotlinx.serialization` for Garmin's Personal API; Android Keystore (`AES/GCM/NoPadding`) + Jetpack DataStore for encrypted credential and snapshot storage; and WorkManager for smart tiered background syncing.

**Tech Stack:** Kotlin 2.0.21, Android Gradle Plugin 8.6.1, Gradle 8.8, JDK 21, Android SDK 35 (`minSdk 26`), Jetpack Compose (BOM 2024.12.01), Navigation Compose 2.8.5, Jetpack Glance 1.1.1, WorkManager 2.10.0, DataStore Preferences 1.1.1, OkHttp 4.12.0, `kotlinx-serialization-json` 1.7.3, JUnit 4 + Coroutines Test + OkHttp MockWebServer.

**Spec:** `docs/superpowers/specs/2026-12-27-garmin-connect-widget-design.md`

## Global Constraints

- Android SDK: `compileSdk = 35`, `targetSdk = 35`, `minSdk = 26`; `sdk.dir=/opt/android-sdk` in `local.properties` (gitignored).
- Package / Application ID: `com.garminwidget.app`, project directory `/home/antigravity/garmin-widget`.
- Official Garmin Connect Personal API only (`https://personal.connectapi.garmin.com`, optional China `https://personal.connectapi.garmin.cn`); no password/SSO scraping, no cloud backend.
- Secrets: Personal API Key and 24-hour Bearer JWT encrypted at rest via Android Keystore (`AES/GCM/NoPadding`) inside DataStore; never stored plaintext and never logged.
- Visual palette: Outer `#16171A` (`24dp` radius), inner tile `#202226` (`16dp` radius), track `#34373D`, accent blue `#4A8CFF`, sleep gradient `#C04BFF` → `#4A8CFF`, amber `#F5A623`, red `#EF5350`, muted `#5F6368`, primary text `#F1F3F4`, secondary/icons `#9AA0A6`.
- Ring tiles are icon-only above the ring (no text label below); HRV Status renders a filled status circle with a single-line status caption below (`In Range`, `Unbalanced`, `Low`, `Poor`, `Calibrating`, `No Data`).
- Demo Mode is active before an API key is saved, seeded with screenshot-matching values (`90`, `58`, `996`, `In Range`).
- Every task ends with passing JVM unit tests (`./gradlew :app:testDebugUnitTest`) and a clean git commit.

## Review Focus

1. **Plain-text JWT token exchange with whitespace or surrounding quotes:** Garmin's token endpoint returns `text/plain` (not JSON); trailing newlines or unexpected quotes must be stripped cleanly without crashing JWT `exp` decoding (pinned in Task 2 `GarminPersonalApiClientTest`).
2. **HTTP `204 No Content` on `dailySleep` and `hrv`:** When the watch isn't worn overnight, Garmin returns 204; must deserialize to `null` (not an error) and render `"—"` with `0f` ring fill while keeping all other metrics intact (pinned in Task 2 `GarminPersonalApiClientTest` & Task 4 `RingGeometryTest`).
3. **Wrapped `{ "data": [...] }` vs bare array `[...]` and empty day payloads:** `dailysummaries` wraps rows in `data` and omits days with no data; parsers must unwrap both shapes and handle empty lists without throwing (pinned in Task 2 `GarminJsonParsersTest`).
4. **Expired or revoked Personal API Key on background sync:** A `401` on data must re-exchange the JWT once; if the token exchange returns `401`/`403`, credentials must be marked `EXPIRED_OR_INVALID` while **preserving** the last cached snapshot for display (pinned in Task 3 `GarminRepositoryTest`).
5. **Duplicate prevention when swapping widget slots & over-goal clamping:** Selecting a metric already in another slot must swap positions (keeping 8 unique slots), and steps exceeding the daily goal (e.g., `18,500 / 10,000`) must clamp ring sweep to `1.0f` and format compactly as `"18.5k"` (pinned in Task 1 `MetricFormatterTest`, Task 3 `WidgetConfigTest`, and Task 4 `RingGeometryTest`).

---

## File Map

- `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `.gitignore`, `app/build.gradle.kts`, `app/proguard-rules.pro`, `app/src/main/AndroidManifest.xml` — Gradle build, Android manifest, widget receiver & launcher config.
- `app/src/main/java/com/garminwidget/app/model/GarminModels.kt` — All domain enums, snapshot DTOs, widget config, and sync/auth states.
- `app/src/main/java/com/garminwidget/app/model/DemoSnapshotFactory.kt` — Screenshot-faithful demo snapshot (`90`, `58`, `996`, `In Range`) + realistic intraday curves & recent activities.
- `app/src/main/java/com/garminwidget/app/model/MetricFormatter.kt` — Compact widget number formatting, HRV status caption mapping, intensity calculation, SpO2 fallback, duration/distance/pace helpers.
- `app/src/main/java/com/garminwidget/app/data/api/JwtExpiryParser.kt` — Base64URL JWT payload `exp` extractor and expiry threshold check.
- `app/src/main/java/com/garminwidget/app/data/api/GarminJsonParsers.kt` — Defensive `kotlinx.serialization` `JsonElement` parsers for all 6 Personal API endpoints.
- `app/src/main/java/com/garminwidget/app/data/api/GarminPersonalApiClient.kt` — OkHttp Personal API client (token exchange, 24h JWT caching callback, 401 single retry, 204 → null, 429/5xx bounded retry).
- `app/src/main/java/com/garminwidget/app/data/security/CryptoCipher.kt` — `CryptoCipher` interface + `AndroidKeystoreCipher` (`AES/GCM/NoPadding`).
- `app/src/main/java/com/garminwidget/app/data/store/CredentialStore.kt` — Encrypted DataStore persistence for API key, cached JWT, JWT expiry, and auth state.
- `app/src/main/java/com/garminwidget/app/data/store/WidgetConfigStore.kt` — DataStore persistence + pure slot swap/move/config mutations.
- `app/src/main/java/com/garminwidget/app/data/store/SnapshotStore.kt` — JSON-serialized `GarminSnapshot` cache in DataStore.
- `app/src/main/java/com/garminwidget/app/data/repository/GarminRepository.kt` — Smart tiered sync orchestrator (`supervisorScope`), demo fallback, `testAndSaveApiKey`.
- `app/src/main/java/com/garminwidget/app/widget/RingGeometry.kt` — Pure JVM ring style, sweep calculation, color/badge spec for all 11 metrics.
- `app/src/main/java/com/garminwidget/app/widget/RingBitmapRenderer.kt` — Android `Canvas` high-DPI bitmap generator for Glance widget rings & status badges.
- `app/src/main/java/com/garminwidget/app/widget/WidgetLayoutSelector.kt` — Pure JVM size-bucket resolver (`2×2`, `4×2`, `4×3`, `4×4`) and slot slicing helper.
- `app/src/main/java/com/garminwidget/app/widget/GarminWidget.kt`, `GarminWidgetReceiver.kt`, `RefreshWidgetAction.kt` — Jetpack Glance `SizeMode.Responsive` widget, receiver, and tap-to-refresh callback.
- `app/src/main/java/com/garminwidget/app/sync/GarminSyncWorker.kt`, `SyncScheduler.kt` — Periodic & expedited WorkManager sync + Glance widget updates.
- `app/src/main/java/com/garminwidget/app/di/AppContainer.kt`, `GarminWidgetApp.kt` — Lightweight manual DI container and `Application` class.
- `app/src/main/java/com/garminwidget/app/ui/theme/Theme.kt` — OLED dark Material 3 theme & shared color tokens.
- `app/src/main/java/com/garminwidget/app/ui/components/MetricRings.kt`, `DetailCharts.kt` — Compose Canvas ring previews, multi-size widget preview, sleep bar, Body Battery curve, HRV baseline & sparkline, stress bar.
- `app/src/main/java/com/garminwidget/app/ui/screens/DashboardScreen.kt`, `MetricDetailScreen.kt`, `CustomizeWidgetScreen.kt`, `SettingsScreen.kt` — All 4 companion screens.
- `app/src/main/java/com/garminwidget/app/ui/GarminNavHost.kt`, `MainActivity.kt` — Navigation Compose host + widget deep-link routing.
- `app/src/main/res/drawable/*.xml`, `app/src/main/res/xml/garmin_widget_info.xml`, `app/src/main/res/values/*.xml` — Monochrome metric icons, widget metadata, launcher icon, strings/theme.

---

### Task 1: Project Scaffold, Domain Models, Demo Data & Metric Formatting

**Files:**
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `.gitignore`, `app/build.gradle.kts`, `app/proguard-rules.pro`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/values/strings.xml`, `app/src/main/res/values/themes.xml`, `app/src/main/java/com/garminwidget/app/MainActivity.kt` (minimal stub expanded in Task 6)
- Create: `app/src/main/java/com/garminwidget/app/model/GarminModels.kt`
- Create: `app/src/main/java/com/garminwidget/app/model/DemoSnapshotFactory.kt`
- Create: `app/src/main/java/com/garminwidget/app/model/MetricFormatter.kt`
- Test: `app/src/test/java/com/garminwidget/app/model/MetricFormatterTest.kt`

**Interfaces:**
- Produces:
  - `enum class MetricType { SLEEP_SCORE, BODY_BATTERY, STEPS, HRV_STATUS, STRESS, RESTING_HR, ACTIVE_CALORIES, INTENSITY_MINUTES, HRV_MS, RESPIRATION, SPO2 }`
  - `enum class HrvStatus { BALANCED, UNBALANCED, LOW, POOR, CALIBRATING, NONE }`
  - `enum class GarminRegion(val baseUrl: String)` (`GLOBAL`, `CHINA`)
  - `enum class Layout4x3Mode { METRICS_AND_ACTIVITY, EIGHT_METRICS }`
  - `enum class RefreshInterval(val minutes: Long?)` (`MIN_15`, `MIN_30`, `MIN_60`, `MANUAL`)
  - `enum class UnitSystem { METRIC, IMPERIAL }`
  - `enum class AuthStatus { NOT_CONFIGURED, VALID, EXPIRED_OR_INVALID }`
  - `@Serializable data class WidgetConfig(...)` with `DEFAULT_SLOTS` (8 slots: Sleep, Body Battery, Steps, HRV Status, Stress, Resting HR, Active Calories, Intensity Minutes), `layout4x3Mode`, `refreshInterval`, `unitSystem`, `region`, `activeCaloriesGoal = 500`, `intensityMinutesGoal = 30`, `demoModeEnabled = true`
  - `@Serializable data class GarminSnapshot(calendarDate, syncedAtEpochMs, isDemo, dailySummary, sleep, hrv, bodyBatteryCurve, recentActivities)` and nested serializable models (`DailySummaryData`, `SleepData`, `HrvData`, `BodyBatteryPoint`, `HrvReadingPoint`, `ActivityData`)
  - `object DemoSnapshotFactory { fun create(date: LocalDate = LocalDate.now()): GarminSnapshot }`
  - `object MetricFormatter { fun formatWidgetValue(metric: MetricType, snapshot: GarminSnapshot): String; fun mapHrvStatus(raw: String?): HrvStatus; fun hrvStatusCaption(status: HrvStatus): String; fun weightedIntensityMinutes(summary: DailySummaryData?): Int?; fun effectiveSpO2(snapshot: GarminSnapshot): Int?; fun formatStepsCompact(steps: Int): String; fun formatDurationSeconds(seconds: Int): String; fun formatDistance(meters: Double, unitSystem: UnitSystem): String }`

- [ ] **Step 1: Initialize git repo and Gradle project scaffold**

Initialize `/home/antigravity/garmin-widget` as a git repository, generate Gradle wrapper (`gradle wrapper --gradle-version 8.8`), write `settings.gradle.kts`, root `build.gradle.kts` (AGP `8.6.1`, Kotlin `2.0.21`, `kotlin-compose` `2.0.21`, `kotlin-serialization` `2.0.21`), `gradle.properties`, `.gitignore`, `local.properties` (`sdk.dir=/opt/android-sdk`), `app/build.gradle.kts` (Compose BOM `2024.12.01`, Glance `1.1.1`, Navigation Compose `2.8.5`, WorkManager `2.10.0`, DataStore `1.1.1`, OkHttp `4.12.0`, `kotlinx-serialization-json` `1.7.3`, JUnit 4, `kotlinx-coroutines-test` `1.9.0`, `okhttp3:mockwebserver` `4.12.0`), `app/proguard-rules.pro`, minimal `AndroidManifest.xml`, `strings.xml`, and `themes.xml`.

- [ ] **Step 2: Write the failing unit test `MetricFormatterTest.kt`**

```kotlin
class MetricFormatterTest {
    @Test fun formatStepsCompact_formatsBelowAndAboveTenThousand() {
        assertEquals("996", MetricFormatter.formatStepsCompact(996))
        assertEquals("9,999", MetricFormatter.formatStepsCompact(9999))
        assertEquals("10.0k", MetricFormatter.formatStepsCompact(10000))
        assertEquals("18.5k", MetricFormatter.formatStepsCompact(18500))
    }

    @Test fun mapHrvStatus_mapsAllKnownAndUnknownStatuses() {
        assertEquals("In Range", MetricFormatter.hrvStatusCaption(MetricFormatter.mapHrvStatus("BALANCED")))
        assertEquals("Unbalanced", MetricFormatter.hrvStatusCaption(MetricFormatter.mapHrvStatus("UNBALANCED")))
        assertEquals("Low", MetricFormatter.hrvStatusCaption(MetricFormatter.mapHrvStatus("LOW")))
        assertEquals("Poor", MetricFormatter.hrvStatusCaption(MetricFormatter.mapHrvStatus("POOR")))
        assertEquals("Calibrating", MetricFormatter.hrvStatusCaption(MetricFormatter.mapHrvStatus("CALIBRATING")))
        assertEquals("No Data", MetricFormatter.hrvStatusCaption(MetricFormatter.mapHrvStatus("NONE")))
        assertEquals("No Data", MetricFormatter.hrvStatusCaption(MetricFormatter.mapHrvStatus(null)))
    }

    @Test fun weightedIntensityMinutes_doublesVigorous() {
        val summary = DailySummaryData(moderateMinutes = 15, vigorousMinutes = 12)
        assertEquals(39, MetricFormatter.weightedIntensityMinutes(summary))
    }

    @Test fun effectiveSpO2_prefersDailyPulseOxAndFallsBackToSleep() {
        val withBoth = DemoSnapshotFactory.create(LocalDate.of(2026, 12, 27))
        assertEquals(97, MetricFormatter.effectiveSpO2(withBoth))
        val sleepOnly = withBoth.copy(dailySummary = withBoth.dailySummary?.copy(pulseOxAvg = null))
        assertEquals(96, MetricFormatter.effectiveSpO2(sleepOnly))
    }

    @Test fun demoSnapshot_matchesReferenceScreenshotValues() {
        val demo = DemoSnapshotFactory.create(LocalDate.of(2026, 12, 27))
        assertEquals("90", MetricFormatter.formatWidgetValue(MetricType.SLEEP_SCORE, demo))
        assertEquals("58", MetricFormatter.formatWidgetValue(MetricType.BODY_BATTERY, demo))
        assertEquals("996", MetricFormatter.formatWidgetValue(MetricType.STEPS, demo))
        assertEquals("In Range", MetricFormatter.formatWidgetValue(MetricType.HRV_STATUS, demo))
    }

    @Test fun missingData_rendersEmDashPlaceholder() {
        val empty = GarminSnapshot(calendarDate = "2026-12-27", syncedAtEpochMs = 0L, isDemo = false)
        assertEquals("—", MetricFormatter.formatWidgetValue(MetricType.SLEEP_SCORE, empty))
        assertEquals("—", MetricFormatter.formatWidgetValue(MetricType.STEPS, empty))
        assertEquals("No Data", MetricFormatter.formatWidgetValue(MetricType.HRV_STATUS, empty))
    }
}
```

- [ ] **Step 3: Run test to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "com.garminwidget.app.model.MetricFormatterTest"`
Expected: FAIL with unresolved references (`MetricFormatter`, `DemoSnapshotFactory`, `GarminModels`).

- [ ] **Step 4: Implement `GarminModels.kt`, `DemoSnapshotFactory.kt`, and `MetricFormatter.kt`**

Implement all models with `@Serializable` defaults, `DemoSnapshotFactory.create(date)` seeded with screenshot values (`sleepScore = 90`, `bodyBatteryLatest = 58`, `steps = 996`, `stepGoal = 10_000`, `hrvStatus = BALANCED`, `pulseOxAvg = 97.0`, `sleep.avgSpO2 = 96.0`, plus realistic sleep stages, 12 intraday Body Battery points, overnight HRV points, and 3 sample activities), and `MetricFormatter` matching the test assertions and spec formatting rules.

- [ ] **Step 5: Run test to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "com.garminwidget.app.model.MetricFormatterTest"`
Expected: PASS (all 6 tests green).

- [ ] **Step 6: Commit**

```bash
git add .
git commit -m "feat: scaffold Android project, domain models, demo snapshot, and metric formatter"
```

---

### Task 2: Garmin Personal API Wire Parsers, JWT Expiry & HTTP Client

**Files:**
- Create: `app/src/main/java/com/garminwidget/app/data/api/JwtExpiryParser.kt`
- Create: `app/src/main/java/com/garminwidget/app/data/api/GarminJsonParsers.kt`
- Create: `app/src/main/java/com/garminwidget/app/data/api/GarminPersonalApiClient.kt`
- Test: `app/src/test/java/com/garminwidget/app/data/api/JwtExpiryParserTest.kt`
- Test: `app/src/test/java/com/garminwidget/app/data/api/GarminJsonParsersTest.kt`
- Test: `app/src/test/java/com/garminwidget/app/data/api/GarminPersonalApiClientTest.kt`

**Interfaces:**
- Consumes: `GarminModels.kt` (`GarminRegion`, `DailySummaryData`, `SleepData`, `HrvData`, `BodyBatteryPoint`, `ActivityData`)
- Produces:
  - `object JwtExpiryParser { fun extractExpEpochSeconds(jwt: String): Long?; fun isTokenUsable(expEpochSeconds: Long?, nowEpochSeconds: Long, minBufferSeconds: Long = 3600L): Boolean }`
  - `object GarminJsonParsers { fun parseDailySummary(rawJson: String, targetDate: String): DailySummaryData?; fun parseDailyStepGoal(rawJson: String, targetDate: String): Pair<Int?, Int?>; fun parseDailySleep(rawJson: String): SleepData?; fun parseDailyHrv(rawJson: String): HrvData?; fun parseBodyBatteryCurve(rawJson: String): List<BodyBatteryPoint>; fun parseRecentActivities(rawJson: String): List<ActivityData> }`
  - `sealed class GarminApiException : Exception { class AuthExpiredException(...); class RateLimitedException(...); class HttpFailureException(val code: Int, ...) }`
  - `interface TokenSessionProvider { suspend fun getApiKey(): String?; suspend fun getCachedJwt(): Pair<String, Long>?; suspend fun saveCachedJwt(jwt: String, expEpochSeconds: Long); suspend fun clearCachedJwt() }`
  - `class GarminPersonalApiClient(private val httpClient: OkHttpClient, private val baseUrlProvider: suspend () -> String, private val tokenProvider: TokenSessionProvider, private val clockEpochSeconds: () -> Long = { System.currentTimeMillis() / 1000L })` with:
    - `suspend fun exchangeApiKeyForJwt(apiKey: String, baseUrl: String): Pair<String, Long>`
    - `suspend fun fetchDailySummary(date: String): DailySummaryData?`
    - `suspend fun fetchDailyStepGoal(date: String): Pair<Int?, Int?>`
    - `suspend fun fetchDailySleep(date: String): SleepData?`
    - `suspend fun fetchDailyHrv(date: String): HrvData?`
    - `suspend fun fetchBodyBatteryCurve(date: String): List<BodyBatteryPoint>`
    - `suspend fun fetchRecentActivities(limit: Int = 5): List<ActivityData>`

- [ ] **Step 1: Write failing unit tests for JWT expiry, JSON wire parsers, and HTTP client**

Write:
- `JwtExpiryParserTest.kt`: extracts `exp` from valid Base64URL JWT, returns `null` on malformed JWT, returns `false` when `< 3600s` remain and `true` when `> 3600s` remain.
- `GarminJsonParsersTest.kt`:
  - `parseDailySummary`: parses `{ "data": [ { "calendarDate": "2026-12-27", "movement": { "steps": { "value": 996, "distanceInMeters": 780.5 } }, "calories": { "burnedTotal": 1820, "burnedActive": 320, "burnedResting": 1500 }, "heartRate": { "restingValue": 52, "minValue": 48, "maxValue": 132 }, "intensityMinutes": { "moderate": 15, "vigorous": 10 }, "stress": { "avgLevel": 28, "maxLevel": 74, "restDurationInMillis": 28800000 }, "respiration": { "avgValue": 14.2 }, "bodyBattery": { "latestValue": 58, "minValue": 24, "maxValue": 94, "chargedValue": 65, "drainedValue": 41 }, "pulseOx": { "avgValue": 97.0 } } ] }`, ALSO parses bare array `[...]`, and returns `null` on `{ "data": [] }`.
  - `parseDailySleep`: parses root-level sleep JSON AND nested `dailySleepDTO` JSON with epoch ms `sleepStartTimestampGMT` / `sleepEndTimestampGMT` and `sleepScores.overall.value = 90`.
  - `parseDailyHrv`: parses `hrvSummary` + `hrvReadings` into `HrvData(status = BALANCED, lastNightAvg = 64, weeklyAvg = 61, ...)`.
  - `parseBodyBatteryCurve`: parses `[ { "bodyBatteryValuesArray": [ [1766800000000, 94], [1766803600000, null], [1766807200000, 58] ] } ]` ignoring null levels.
  - `parseRecentActivities`: parses array of activities with seconds/meters/m/s units.
- `GarminPersonalApiClientTest.kt` (using `MockWebServer`):
  - Exchanges API key via `POST /personalapitoken-service/personal-api/personal-api-key/token` (`Authorization: ApiKey ...`, `Accept: */*`) and handles raw `text/plain` JWT with trailing newline AND quoted JWT string.
  - Reuses valid cached JWT without calling token endpoint.
  - On HTTP `401` from a data endpoint, clears cached JWT, re-exchanges once, and retries data request successfully.
  - On HTTP `401`/`403` from token endpoint, throws `GarminApiException.AuthExpiredException` without retrying.
  - On HTTP `204` from `dailySleep` or `hrv`, returns `null` without error.
  - On HTTP `429` with `Retry-After: 0`, retries and succeeds on next response.

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :app:testDebugUnitTest --tests "com.garminwidget.app.data.api.*"`
Expected: FAIL with unresolved references.

- [ ] **Step 3: Implement `JwtExpiryParser.kt`, `GarminJsonParsers.kt`, and `GarminPersonalApiClient.kt`**

Use `java.util.Base64.getUrlDecoder()` in `JwtExpiryParser` (pure JVM, no Android `android.util.Base64` dependency so unit tests run directly on JVM). Use `kotlinx.serialization.json.Json` (`ignoreUnknownKeys = true`, `coerceInputValues = true`) with `JsonElement` helpers in `GarminJsonParsers` to unwrap `{ "data": [...] }` vs `[...]` and root vs `dailySleepDTO`. Use `Mutex` around token refresh in `GarminPersonalApiClient` so parallel calls share one token exchange.

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :app:testDebugUnitTest --tests "com.garminwidget.app.data.api.*"`
Expected: PASS (all API & parser tests green).

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/garminwidget/app/data/api app/src/test/java/com/garminwidget/app/data/api
git commit -m "feat: add Garmin Personal API client, JWT parser, and defensive JSON parsers"
```

---

### Task 3: Encrypted Credential Store, Widget Config Store, Snapshot Cache & Tiered Sync Repository

**Files:**
- Create: `app/src/main/java/com/garminwidget/app/data/security/CryptoCipher.kt`
- Create: `app/src/main/java/com/garminwidget/app/data/store/CredentialStore.kt`
- Create: `app/src/main/java/com/garminwidget/app/data/store/WidgetConfigStore.kt`
- Create: `app/src/main/java/com/garminwidget/app/data/store/SnapshotStore.kt`
- Create: `app/src/main/java/com/garminwidget/app/data/repository/GarminRepository.kt`
- Test: `app/src/test/java/com/garminwidget/app/data/store/WidgetConfigTest.kt`
- Test: `app/src/test/java/com/garminwidget/app/data/repository/GarminRepositoryTest.kt`

**Interfaces:**
- Consumes: `GarminModels.kt`, `DemoSnapshotFactory.kt`, `GarminPersonalApiClient.kt`
- Produces:
  - `interface CryptoCipher { fun encrypt(plaintext: String): String; fun decrypt(ciphertext: String): String? }` + `class AndroidKeystoreCipher`
  - `class CredentialStore(dataStore, cipher)` implementing `TokenSessionProvider` + `val authStatus: Flow<AuthStatus>`, `suspend fun saveApiKey(apiKey: String)`, `suspend fun markAuthExpired()`, `suspend fun clearAll()`
  - `object WidgetConfigMutator { fun setSlotMetric(slots: List<MetricType>, index: Int, metric: MetricType): List<MetricType>; fun moveSlot(slots: List<MetricType>, fromIndex: Int, toIndex: Int): List<MetricType> }`
  - `class WidgetConfigStore(dataStore)` with `val configFlow: Flow<WidgetConfig>` and typed setters (`updateSlots`, `setLayout4x3Mode`, `setRefreshInterval`, `setUnitSystem`, `setRegion`, `setActiveCaloriesGoal`, `setIntensityMinutesGoal`, `setDemoModeEnabled`)
  - `class SnapshotStore(dataStore)` with `val snapshotFlow: Flow<GarminSnapshot?>`, `suspend fun saveSnapshot(snapshot: GarminSnapshot)`, `suspend fun clear()`
  - `enum class SyncTrigger { BACKGROUND, MANUAL, APP_OPEN }`
  - `sealed class SyncOutcome { data class Success(val snapshot: GarminSnapshot); data class AuthExpired(val cached: GarminSnapshot?); data class Error(val message: String, val cached: GarminSnapshot?) }`
  - `class GarminRepository(apiClient, credentialStore, configStore, snapshotStore, dateProvider: () -> LocalDate = { LocalDate.now() }, clockMs: () -> Long = { System.currentTimeMillis() })` with:
    - `val snapshotFlow: Flow<GarminSnapshot>` (emits cached snapshot or DemoSnapshot when in demo mode / no cached data yet)
    - `suspend fun sync(trigger: SyncTrigger, includeActivitiesInBackground: Boolean = false): SyncOutcome`
    - `suspend fun testAndSaveApiKey(apiKey: String, region: GarminRegion): Result<GarminSnapshot>`

- [ ] **Step 1: Write failing unit tests `WidgetConfigTest.kt` and `GarminRepositoryTest.kt`**

Write:
- `WidgetConfigTest.kt`:
  - `setSlotMetric` replaces slot with an unused metric while keeping 8 slots.
  - `setSlotMetric` swaps positions when selecting a metric already present in another slot (zero duplicates, preserves 8 slots).
  - `moveSlot` reorders slots accurately and handles out-of-bounds safely.
- `GarminRepositoryTest.kt` (using fakes for stores + `MockWebServer` or fake API datasource):
  - Background sync skips `dailySleep` and `hrv` when cached snapshot already has non-null sleep & HRV for today's `calendarDate`, and skips `bodyBatteryCurve`; fetches `activities` only when `includeActivitiesInBackground = true`.
  - Manual sync (`SyncTrigger.MANUAL`) fetches all 6 endpoints even if sleep/HRV already populated for today.
  - Background sync on a new calendar date (date rollover) re-fetches `dailySleep` and `hrv`.
  - Partial failure (e.g., `recentActivities` throws 500) still succeeds and saves updated `dailySummary`, `sleep`, and `hrv`.
  - `AuthExpiredException` marks credentials `EXPIRED_OR_INVALID` and **preserves** the previously cached `GarminSnapshot` (never wipes it).

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :app:testDebugUnitTest --tests "com.garminwidget.app.data.store.*" --tests "com.garminwidget.app.data.repository.*"`
Expected: FAIL with unresolved references.

- [ ] **Step 3: Implement `CryptoCipher.kt`, `CredentialStore.kt`, `WidgetConfigStore.kt`, `SnapshotStore.kt`, and `GarminRepository.kt`**

Define a thin `GarminDataSource` interface implemented by `GarminPersonalApiClient` so `GarminRepository` is cleanly testable without Android context. Use `supervisorScope` in `GarminRepository.sync` so individual endpoint failures do not cancel sibling requests, and merge `dailySteps` goal into `DailySummaryData`.

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :app:testDebugUnitTest --tests "com.garminwidget.app.data.store.*" --tests "com.garminwidget.app.data.repository.*"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/garminwidget/app/data app/src/test/java/com/garminwidget/app/data
git commit -m "feat: add encrypted credential store, widget config store, snapshot cache, and tiered sync repository"
```

---

### Task 4: Ring Geometry Math, Canvas `RingBitmapRenderer` & Vector Drawables

**Files:**
- Create: `app/src/main/java/com/garminwidget/app/widget/RingGeometry.kt`
- Create: `app/src/main/java/com/garminwidget/app/widget/RingBitmapRenderer.kt`
- Create: `app/src/main/res/drawable/ic_metric_*.xml` (11 monochrome icons: sleep, body_battery, steps, hrv_status, stress, resting_hr, active_calories, intensity_minutes, hrv_ms, respiration, spo2)
- Create: `app/src/main/res/drawable/ic_refresh.xml`, `ic_warning.xml`, `ic_launcher_foreground.xml`, `ic_launcher_background.xml`, `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`, `ic_launcher_round.xml`
- Test: `app/src/test/java/com/garminwidget/app/widget/RingGeometryTest.kt`

**Interfaces:**
- Consumes: `GarminModels.kt`, `MetricFormatter.kt`
- Produces:
  - `enum class RingStyle { FULL_GRADIENT, OPEN_GAUGE, GOAL_PROGRESS, STATUS_BADGE }`
  - `data class RingRenderSpec(val style: RingStyle, val progress: Float, val startAngleDeg: Float, val maxSweepDeg: Float, val primaryColorArgb: Int, val gradientStartArgb: Int? = null, val gradientEndArgb: Int? = null, val centerText: String, val captionText: String? = null, val badgeGlyph: BadgeGlyph? = null, val hasData: Boolean)`
  - `object RingGeometry { fun buildSpec(metric: MetricType, snapshot: GarminSnapshot, config: WidgetConfig): RingRenderSpec }`
  - `object RingBitmapRenderer { fun render(spec: RingRenderSpec, sizePx: Int = 192): Bitmap }`

- [ ] **Step 1: Write failing unit test `RingGeometryTest.kt`**

```kotlin
class RingGeometryTest {
    private val config = WidgetConfig()
    private val demo = DemoSnapshotFactory.create(LocalDate.of(2026, 12, 27))

    @Test fun defaultFourMetrics_matchScreenshotStylesAndAngles() {
        val sleep = RingGeometry.buildSpec(MetricType.SLEEP_SCORE, demo, config)
        assertEquals(RingStyle.FULL_GRADIENT, sleep.style)
        assertEquals(0.90f, sleep.progress, 0.001f)
        assertEquals(360f, sleep.maxSweepDeg, 0.001f)
        assertEquals("90", sleep.centerText)

        val bb = RingGeometry.buildSpec(MetricType.BODY_BATTERY, demo, config)
        assertEquals(RingStyle.OPEN_GAUGE, bb.style)
        assertEquals(0.58f, bb.progress, 0.001f)
        assertEquals(135f, bb.startAngleDeg, 0.001f)
        assertEquals(270f, bb.maxSweepDeg, 0.001f)

        val steps = RingGeometry.buildSpec(MetricType.STEPS, demo, config)
        assertEquals(RingStyle.GOAL_PROGRESS, steps.style)
        assertEquals(0.0996f, steps.progress, 0.001f)
        assertEquals("996", steps.centerText)

        val hrv = RingGeometry.buildSpec(MetricType.HRV_STATUS, demo, config)
        assertEquals(RingStyle.STATUS_BADGE, hrv.style)
        assertEquals("In Range", hrv.captionText)
        assertEquals(BadgeGlyph.CHECK, hrv.badgeGlyph)
    }

    @Test fun overGoalSteps_clampsProgressToOneAndFormatsCompact() {
        val highSteps = demo.copy(dailySummary = demo.dailySummary!!.copy(steps = 18500, stepGoal = 10000))
        val spec = RingGeometry.buildSpec(MetricType.STEPS, highSteps, config)
        assertEquals(1.0f, spec.progress, 0.001f)
        assertEquals("18.5k", spec.centerText)
    }

    @Test fun spo2AndHrvMs_scaleWithinConfiguredRanges() {
        val spo2 = RingGeometry.buildSpec(MetricType.SPO2, demo, config)
        assertEquals(0.85f, spo2.progress, 0.01f) // (97 - 80) / 20
        val hrvMs = RingGeometry.buildSpec(MetricType.HRV_MS, demo, config)
        assertEquals(RingStyle.OPEN_GAUGE, hrvMs.style)
        assertTrue(hrvMs.progress in 0f..1f)
    }

    @Test fun missingData_producesZeroProgressAndPlaceholder() {
        val empty = GarminSnapshot(calendarDate = "2026-12-27", syncedAtEpochMs = 0L, isDemo = false)
        val sleep = RingGeometry.buildSpec(MetricType.SLEEP_SCORE, empty, config)
        assertEquals(0f, sleep.progress, 0.001f)
        assertEquals("—", sleep.centerText)
        assertFalse(sleep.hasData)
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "com.garminwidget.app.widget.RingGeometryTest"`
Expected: FAIL with unresolved references.

- [ ] **Step 3: Implement `RingGeometry.kt`, `RingBitmapRenderer.kt`, and all monochrome vector drawables**

Implement all 11 metrics in `RingGeometry` matching Section 5 of the spec (colors, ranges, goals, HRV status colors/glyphs). Implement `RingBitmapRenderer` using Android `Canvas` + `Paint.Cap.ROUND` + rotated `SweepGradient` (`Matrix().apply { setRotate(-90f, cx, cy) }`) for `FULL_GRADIENT`, anti-aliased centered text with `Paint.Align.CENTER` and vertical font metrics centering, and crisp vector-drawn checkmark/exclamation/down-arrow/ellipsis/dash inside the `STATUS_BADGE` circle. Add clean 24×24 vector XML drawables for all 11 metric icons, refresh arrow, warning badge, and adaptive launcher icon.

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "com.garminwidget.app.widget.RingGeometryTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/garminwidget/app/widget app/src/main/res app/src/test/java/com/garminwidget/app/widget
git commit -m "feat: add ring geometry spec, Canvas ring bitmap renderer, and monochrome vector icons"
```

---

### Task 5: Jetpack Glance Responsive Widget (`2×2`, `4×2`, `4×3`, `4×4`), WorkManager Sync & DI Container

**Files:**
- Create: `app/src/main/java/com/garminwidget/app/widget/WidgetLayoutSelector.kt`
- Create: `app/src/main/java/com/garminwidget/app/widget/GarminWidget.kt`
- Create: `app/src/main/java/com/garminwidget/app/widget/GarminWidgetReceiver.kt`
- Create: `app/src/main/java/com/garminwidget/app/widget/RefreshWidgetAction.kt`
- Create: `app/src/main/res/xml/garmin_widget_info.xml`
- Create: `app/src/main/java/com/garminwidget/app/sync/GarminSyncWorker.kt`
- Create: `app/src/main/java/com/garminwidget/app/sync/SyncScheduler.kt`
- Create: `app/src/main/java/com/garminwidget/app/di/AppContainer.kt`
- Create: `app/src/main/java/com/garminwidget/app/GarminWidgetApp.kt`
- Modify: `app/src/main/AndroidManifest.xml` (register `GarminWidgetApp`, `GarminWidgetReceiver`, `garmin_widget_info`)
- Test: `app/src/test/java/com/garminwidget/app/widget/WidgetLayoutSelectorTest.kt`

**Interfaces:**
- Consumes: `GarminModels.kt`, `GarminRepository.kt`, `WidgetConfigStore.kt`, `CredentialStore.kt`, `RingGeometry.kt`, `RingBitmapRenderer.kt`
- Produces:
  - `enum class WidgetLayoutBucket { COMPACT_2X2, STANDARD_4X2, EXPANDED_4X3_ACTIVITY, EXPANDED_4X3_GRID, LARGE_4X4 }`
  - `object WidgetLayoutSelector { fun resolve(widthDp: Float, heightDp: Float, mode4x3: Layout4x3Mode): WidgetLayoutBucket; fun visibleSlots(bucket: WidgetLayoutBucket, slots: List<MetricType>): List<MetricType> }`
  - `class GarminWidget : GlanceAppWidget()` with `SizeMode.Responsive(setOf(COMPACT_SIZE, STANDARD_SIZE, EXPANDED_SIZE, LARGE_SIZE))`
  - `class SyncScheduler(context)` with `fun schedulePeriodic(interval: RefreshInterval)`, `fun enqueueImmediateRefresh()`
  - `class AppContainer(context)` exposing `repository`, `configStore`, `credentialStore`, `syncScheduler`
  - Deep-link extras constants on `MainActivity` / `WidgetDeepLinks`: `EXTRA_DESTINATION` (`"dashboard"`, `"detail"`, `"settings"`), `EXTRA_METRIC_TYPE` (`MetricType.name`)

- [ ] **Step 1: Write failing unit test `WidgetLayoutSelectorTest.kt`**

```kotlin
class WidgetLayoutSelectorTest {
    @Test fun resolve_mapsBreakpointsToExpectedBuckets() {
        assertEquals(WidgetLayoutBucket.COMPACT_2X2, WidgetLayoutSelector.resolve(170f, 150f, Layout4x3Mode.METRICS_AND_ACTIVITY))
        assertEquals(WidgetLayoutBucket.STANDARD_4X2, WidgetLayoutSelector.resolve(300f, 140f, Layout4x3Mode.METRICS_AND_ACTIVITY))
        assertEquals(WidgetLayoutBucket.EXPANDED_4X3_ACTIVITY, WidgetLayoutSelector.resolve(300f, 220f, Layout4x3Mode.METRICS_AND_ACTIVITY))
        assertEquals(WidgetLayoutBucket.EXPANDED_4X3_GRID, WidgetLayoutSelector.resolve(300f, 220f, Layout4x3Mode.EIGHT_METRICS))
        assertEquals(WidgetLayoutBucket.LARGE_4X4, WidgetLayoutSelector.resolve(300f, 320f, Layout4x3Mode.METRICS_AND_ACTIVITY))
    }

    @Test fun visibleSlots_returnsFourForCompactStandardAnd4x3ActivityAndEightForGridAndLarge() {
        val slots = WidgetConfig.DEFAULT_SLOTS
        assertEquals(4, WidgetLayoutSelector.visibleSlots(WidgetLayoutBucket.COMPACT_2X2, slots).size)
        assertEquals(4, WidgetLayoutSelector.visibleSlots(WidgetLayoutBucket.STANDARD_4X2, slots).size)
        assertEquals(4, WidgetLayoutSelector.visibleSlots(WidgetLayoutBucket.EXPANDED_4X3_ACTIVITY, slots).size)
        assertEquals(8, WidgetLayoutSelector.visibleSlots(WidgetLayoutBucket.EXPANDED_4X3_GRID, slots).size)
        assertEquals(8, WidgetLayoutSelector.visibleSlots(WidgetLayoutBucket.LARGE_4X4, slots).size)
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "com.garminwidget.app.widget.WidgetLayoutSelectorTest"`
Expected: FAIL with unresolved references.

- [ ] **Step 3: Implement `WidgetLayoutSelector.kt`, `GarminWidget.kt`, `GarminWidgetReceiver.kt`, `RefreshWidgetAction.kt`, `GarminSyncWorker.kt`, `SyncScheduler.kt`, `AppContainer.kt`, `GarminWidgetApp.kt`, and `garmin_widget_info.xml`**

Configure `garmin_widget_info.xml` with `targetCellWidth="4"`, `targetCellHeight="2"`, `minWidth="110dp"`, `minHeight="110dp"`, `minResizeWidth="110dp"`, `minResizeHeight="110dp"`, `resizeMode="horizontal|vertical"`, `widgetCategory="home_screen"`. In `GarminWidget`, render `#16171A` container (`24dp` corner radius), date header (`EEE, MMM d` or `MMM d` in compact) + optional amber `!` badge when `AuthStatus.EXPIRED_OR_INVALID` + refresh icon (`actionRunCallback<RefreshWidgetAction>()`), and `#202226` (`16dp` radius) metric cards using `Image(ImageProvider(RingBitmapRenderer.render(spec)))` with tap deep links via `actionStartActivity`. In `GarminSyncWorker`, sync via `repository.sync(...)` and call `GarminWidget().updateAll(applicationContext)`.

- [ ] **Step 4: Run tests and verify compilation**

Run: `./gradlew :app:testDebugUnitTest`
Expected: PASS (all unit tests green, Glance + WorkManager code compiles cleanly).

- [ ] **Step 5: Commit**

```bash
git add app/src/main app/src/test
git commit -m "feat: add Jetpack Glance responsive widget, WorkManager sync, and DI container"
```

---

### Task 6: Jetpack Compose Companion App (Dashboard, Metric Details, Customizer, Settings) & Verified APK Build

**Files:**
- Create: `app/src/main/java/com/garminwidget/app/ui/theme/Theme.kt`
- Create: `app/src/main/java/com/garminwidget/app/ui/components/MetricRings.kt`
- Create: `app/src/main/java/com/garminwidget/app/ui/components/DetailCharts.kt`
- Create: `app/src/main/java/com/garminwidget/app/ui/screens/DashboardScreen.kt`
- Create: `app/src/main/java/com/garminwidget/app/ui/screens/MetricDetailScreen.kt`
- Create: `app/src/main/java/com/garminwidget/app/ui/screens/CustomizeWidgetScreen.kt`
- Create: `app/src/main/java/com/garminwidget/app/ui/screens/SettingsScreen.kt`
- Create: `app/src/main/java/com/garminwidget/app/ui/GarminNavHost.kt`
- Create: `app/src/main/java/com/garminwidget/app/MainActivity.kt`
- Modify: `app/src/main/AndroidManifest.xml` (register `MainActivity` with `MAIN`/`LAUNCHER` intent filter and `queries` for `com.garmin.android.apps.connect`)

**Interfaces:**
- Consumes: `AppContainer.kt`, `GarminModels.kt`, `MetricFormatter.kt`, `RingGeometry.kt`, `WidgetLayoutSelector.kt`, `GarminWidget.kt`
- Produces: Complete runnable Android APK (`app/build/outputs/apk/debug/app-debug.apk`) with all 4 screens, widget deep linking, live multi-size widget preview, one-tap widget pinning, and guided Personal API Key setup.

- [ ] **Step 1: Implement theme and reusable Compose visualization components**

Create `Theme.kt` (matching `#0D0E10` screen background, `#16171A` elevated card, `#202226` tile surface, `#4A8CFF` primary, `#C04BFF` sleep accent), `MetricRings.kt` (Compose `Canvas` rings using `RingGeometry.buildSpec` + live interactive `WidgetPreviewCard(snapshot, config, bucket, authStatus, onMetricClick, onRefreshClick)` supporting `2×2`, `4×2`, `4×3` both modes, and `4×4`), and `DetailCharts.kt` (Sleep stacked stage bar for Deep/Light/REM/Awake, Body Battery intraday smooth line chart, HRV baseline range indicator + overnight sparkline, Stress rest/low/med/high distribution bar).

- [ ] **Step 2: Implement the 4 screens (`DashboardScreen`, `MetricDetailScreen`, `CustomizeWidgetScreen`, `SettingsScreen`)**

- `DashboardScreen`: Top bar (title, last synced relative timestamp, Refresh button with loading spinner, Customize & Settings icon buttons), conditional Demo Mode or Expired Key banner, live `4×2` Widget Preview card, 2-column grid of all 11 metrics (tapping opens `MetricDetailScreen`), and Recent Activities section (up to 5 workouts).
- `MetricDetailScreen(metricType)`: Back arrow, large hero ring/badge, metric-specific charts & breakdown cards (Sleep stages/bedtime/vitals, Body Battery charged/drained/high/low/curve, Steps goal/distance/calories/intensity, HRV weekly avg/last night/baseline/sparkline, Stress duration bar, Resting/Min/Max HR, Active/Total/Resting calories, Moderate/Vigorous minutes, Respiration, SpO2), plus "Open Garmin Connect" button launching `com.garmin.android.apps.connect` (gracefully showing a snackbar if not installed).
- `CustomizeWidgetScreen`: Live preview with segmented size switcher (`2×2`, `4×2`, `4×3`, `4×4`), `4×3` layout mode toggle (*4 Metrics + Latest Activity* vs *8 Metrics Grid*), ordered 8-slot list with up/down arrows and metric-picker bottom sheet/dialog using `WidgetConfigMutator`, and **Pin Widget to Home Screen** button (`AppWidgetManager.requestPinAppWidget`). Every config change immediately calls `GarminWidget().updateAll(context)`.
- `SettingsScreen`: Guided Personal API Key onboarding card with "Open Garmin Connect Key Page" (`https://connect.garmin.com/app/settings/personalApiToken`), masked/toggleable key input + Paste from Clipboard button, Global `.com` / China `.cn` region selector, **Test & Save** button (validates live exchange + initial fetch, disables Demo Mode on success, triggers widget update), auto-refresh interval chips (`15m`, `30m`, `60m`, `Manual`), unit system toggle (`Metric km` / `Imperial mi`), editable daily Active Calories (`500`) and Intensity Minutes (`30`) goals, Demo Mode switch, and Clear Credentials button.

- [ ] **Step 3: Implement `GarminNavHost.kt` and `MainActivity.kt` with deep-link handling**

Wire `dashboard`, `detail/{metricType}`, `customize`, and `settings` routes. In `MainActivity`, inspect incoming intent extras (`EXTRA_DESTINATION`, `EXTRA_METRIC_TYPE`) on both `onCreate` and `onNewIntent` so tapping any widget tile opens directly to its `MetricDetailScreen`, tapping the expired-key warning opens `SettingsScreen`, and tapping the widget header opens `DashboardScreen`. Schedule periodic WorkManager sync on app launch based on saved `RefreshInterval`.

- [ ] **Step 4: Run full unit test suite and build debug APK**

Run: `./gradlew :app:testDebugUnitTest :app:assembleDebug`
Expected: `BUILD SUCCESSFUL`, all unit tests pass, and `app/build/outputs/apk/debug/app-debug.apk` is created and non-empty.

- [ ] **Step 5: Verify APK manifest & contents**

Run: `/opt/android-sdk/build-tools/35.0.0/aapt2 dump badging app/build/outputs/apk/debug/app-debug.apk | head -n 30`
Expected: Valid APK with `package: name='com.garminwidget.app'`, `sdkVersion:'26'`, `targetSdkVersion:'35'`, and launchable activity `com.garminwidget.app.MainActivity`.

- [ ] **Step 6: Commit**

```bash
git add app/src/main
git commit -m "feat: add Jetpack Compose companion app screens, charts, widget customizer, and deep links"
```
