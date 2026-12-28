package com.garminwidget.app.data.api

import com.garminwidget.app.model.ActivityData
import com.garminwidget.app.model.BodyBatteryPoint
import com.garminwidget.app.model.DailySummaryData
import com.garminwidget.app.model.HrvData
import com.garminwidget.app.model.SleepData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

sealed class GarminApiException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class AuthExpiredException(message: String) : GarminApiException(message)
    class RateLimitedException(message: String) : GarminApiException(message)
    class HttpFailureException(val code: Int, message: String) : GarminApiException(message)
}

interface TokenSessionProvider {
    suspend fun getApiKey(): String?
    suspend fun getCachedJwt(): Pair<String, Long>?
    suspend fun saveCachedJwt(jwt: String, expEpochSeconds: Long)
    suspend fun clearCachedJwt()
}

interface GarminDataSource {
    suspend fun exchangeApiKeyForJwt(apiKey: String, baseUrl: String): Pair<String, Long>
    suspend fun fetchDailySummary(date: String): DailySummaryData?
    suspend fun fetchDailyStepGoal(date: String): Pair<Int?, Int?>
    suspend fun fetchDailySleep(date: String): SleepData?
    suspend fun fetchDailyHrv(date: String): HrvData?
    suspend fun fetchBodyBatteryCurve(date: String): List<BodyBatteryPoint>
    suspend fun fetchRecentActivities(limit: Int = 5): List<ActivityData>
}

