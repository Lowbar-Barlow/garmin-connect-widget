package com.garminwidget.app.data.api

import java.util.Base64
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

object JwtExpiryParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun extractExpEpochSeconds(jwt: String): Long? {
        val parts = jwt.trim().split('.')
        if (parts.size < 2) return null
        return try {
            val payloadBytes = Base64.getUrlDecoder().decode(parts[1])
            val payloadText = String(payloadBytes, Charsets.UTF_8)
            val obj = json.parseToJsonElement(payloadText).jsonObject
            obj["exp"]?.jsonPrimitive?.longOrNull
        } catch (_: Exception) {
            null
        }
    }

    fun isTokenUsable(
        expEpochSeconds: Long?,
        nowEpochSeconds: Long,
        minBufferSeconds: Long = 3600L
    ): Boolean {
        if (expEpochSeconds == null) return false
        return (expEpochSeconds - nowEpochSeconds) > minBufferSeconds
    }
}
