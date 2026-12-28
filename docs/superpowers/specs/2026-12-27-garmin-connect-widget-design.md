# Garmin Connect Android Widget & Companion App — Design Document

**Date:** 2026-12-27  
**Platform:** Android (Native Kotlin, Jetpack Compose, Jetpack Glance)  
**Data Source:** Official Garmin Connect Personal API  

---

## 1. Intent & Why

Garmin wearables—especially screenless bands like the Garmin CIRQA—rely heavily on the Garmin Connect phone app, yet Garmin does not provide a clean, glanceable Android home-screen widget. Users want to check key recovery and activity numbers directly on their Android home screen without launching Garmin Connect every time.

This project builds a native Android home-screen widget and companion app that:
1. Matches the visual polish of the reference dark rounded-card widget out of the box (date + refresh button header above four dark tiles: **Sleep Score**, **Body Battery**, **Steps**, and **HRV Status**).
2. Connects directly to Garmin's official **Garmin Connect Personal API** using a user-generated Personal API Key—no passwords, no scraping, no third-party relay server.
3. Supports **swapping/customizing metrics**, **responsive resizing** across multiple Android home-screen layouts, and **tapping through to rich in-app detail views**.

---

## 2. Goals, Non-Goals & Anti-Goals

### Goals
- **Faithful default 4×2 visual design (matching reference screenshot):**
  - Outer widget container: dark charcoal `#16171A`, `24dp` corner radius, `12dp` outer padding.
  - Header row: formatted date (`EEE, MMM d`, e.g., `Sun, Dec 27`) in `#EAECEF` semi-bold `15sp` on the left; circular refresh icon (`20dp` glyph in `#9AA0A6` inside a `36dp` touch target) on the right. When credentials are expired/invalid, a small amber `!` dot/pill sits immediately to the left of the refresh icon; tapping it opens Settings.
  - Four equal-width dark inner cards (`#202226`, `16dp` corner radius, `6dp` horizontal gap):
    - **Ring tiles (all numeric metrics) are icon-only above the ring—no text label below the ring**, matching the reference screenshot:
      1. **Sleep Score:** `Zz` star icon (`18dp`, `#9AA0A6`) above a `56dp` full 360° ring (`5dp` stroke, rounded caps, `#34373D` track) with a purple-to-blue sweep gradient (`#C04BFF` → `#4A8CFF`) and centered bold white score (`0–100`).
      2. **Body Battery:** Person-with-arc icon (`18dp`, `#9AA0A6`) above a `56dp` open-bottom 270° gauge arc (`135°` to `405°`, `5dp` stroke, rounded caps) with `#4A8CFF` fill and centered bold white level (`0–100`).
      3. **Steps:** Footprints icon (`18dp`, `#9AA0A6`) above a `56dp` 360° goal-progress ring starting at 12 o'clock (`-90°`) with `#4A8CFF` fill proportional to `steps / dailyStepGoal` and centered bold white count (`996`, or compact `10.2k` at ≥ 10,000).
    - **Status-badge tiles (HRV Status):**
      4. **HRV Status:** Heart-with-check icon (`18dp`, `#9AA0A6`) above a `38dp` solid circular badge (`#4A8CFF` fill with dark `#16171A` bold checkmark for `BALANCED`) and a single-line `11sp` `#9AA0A6` caption below (`In Range`, `Unbalanced`, `Low`, `Poor`, `Calibrating`, or `No Data`).
- **Swappable & customizable metrics:** Users can configure up to 8 ordered widget slots (shared across widget instances) from 11 Personal API metrics:
  - **Default slots 1–4** (shown on `2×2` and `4×2`): `SLEEP_SCORE`, `BODY_BATTERY`, `STEPS`, `HRV_STATUS`.
  - **Default slots 5–8** (revealed on `4×3` 8-metric mode and `4×4`): `STRESS`, `RESTING_HR`, `ACTIVE_CALORIES`, `INTENSITY_MINUTES`.
  - **Additional selectable metrics:** `HRV_MS`, `RESPIRATION`, `SPO2`.