class GarminPersonalApiClient(
    private val httpClient: OkHttpClient,
    private val baseUrlProvider: suspend () -> String,
    private val tokenProvider: TokenSessionProvider,
    private val clockEpochSeconds: () -> Long = { System.currentTimeMillis() / 1000L }
) : GarminDataSource {

    private val tokenMutex = Mutex()
    @Volatile
    private var lastShortLivedJwt: String? = null

    private fun isPrintableAsciiToken(value: String): Boolean {
        return value.isNotEmpty() && value.all { ch -> ch.code in 0x21..0x7E }
    }

    private fun isStructurallyValidJwt(jwt: String): Boolean {
        if (!isPrintableAsciiToken(jwt)) return false
        val parts = jwt.split('.')
        return parts.size == 3 && parts.all { it.isNotEmpty() }
    }

    override suspend fun exchangeApiKeyForJwt(apiKey: String, baseUrl: String): Pair<String, Long> {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            throw GarminApiException.AuthExpiredException("Garmin Personal API key is missing.")
        }
        if (!isPrintableAsciiToken(cleanKey)) {
            throw IllegalArgumentException("Personal API key contains invalid whitespace or non-ASCII characters.")
        }
        val url = "${baseUrl.trimEnd('/')}/personalapitoken-service/personal-api/personal-api-key/token"
        val request = Request.Builder()
            .url(url)
            .post(ByteArray(0).toRequestBody(null))
            .header("Authorization", "ApiKey $cleanKey")
            .header("Accept", "*/*")
            .build()

        return withContext(Dispatchers.IO) {
            httpClient.newCall(request).execute().use { response ->
                val code = response.code
                val rawBody = response.body?.string().orEmpty().trim()
                if (code == 401 || code == 403) {
                    throw GarminApiException.AuthExpiredException("Personal API key was rejected (HTTP $code).")
                }
                if (code == 429) {
                    throw GarminApiException.RateLimitedException("Rate limited while obtaining token.")
                }
                if (!response.isSuccessful) {
                    throw GarminApiException.HttpFailureException(code, "Token exchange failed (HTTP $code).")
                }
                val cleanJwt = rawBody.trim().trim('"').trim()
                if (!isStructurallyValidJwt(cleanJwt)) {
                    throw GarminApiException.HttpFailureException(
                        code,
                        "Unexpected non-JWT response from Garmin token endpoint."
                    )
                }
                val now = clockEpochSeconds()
                val exp = JwtExpiryParser.extractExpEpochSeconds(cleanJwt)
                    ?: (now + 23 * 3600L)
                if ((exp - now) <= 3600L) {
                    lastShortLivedJwt = cleanJwt
                } else {
                    lastShortLivedJwt = null
                }
                cleanJwt to exp
            }
        }
    }

    private suspend fun getValidBearerToken(failedToken: String? = null): String {
        return tokenMutex.withLock {
            val now = clockEpochSeconds()
            val cached = tokenProvider.getCachedJwt()
            if (cached != null && cached.first != failedToken) {
                val minBuffer = if (cached.first == lastShortLivedJwt) 60L else 3600L
                if (JwtExpiryParser.isTokenUsable(cached.second, now, minBuffer)) {
                    return@withLock cached.first
                }
            }
            if (failedToken != null) {
                tokenProvider.clearCachedJwt()
                if (lastShortLivedJwt == failedToken) lastShortLivedJwt = null
            }
            val apiKey = tokenProvider.getApiKey()?.trim()
            if (apiKey.isNullOrEmpty()) {
                throw GarminApiException.AuthExpiredException("No Garmin Personal API key configured.")
            }
            val baseUrl = baseUrlProvider()
            val (jwt, exp) = exchangeApiKeyForJwt(apiKey, baseUrl)
            tokenProvider.saveCachedJwt(jwt, exp)
            jwt
        }
    }

    private suspend fun executeGet(path: String): String? {
        val baseUrl = baseUrlProvider().trimEnd('/')
        val url = "$baseUrl$path"
        var hasRetriedAuth = false
        var attempt = 0
        val maxRetries = 2
        var token = getValidBearerToken()

        while (true) {
            val request = Request.Builder()
                .url(url)
                .get()
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/json")
                .build()

            val result = withContext(Dispatchers.IO) {
                httpClient.newCall(request).execute().use { response ->
                    val code = response.code
                    val retryAfter = response.header("Retry-After")
                    val body = if (code == 204) null else response.body?.string()
                    Triple(code, retryAfter, body)
                }
            }

            val (code, retryAfterHeader, body) = result
            when {
                code == 204 -> return null
                code in 200..299 -> return body
                code == 401 -> {
                    if (hasRetriedAuth) {
                        throw GarminApiException.AuthExpiredException("Unauthorized after token refresh.")
                    }
                    hasRetriedAuth = true
                    token = getValidBearerToken(failedToken = token)
                }
                code == 403 -> {
                    throw GarminApiException.AuthExpiredException("Forbidden (HTTP 403).")
                }
                code == 429 || code in 500..599 -> {
                    if (attempt >= maxRetries) {
                        if (code == 429) {
                            throw GarminApiException.RateLimitedException("Garmin API rate limit exceeded.")
                        }
                        throw GarminApiException.HttpFailureException(code, "Server error (HTTP $code).")
                    }
                    val waitSeconds = parseRetryAfterSeconds(retryAfterHeader, attempt)
                    if (waitSeconds > 30L) {
                        throw GarminApiException.RateLimitedException("Rate limited; retry window too long (${waitSeconds}s).")
                    }
                    if (waitSeconds > 0L) {
                        delay(waitSeconds * 1000L)
                    }
                    attempt++
                }
                else -> {
                    throw GarminApiException.HttpFailureException(code, "Request failed (HTTP $code).")
                }
            }
        }
    }

    private fun parseRetryAfterSeconds(header: String?, attempt: Int): Long {
        val parsed = header?.trim()?.toLongOrNull()
        if (parsed != null && parsed >= 0L) return parsed
        return (attempt + 1) * 2L
    }

    override suspend fun fetchDailySummary(date: String): DailySummaryData? {
        val body = executeGet("/usersummary-service/v2/dailysummaries?startDate=$date&endDate=$date")
            ?: return null
        return GarminJsonParsers.parseDailySummary(body, date)
    }

    override suspend fun fetchDailyStepGoal(date: String): Pair<Int?, Int?> {
        val body = executeGet("/usersummary-service/stats/steps/daily/$date/$date")
            ?: return null to null
        return GarminJsonParsers.parseDailyStepGoal(body, date)
    }

    override suspend fun fetchDailySleep(date: String): SleepData? {
        val body = executeGet("/sleep-service/sleep/dailySleep?date=$date")
            ?: return null
        return GarminJsonParsers.parseDailySleep(body)
    }

    override suspend fun fetchDailyHrv(date: String): HrvData? {
        val body = executeGet("/hrv-service/hrv/$date")
            ?: return null
        return GarminJsonParsers.parseDailyHrv(body)
    }

    override suspend fun fetchBodyBatteryCurve(date: String): List<BodyBatteryPoint> {
        val body = executeGet("/wellness-service/wellness/bodyBattery/reports/daily?startDate=$date&endDate=$date")
            ?: return emptyList()
        return GarminJsonParsers.parseBodyBatteryCurve(body)
    }

    override suspend fun fetchRecentActivities(limit: Int): List<ActivityData> {
        val body = executeGet("/activitylist-service/activities/search/activities?start=0&limit=$limit")
            ?: return emptyList()
        return GarminJsonParsers.parseRecentActivities(body)
    }
}
