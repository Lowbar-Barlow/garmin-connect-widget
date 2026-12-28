package com.garminwidget.app.data.api

import java.util.Base64
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class GarminPersonalApiClientTest {
    private lateinit var server: MockWebServer
    private val nowSeconds = 1_700_000_000L

    private class InMemoryTokenProvider(
        var apiKey: String? = "test-personal-key",
        var cached: Pair<String, Long>? = null
    ) : TokenSessionProvider {
        override suspend fun getApiKey(): String? = apiKey
        override suspend fun getCachedJwt(): Pair<String, Long>? = cached
        override suspend fun saveCachedJwt(jwt: String, expEpochSeconds: Long) {
            cached = jwt to expEpochSeconds
        }
        override suspend fun clearCachedJwt() {
            cached = null
        }
    }

    private fun makeJwt(exp: Long): String {
        val enc = Base64.getUrlEncoder().withoutPadding()
        val h = enc.encodeToString("""{"alg":"RS256"}""".toByteArray())
        val p = enc.encodeToString("""{"exp":$exp}""".toByteArray())
        return "$h.$p.sig"
    }

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun exchangeApiKeyForJwt_handlesPlainTextWithNewlineAndQuotedJwt() = runTest {
        val jwt = makeJwt(nowSeconds + 86400L)
        server.enqueue(MockResponse().setResponseCode(200).setBody("$jwt\n").addHeader("Content-Type", "text/plain"))
        server.enqueue(MockResponse().setResponseCode(200).setBody("\"$jwt\"").addHeader("Content-Type", "application/json"))

        val client = GarminPersonalApiClient(
            httpClient = OkHttpClient(),
            baseUrlProvider = { server.url("/").toString().trimEnd('/') },
            tokenProvider = InMemoryTokenProvider(),
            clockEpochSeconds = { nowSeconds }
        )

        val (token1, exp1) = client.exchangeApiKeyForJwt("my-key", server.url("/").toString().trimEnd('/'))
        val req1 = server.takeRequest()
        assertEquals("POST", req1.method)
        assertEquals("/personalapitoken-service/personal-api/personal-api-key/token", req1.path)
        assertEquals("ApiKey my-key", req1.getHeader("Authorization"))
        assertEquals(jwt, token1)
        assertEquals(nowSeconds + 86400L, exp1)

        val (token2, _) = client.exchangeApiKeyForJwt("my-key", server.url("/").toString().trimEnd('/'))
        assertEquals(jwt, token2)
    }

    @Test
    fun fetchDailySummary_reusesValidCachedJwtWithoutTokenExchange() = runTest {
        val jwt = makeJwt(nowSeconds + 86400L)
        val provider = InMemoryTokenProvider(cached = jwt to (nowSeconds + 86400L))
        server.enqueue(
            MockResponse().setResponseCode(200).setBody("""{"data":[{"calendarDate":"2026-12-27","movement":{"steps":{"value":996}}}]}""")
        )

        val client = GarminPersonalApiClient(
            httpClient = OkHttpClient(),
            baseUrlProvider = { server.url("/").toString().trimEnd('/') },
            tokenProvider = provider,
            clockEpochSeconds = { nowSeconds }
        )

        val summary = client.fetchDailySummary("2026-12-27")
        assertEquals(996, summary?.steps)
        assertEquals(1, server.requestCount)
        assertEquals("Bearer $jwt", server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun fetchDailySummary_reExchangesOnceOn401AndRetries() = runTest {
        val oldJwt = makeJwt(nowSeconds + 7200L)
        val freshJwt = makeJwt(nowSeconds + 86400L)
        val provider = InMemoryTokenProvider(cached = oldJwt to (nowSeconds + 7200L))

        server.enqueue(MockResponse().setResponseCode(401))
        server.enqueue(MockResponse().setResponseCode(200).setBody(freshJwt))
        server.enqueue(
            MockResponse().setResponseCode(200).setBody("""{"data":[{"calendarDate":"2026-12-27","movement":{"steps":{"value":1234}}}]}""")
        )

        val client = GarminPersonalApiClient(
            httpClient = OkHttpClient(),
            baseUrlProvider = { server.url("/").toString().trimEnd('/') },
            tokenProvider = provider,
            clockEpochSeconds = { nowSeconds }
        )

        val summary = client.fetchDailySummary("2026-12-27")
        assertEquals(1234, summary?.steps)
        assertEquals(3, server.requestCount)
        assertEquals(freshJwt, provider.cached?.first)
    }

    @Test
    fun exchangeApiKey_throwsAuthExpiredOn401Or403() = runTest {
        server.enqueue(MockResponse().setResponseCode(403))
        val client = GarminPersonalApiClient(
            httpClient = OkHttpClient(),
            baseUrlProvider = { server.url("/").toString().trimEnd('/') },
            tokenProvider = InMemoryTokenProvider(),
            clockEpochSeconds = { nowSeconds }
        )

        var caught = false
        try {
            client.fetchDailySummary("2026-12-27")
        } catch (_: GarminApiException.AuthExpiredException) {
            caught = true
        }
        assertTrue(caught)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun fetchSleepAndHrv_returnNullOnHttp204() = runTest {
        val jwt = makeJwt(nowSeconds + 86400L)
        val provider = InMemoryTokenProvider(cached = jwt to (nowSeconds + 86400L))
        server.enqueue(MockResponse().setResponseCode(204))
        server.enqueue(MockResponse().setResponseCode(204))

        val client = GarminPersonalApiClient(
            httpClient = OkHttpClient(),
            baseUrlProvider = { server.url("/").toString().trimEnd('/') },
            tokenProvider = provider,
            clockEpochSeconds = { nowSeconds }
        )

        assertNull(client.fetchDailySleep("2026-12-27"))
        assertNull(client.fetchDailyHrv("2026-12-27"))
    }

    @Test
    fun fetchDailySummary_retriesOn429WithRetryAfterZero() = runTest {
        val jwt = makeJwt(nowSeconds + 86400L)
        val provider = InMemoryTokenProvider(cached = jwt to (nowSeconds + 86400L))
        server.enqueue(MockResponse().setResponseCode(429).addHeader("Retry-After", "0"))
        server.enqueue(
            MockResponse().setResponseCode(200).setBody("""{"data":[{"calendarDate":"2026-12-27","movement":{"steps":{"value":500}}}]}""")
        )

        val client = GarminPersonalApiClient(
            httpClient = OkHttpClient(),
            baseUrlProvider = { server.url("/").toString().trimEnd('/') },
            tokenProvider = provider,
            clockEpochSeconds = { nowSeconds }
        )

        val summary = client.fetchDailySummary("2026-12-27")
        assertEquals(500, summary?.steps)
        assertEquals(2, server.requestCount)
    }
}