- **Responsive resizing (`SizeMode.Responsive`):**
  - **Compact (`2×2`, width < 220dp):** Compact header (`MMM d` + refresh icon) + 2×2 grid of slots 1–4 (icon-only compact rings, `44dp` ring diameter).
  - **Standard (`4×2`, width ≥ 220dp, height < 200dp — default):** Matches reference screenshot—header + single 4-column row of slots 1–4.
  - **Expanded (`4×3`, width ≥ 220dp, height 200dp–299dp):** Header + configurable layout mode (set in Customize):
    - *4 Metrics + Latest Activity (default):* 4-column row of slots 1–4 above a compact dark Latest Activity card (sport icon, activity name, duration/distance, calories).
    - *8 Metrics Grid:* Two 4-column rows showing slots 1–8.
  - **Large (`4×4`, width ≥ 220dp, height ≥ 300dp):** Header + two 4-column rows (slots 1–8) + Latest Activity footer strip.
- **In-app extra details:** Tapping a metric card on the widget deep-links to that metric's detail screen; tapping the header opens the Today Dashboard.
  - **Today Dashboard:** Live `4×2` widget preview, last-synced relative timestamp, manual refresh, 2-column grid of all tracked daily metrics, and Recent Activities list.
  - **Metric Detail Screens:**
    - *Sleep:* Score ring, total duration & naps, stage breakdown bar (Deep / Light / REM / Awake), bedtime–wake local times, avg sleep HR, sleep stress, avg respiration, avg SpO2.
    - *Body Battery:* Current score ring, Charged (`+X`) & Drained (`-Y`), Daily Min/Max, and intraday Body Battery curve chart (when intraday readings are returned).
    - *Steps:* Steps vs daily step goal ring, distance (km or mi), total/active/resting calories, moderate + vigorous intensity minutes.
    - *HRV:* Status badge, last night avg & 7-day weekly avg, visual baseline range bar (`lowUpper`, `balancedLow`–`balancedUpper`), and overnight HRV sparkline (when returned).
    - *Stress / Resting HR / Active Calories / Intensity Minutes / Respiration / SpO2:* Focused daily breakdown cards (e.g., stress rest/low/medium/high duration bar; resting/min/max HR; separate moderate & vigorous minutes).
    - *Recent Activities:* Up to 5 recent activities with sport type, local date/time, duration, distance, avg pace/speed, calories, avg/max HR, aerobic/anaerobic training effect, and Body Battery delta.
- **Frictionless setup & instant preview:**
  - Guided onboarding for Garmin Personal API Key (one-tap link to `https://connect.garmin.com/app/settings/personalApiToken`, Paste button, Global `.com` / China `.cn` toggle, "Test & Save" button).
  - **Demo Mode** active out of the box before a key is configured, seeded with sample data matching the screenshot (`90`, `58`, `996`, `In Range`) so the user can place, resize, and customize the widget immediately.
  - One-tap **Pin Widget to Home Screen** (`AppWidgetManager.requestPinAppWidget`).

