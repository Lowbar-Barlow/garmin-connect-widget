package com.garminwidget.app.data.api

import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JwtExpiryParserTest {
    private fun makeJwt(payloadJson: String): String {
        val encoder = Base64.getUrlEncoder().withoutPadding()
        val header = encoder.encodeToString("""{"alg":"RS256","typ":"JWT"}""".toByteArray())
        val payload = encoder.encodeToString(payloadJson.toByteArray())
        return "$header.$payload.signature"
    }

    @Test
    fun extractExpEpochSeconds_decodesValidJwtExp() {
        val jwt = makeJwt("""{"sub":"user1","exp":1800000000}""")
        assertEquals(1800000000L, JwtExpiryParser.extractExpEpochSeconds(jwt))
    }

    @Test
    fun extractExpEpochSeconds_returnsNullOnMalformedJwt() {
        assertNull(JwtExpiryParser.extractExpEpochSeconds("not-a-jwt"))
        assertNull(JwtExpiryParser.extractExpEpochSeconds("a.!!!invalid!!!.c"))
        assertNull(JwtExpiryParser.extractExpEpochSeconds(makeJwt("""{"sub":"no-exp"}""")))
    }

    @Test
    fun isTokenUsable_respectsOneHourBuffer() {
        val now = 1_700_000_000L
        assertTrue(JwtExpiryParser.isTokenUsable(now + 7200L, now))
        assertFalse(JwtExpiryParser.isTokenUsable(now + 3599L, now))
        assertFalse(JwtExpiryParser.isTokenUsable(null, now))
    }
}
