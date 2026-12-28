package com.garminwidget.app.data.store

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.garminwidget.app.model.GarminSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

interface SnapshotCache {
    val snapshotFlow: Flow<GarminSnapshot?>
    suspend fun saveSnapshot(snapshot: GarminSnapshot)
    suspend fun clear()
}

class SnapshotStore(
    private val dataStore: DataStore<Preferences>
) : SnapshotCache {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override val snapshotFlow: Flow<GarminSnapshot?> = dataStore.data.map { prefs ->
        val raw = prefs[KEY_SNAPSHOT_JSON] ?: return@map null
        runCatching { json.decodeFromString<GarminSnapshot>(raw) }.getOrNull()
    }

    override suspend fun saveSnapshot(snapshot: GarminSnapshot) {
        dataStore.edit { prefs ->
            prefs[KEY_SNAPSHOT_JSON] = json.encodeToString(snapshot)
        }
    }

    override suspend fun clear() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_SNAPSHOT_JSON)
        }
    }

    companion object {
        private val KEY_SNAPSHOT_JSON = stringPreferencesKey("cached_snapshot_json")
    }
}
