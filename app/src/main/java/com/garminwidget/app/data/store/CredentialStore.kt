package com.garminwidget.app.data.store

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.garminwidget.app.data.api.TokenSessionProvider
import com.garminwidget.app.data.security.CryptoCipher
import com.garminwidget.app.model.AuthStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

interface CredentialSessionStore : TokenSessionProvider {
    val authStatus: Flow<AuthStatus>
    suspend fun saveApiKey(apiKey: String)
    suspend fun markAuthExpired()
    suspend fun clearAll()
}

class CredentialStore(
    private val dataStore: DataStore<Preferences>,
    private val cipher: CryptoCipher
) : CredentialSessionStore {

    override val authStatus: Flow<AuthStatus> = dataStore.data.map { prefs ->
        val stored = prefs[KEY_AUTH_STATUS]
        val hasKey = !prefs[KEY_API_KEY_ENC].isNullOrBlank()
        when {
            !hasKey -> AuthStatus.NOT_CONFIGURED
            stored == AuthStatus.EXPIRED_OR_INVALID.name -> AuthStatus.EXPIRED_OR_INVALID
            else -> AuthStatus.VALID
        }
    }

    override suspend fun getApiKey(): String? {
        val enc = dataStore.data.first()[KEY_API_KEY_ENC] ?: return null
        return cipher.decrypt(enc)
    }

    override suspend fun getCachedJwt(): Pair<String, Long>? {
        val prefs = dataStore.data.first()
        val encJwt = prefs[KEY_JWT_ENC] ?: return null
        val exp = prefs[KEY_JWT_EXP] ?: return null
        val jwt = cipher.decrypt(encJwt) ?: return null
        return jwt to exp
    }

    override suspend fun saveCachedJwt(jwt: String, expEpochSeconds: Long) {
        val encrypted = cipher.encrypt(jwt)
        dataStore.edit { prefs ->
            prefs[KEY_JWT_ENC] = encrypted
            prefs[KEY_JWT_EXP] = expEpochSeconds
            if (!prefs[KEY_API_KEY_ENC].isNullOrBlank()) {
                prefs[KEY_AUTH_STATUS] = AuthStatus.VALID.name
            }
        }
    }

    override suspend fun clearCachedJwt() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_JWT_ENC)
            prefs.remove(KEY_JWT_EXP)
        }
    }

    override suspend fun saveApiKey(apiKey: String) {
        val encrypted = cipher.encrypt(apiKey.trim())
        dataStore.edit { prefs ->
            prefs[KEY_API_KEY_ENC] = encrypted
            prefs.remove(KEY_JWT_ENC)
            prefs.remove(KEY_JWT_EXP)
            prefs[KEY_AUTH_STATUS] = AuthStatus.VALID.name
        }
    }

    override suspend fun markAuthExpired() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_JWT_ENC)
            prefs.remove(KEY_JWT_EXP)
            if (!prefs[KEY_API_KEY_ENC].isNullOrBlank()) {
                prefs[KEY_AUTH_STATUS] = AuthStatus.EXPIRED_OR_INVALID.name
            }
        }
    }

    override suspend fun clearAll() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_API_KEY_ENC)
            prefs.remove(KEY_JWT_ENC)
            prefs.remove(KEY_JWT_EXP)
            prefs[KEY_AUTH_STATUS] = AuthStatus.NOT_CONFIGURED.name
        }
    }

    companion object {
        private val KEY_API_KEY_ENC = stringPreferencesKey("cred_api_key_enc")
        private val KEY_JWT_ENC = stringPreferencesKey("cred_jwt_enc")
        private val KEY_JWT_EXP = longPreferencesKey("cred_jwt_exp")
        private val KEY_AUTH_STATUS = stringPreferencesKey("cred_auth_status")
    }
}