### Non-Goals
- Unofficial Garmin SSO email/password login or cookie scraping (broken by Garmin's March 2026 auth changes).
- Cloud backend, relay server, or user accounts.
- Writing data back to Garmin Connect (Personal API is strictly read-only).
- Multiple simultaneous Garmin accounts or per-instance divergent widget configs.
- Wear OS or Garmin Connect IQ watch apps.

### Anti-Goals
- **No plaintext secrets:** Never store the Personal API Key or 24-hour Bearer JWT in unencrypted preferences, and never log keys, tokens, or raw health payloads.
- **No broken/blank cards on missing data:** HTTP `204 No Content` on sleep/HRV renders a clean `—` placeholder with a muted track rather than failing the refresh.
- **No silent auth failures:** Expired or revoked Personal API keys trigger a clear in-app banner and a header warning dot on the widget while keeping last cached data visible.
- **No battery or rate-limit abuse:** Use `WorkManager` constraints (`NetworkType.CONNECTED`) and smart tiered syncing so once-per-morning endpoints are not re-polled all day.

---

## 3. Approaches Considered

| Approach | Summary | Trade-offs | Decision |
|---|---|---|---|
| **1. Native Kotlin + Jetpack Compose + Jetpack Glance (`SizeMode.Responsive`) + Canvas rings** | Single Kotlin Android app. Compose powers the dashboard, detail screens, customizer, and onboarding. Glance drives responsive widget layouts (`2×2`, `4×2`, `4×3`, `4×4`). An offscreen `Canvas` renderer draws high-DPI ring bitmaps for exact visual fidelity. | Slightly larger library footprint than raw XML, and rings use bitmap rendering (required anyway since `RemoteViews` lacks gradient arcs), but makes swappable slots and multi-size responsive layouts dramatically cleaner and more maintainable. | **Chosen** (approved by user) |
| **2. Native Kotlin + Jetpack Compose + Classic `AppWidgetProvider` XML** | Same Compose app and Canvas rings, with traditional XML widget layouts switched in `onAppWidgetOptionsChanged`. | Smaller dependency footprint, but dynamically rebinding customizable metric slots across 4 XML layout buckets adds heavy boilerplate and brittle layout duplication. | Rejected |
| **3. Flutter + `home_widget` native bridge** | Flutter UI syncing JSON to a native Kotlin widget layer. | Doubles the toolchain (Dart + Kotlin) and inflates APK size with no benefit for an Android-only app. | Rejected |

---

## 4. Garmin Connect Personal API Wire Contract

### Base URL & Authentication
- **Global base URL (default):** `https://personal.connectapi.garmin.com`
- **China base URL (optional setting):** `https://personal.connectapi.garmin.cn`
- **Scopes:** Garmin Personal API Keys are single-scope read-only keys (one active key per account, no granular scope selection in Garmin Connect).
- **Token Exchange:**
  - `POST /personalapitoken-service/personal-api/personal-api-key/token`
  - Headers: `Authorization: ApiKey <personal_api_key>`, `Accept: */*`
  - Response: **Raw plain-text JWT string** (`text/plain`, NOT JSON; trim whitespace and defensively strip surrounding quotes if ever present). Valid 24 hours or until key expiry; no refresh tokens.
  - Decode JWT payload (`exp` claim) locally without signature verification, cache encrypted, and re-exchange proactively when `< 1 hour` remains or once upon HTTP `401` on a data request.
  - HTTP `401` or `403` from the token endpoint itself marks credentials as `EXPIRED_OR_INVALID` without retrying.

### Endpoints & Verified Wire Shapes
All data requests send `Authorization: Bearer <jwt>` and `Accept: application/json`, using the device's local calendar date (`YYYY-MM-DD`). All parsers use `kotlinx.serialization` with `ignoreUnknownKeys = true`, `coerceInputValues = true`, and defensive JSON unwrapping via `JsonElement` where Garmin may return either a wrapper object or a bare array.

1. **Daily Summary:** `GET /usersummary-service/v2/dailysummaries?startDate={date}&endDate={date}`
   - **Root shape:** Wrapper object `{ "data": [ UserDailySummaryV2DTO ] }` (defensively also accepts a bare JSON array `[ UserDailySummaryV2DTO ]`). Days without data are omitted (empty list → null summary).
   - **Fields:**
     - `calendarDate`: `"YYYY-MM-DD"`
     - `movement.steps.value` (Int), `movement.steps.distanceInMeters` (Double)
     - `calories.burnedTotal` / `burnedActive` / `burnedResting` (Int, kcal)
     - `heartRate.restingValue` / `minValue` / `maxValue` (Int, bpm)
     - `intensityMinutes.moderate` / `vigorous` (Int, minutes; vigorous is raw minutes, weighted `2×` in total intensity calculation)
     - `stress.avgLevel` / `maxLevel` (Int, 0–100), `stress.{rest,activity,lowStress,mediumStress,highStress}DurationInMillis` (Long)
     - `respiration.avgValue` / `minValue` / `maxValue` / `latestValue` (Double, brpm)
     - `bodyBattery.latestValue` / `minValue` / `maxValue` / `chargedValue` / `drainedValue` (Int)
     - `pulseOx.avgValue` / `latestValue` (Double, % — parsed defensively if present)

2. **Daily Steps Goal:** `GET /usersummary-service/stats/steps/daily/{date}/{date}`
   - **Root shape:** JSON array `[ { "calendarDate": "...", "totalSteps": Int, "stepGoal": Int, "totalDistance": Int } ]` (defensively unwraps `data` if wrapped).
   - Fallback step goal: `10,000` if absent or `<= 0`.

3. **Daily Sleep:** `GET /sleep-service/sleep/dailySleep?date={date}`
   - **HTTP 204:** No sleep recorded for `date` → `null`.
   - **Root shape:** JSON object containing fields directly at root (defensively unwraps `dailySleepDTO` if nested):
     - `calendarDate`: `"YYYY-MM-DD"` (may be null if only nap metadata is present)
     - `sleepStartTimestampGMT`, `sleepEndTimestampGMT`: numeric epoch milliseconds (`Long`, UTC)
     - `sleepTimeSeconds`, `napTimeSeconds`, `deepSleepSeconds`, `lightSleepSeconds`, `remSleepSeconds`, `awakeSleepSeconds` (Int, seconds)
     - `sleepScores.overall.value` (Int, 0–100)
     - `avgHeartRate` (Double/Int, bpm), `avgSleepStress` (Double, 0–100), `averageRespirationValue` (Double, brpm), `averageSpO2Value` (Double, %)

4. **Daily HRV:** `GET /hrv-service/hrv/{date}`
   - **HTTP 204:** No HRV recorded for `date` → `null`.
   - **Root shape:** JSON object `{ "hrvSummary": { ... }, "hrvReadings": [ ... ] }`:
     - `hrvSummary.lastNightAvg` (Int?), `hrvSummary.weeklyAvg` (Int?), `hrvSummary.status` (String?)
     - `hrvSummary.baseline.{lowUpper, balancedLow, balancedUpper}` (Int?)
     - `hrvReadings`: optional array of `{ "hrvValue": Int, "readingTimeGMT": String/Long?, "readingTimeLocal": String? }` parsed defensively into `(index/time, value)` points for the overnight sparkline.
   - **HRV Status UI mapping:**
     - `"BALANCED"` → `"In Range"` (blue `#4A8CFF` circle + checkmark)
     - `"UNBALANCED"` → `"Unbalanced"` (amber `#F5A623` circle + `!`)
     - `"LOW"` → `"Low"` (red `#EF5350` circle + `↓`)
     - `"POOR"` → `"Poor"` (red `#EF5350` circle + `↓`)
     - `"CALIBRATING"` → `"Calibrating"` (muted `#5F6368` circle + `…`)
     - `"NONE"` / unknown / `null` → `"No Data"` (muted `#5F6368` circle + `—`)

5. **Intraday Body Battery Curve:** `GET /wellness-service/wellness/bodyBattery/reports/daily?startDate={date}&endDate={date}`
   - **Root shape:** JSON array `[ { "date": "...", "charged": Int?, "drained": Int?, "bodyBatteryValuesArray": [ [epochMs, levelOrNull], ... ] } ]` (defensively unwraps `data` if wrapped, and ignores entries where level is null).

6. **Recent Activities:** `GET /activitylist-service/activities/search/activities?start=0&limit=5`
   - **Root shape:** JSON array `[ ActivityDTO ]` (defensively unwraps `data` if wrapped).
   - **Fields & units:** `activityId` (Long), `activityName` (String?), `activityType.typeKey` (String), `startTimeLocal` (String `"YYYY-MM-DD HH:MM:SS"`), `duration` (Double, seconds), `distance` (Double, meters), `averageSpeed` (Double, m/s), `calories` (Double, kcal), `averageHR` / `maxHR` (Double, bpm), `aerobicTrainingEffect` / `anaerobicTrainingEffect` (Double), `differenceBodyBattery` (Int).

### Smart Tiered Sync & Rate-Limit Protection *(Our Call)*
Garmin enforces unpublished fair-use rate limits on the Personal API. To stay well below limits even on a 15–30 minute background cadence:
- **Always fetched on every sync:** `dailysummaries` (supplies Steps, Body Battery latest/min/max/charged/drained, Stress, Resting HR, Active Calories, Intensity Minutes, Respiration, and PulseOx in **1 call**) + `stats/steps/daily` (for `stepGoal` — skipped if already cached for today).
- **Once-per-morning endpoints:** `dailySleep` and `hrv` are skipped on periodic background syncs once already populated for today's `calendarDate`, and always refreshed on manual tap-to-refresh, app pull-to-refresh, or date rollover.
- **On-demand / layout-aware endpoints:** `bodyBattery/reports/daily` (intraday curve) is fetched on manual refresh or when opening the app/detail view; `activities/search/activities` is fetched on manual refresh, app open, or background sync only when the active layout displays Latest Activity (`4×3` activity mode or `4×4`).
- **Backoff:** HTTP `429` / `5xx` retries up to 2 times respecting `Retry-After` (capped at 30s interactively) or defers to WorkManager exponential backoff in background. Partial failures under `supervisorScope` preserve successful metrics.

---

## 5. Metric Rendering Matrix *(Our Call for Non-Default Metrics)*

Every selectable metric has an explicit ring style, accent color, scale/goal, and compact formatting rule:

| Metric | Style | Accent Color | Scale / Goal | Widget Value Format |
|---|---|---|---|---|
| **Sleep Score** *(default 1)* | `FullGradientRing` (360° from 12 o'clock) | `#C04BFF` → `#4A8CFF` | `0–100` | `"90"` |
| **Body Battery** *(default 2)* | `OpenGaugeRing` (270° open bottom) | `#4A8CFF` | `0–100` | `"58"` |
| **Steps** *(default 3)* | `GoalProgressRing` (360° from 12 o'clock) | `#4A8CFF` | `0..dailyStepGoal` (fallback `10,000`) | `"996"`, `"10.2k"` |
| **HRV Status** *(default 4)* | `StatusBadge` (filled circle + caption) | Status-mapped (blue/amber/red/gray) | Enum status | Caption `"In Range"` etc. |
| **Stress** *(default 5)* | `OpenGaugeRing` (270° open bottom) | `#FFA726` (orange) | `0–100` | `"28"` |
| **Resting HR** *(default 6)* | `OpenGaugeRing` (270° open bottom) | `#EF5350` (red) | `35–100 bpm` | `"52"` |
| **Active Calories** *(default 7)* | `GoalProgressRing` (360° from 12 o'clock) | `#FF7043` (coral) | User-configurable daily goal (default `500 kcal`) | `"420"` |
| **Intensity Minutes** *(default 8)* | `GoalProgressRing` (360° from 12 o'clock) | `#26C6DA` (teal) | `moderate + 2×vigorous` vs user-configurable daily target (default `30 min`) | `"45"` |
| **HRV (ms)** *(optional)* | `OpenGaugeRing` (270° open bottom) | Status-mapped (blue/amber/red) | Baseline `lowUpper..balancedUpper` (fallback `20–100`) | `"64"` |
| **Respiration** *(optional)* | `OpenGaugeRing` (270° open bottom) | `#66BB6A` (green) | `10–25 brpm` | `"14"` |
| **SpO2** *(optional)* | `OpenGaugeRing` (270° open bottom) | `#42A5F5` (sky blue) | `80–100%` (from `dailySummary.pulseOx` with fallback to `dailySleep.averageSpO2Value`) | `"97%"` |

Missing values render as `"—"` with `0f` fill and `#34373D` track.

---

## 6. Architecture, Security & Screens

### Target Environment & Dependencies
- **SDK:** `compileSdk = 35`, `targetSdk = 35`, `minSdk = 26` (Android 8.0+)
- **Core Stack:** Kotlin, Jetpack Compose (Material 3 dark theme), Navigation Compose, Jetpack Glance AppWidget, OkHttp 4, `kotlinx.serialization`, Jetpack DataStore (`Preferences`), WorkManager.
- **Security (`CredentialStore`):** Android Keystore (`AES/GCM/NoPadding`) encrypts the Personal API Key and cached JWT inside DataStore. Keys and tokens are never logged.

### App Screens & Navigation
1. **Dashboard (`dashboard`):** Top bar (title, last-synced relative time, Refresh, Customize, Settings), conditional Demo Mode / Expired Key banner, live `4×2` Widget Preview card, Today's Metrics 2-column grid, and Recent Activities list.
2. **Metric Detail (`detail/{metricType}`):** Deep-link target from widget tiles and Dashboard cards. Rich breakdown per metric (sleep stage bar, intraday Body Battery curve chart, steps/distance/calories, HRV baseline range bar + overnight sparkline, stress duration bar, resting/min/max HR, moderate vs vigorous minutes) plus an **"Open Garmin Connect"** shortcut (`com.garmin.android.apps.connect`).
3. **Customize Widget (`customize`):** Reorder/swap slots 1–8 (preventing duplicates), toggle `4×3` mode (*4 Metrics + Latest Activity* vs *8 Metrics Grid*), live interactive preview switcher (`2×2`, `4×2`, `4×3`, `4×4`), and **Pin Widget to Home Screen** button.
4. **Settings & API Setup (`settings`):** Step-by-step Personal API Key onboarding with browser button (`https://connect.garmin.com/app/settings/personalApiToken`), Paste button, region selector (Global `.com` / China `.cn`), **Test & Save** button, auto-refresh interval (`15 min`, `30 min` default, `60 min`, `Manual only`), unit system (Locale default / Metric km / Imperial mi), daily goals for Active Calories (`500 kcal`) and Intensity Minutes (`30 min`), Demo Mode toggle, and Clear Credentials.

---

## 7. Decisions Made vs. Left to the Builder

### Decided by User
- Platform: Native Android home-screen widget installed directly on the phone.
- Architecture: Option 1 — Native Kotlin + Jetpack Compose + Jetpack Glance (`SizeMode.Responsive`) with Canvas-rendered rings.
- Core features: Faithful default 4-tile dark widget matching the screenshot, swappable/customizable metrics, responsive resizing into multiple layouts, and in-app detail views.

### Calls Made by Designer (Reviewable Before Approval)
- **Authentication:** Official Garmin Connect Personal API Key (encrypted via Android Keystore); Demo Mode active until a key is saved, seeded with screenshot sample values (`90`, `58`, `996`, `In Range`).
- **Tile anatomy:** Numeric ring tiles are icon-only above the ring (no bottom text label) to match the screenshot; HRV Status shows its short status caption below the circle.
- **Shared widget config:** One shared 8-slot configuration across all placed widget instances (simpler Customize UX).
- **Default slots:** Slots 1–4 = Sleep Score, Body Battery, Steps, HRV Status; Slots 5–8 = Stress, Resting HR, Active Calories, Intensity Minutes.
- **Default `4×3` expanded layout:** 4 metrics + Latest Activity strip (switchable to 8 metrics grid in Customize).
- **Smart tiered syncing:** Background syncs default to 30 minutes and skip re-fetching Sleep and HRV once populated for today to stay comfortably under Garmin's rate limits.
- **Non-default metric scaling & goals:** Configurable daily goals in Settings for Active Calories (`500 kcal`) and Intensity Minutes (`30 min`, counting vigorous minutes `2×` like Garmin Connect); SpO2 scaled `80–100%` from daily summary with sleep fallback; HRV ms scaled against the user's baseline range.

### Left to the Builder
- Exact Gradle/Kotlin/AGP/Compose BOM/Glance/OkHttp/WorkManager dependency versions compatible with JDK 21 and Android SDK 35 in this workspace.
- Application ID (`com.garminwidget.app`), launcher icon, monochrome vector icon drawables, and ProGuard/R8 rules.
- Manual lightweight `AppContainer` DI layout and JVM unit test suite covering API wire parsing, JWT expiry handling, metric formatting, and ring geometry.
