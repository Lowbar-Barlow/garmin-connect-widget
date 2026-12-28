package com.garminwidget.app.data.store

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.garminwidget.app.model.GarminRegion
import com.garminwidget.app.model.Layout4x3Mode
import com.garminwidget.app.model.MetricType
import com.garminwidget.app.model.RefreshInterval
import com.garminwidget.app.model.UnitSystem
import com.garminwidget.app.model.WidgetConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object WidgetConfigMutator {
    private const val SLOT_COUNT = 8

    fun normalizeSlots(slots: List<MetricType>): List<MetricType> {
        val unique = LinkedHashSet<MetricType>()
        slots.forEach { if (unique.size < SLOT_COUNT) unique.add(it) }
        WidgetConfig.DEFAULT_SLOTS.forEach { if (unique.size < SLOT_COUNT) unique.add(it) }
        MetricType.entries.forEach { if (unique.size < SLOT_COUNT) unique.add(it) }
        return unique.toList()
    }

    fun setSlotMetric(slots: List<MetricType>, index: Int, metric: MetricType): List<MetricType> {
        val current = normalizeSlots(slots).toMutableList()
        if (index !in current.indices) return current
        val existingIdx = current.indexOf(metric)
        if (existingIdx == index) return current
        if (existingIdx >= 0) {
            val previous = current[index]
            current[index] = metric
            current[existingIdx] = previous
        } else {
            current[index] = metric
        }
        return current
    }

    fun moveSlot(slots: List<MetricType>, fromIndex: Int, toIndex: Int): List<MetricType> {
        val current = normalizeSlots(slots).toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) {
            return current
        }
        val moved = current.removeAt(fromIndex)
        current.add(toIndex, moved)
        return current
    }
}

interface WidgetConfigRepository {
    val configFlow: Flow<WidgetConfig>
    suspend fun updateSlots(slots: List<MetricType>)
    suspend fun setLayout4x3Mode(mode: Layout4x3Mode)
    suspend fun setRefreshInterval(interval: RefreshInterval)
    suspend fun setUnitSystem(unitSystem: UnitSystem)
    suspend fun setRegion(region: GarminRegion)
    suspend fun setActiveCaloriesGoal(goal: Int)
    suspend fun setIntensityMinutesGoal(goal: Int)
    suspend fun setDemoModeEnabled(enabled: Boolean)
}

class WidgetConfigStore(
    private val dataStore: DataStore<Preferences>
) : WidgetConfigRepository {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override val configFlow: Flow<WidgetConfig> = dataStore.data.map { prefs ->
        val raw = prefs[KEY_WIDGET_CONFIG]
        if (raw.isNullOrBlank()) {
            WidgetConfig()
        } else {
            runCatching {
                val parsed = json.decodeFromString<WidgetConfig>(raw)
                parsed.copy(slots = WidgetConfigMutator.normalizeSlots(parsed.slots))
            }.getOrElse { WidgetConfig() }
        }
    }

    private suspend fun updateConfig(transform: (WidgetConfig) -> WidgetConfig) {
        dataStore.edit { prefs ->
            val current = prefs[KEY_WIDGET_CONFIG]?.let {
                runCatching { json.decodeFromString<WidgetConfig>(it) }.getOrNull()
            } ?: WidgetConfig()
            val updated = transform(current).let {
                it.copy(slots = WidgetConfigMutator.normalizeSlots(it.slots))
            }
            prefs[KEY_WIDGET_CONFIG] = json.encodeToString(updated)
        }
    }

    override suspend fun updateSlots(slots: List<MetricType>) = updateConfig { it.copy(slots = slots) }
    override suspend fun setLayout4x3Mode(mode: Layout4x3Mode) = updateConfig { it.copy(layout4x3Mode = mode) }
    override suspend fun setRefreshInterval(interval: RefreshInterval) = updateConfig { it.copy(refreshInterval = interval) }
    override suspend fun setUnitSystem(unitSystem: UnitSystem) = updateConfig { it.copy(unitSystem = unitSystem) }
    override suspend fun setRegion(region: GarminRegion) = updateConfig { it.copy(region = region) }
    override suspend fun setActiveCaloriesGoal(goal: Int) = updateConfig { it.copy(activeCaloriesGoal = goal.coerceIn(50, 5000)) }
    override suspend fun setIntensityMinutesGoal(goal: Int) = updateConfig { it.copy(intensityMinutesGoal = goal.coerceIn(5, 300)) }
    override suspend fun setDemoModeEnabled(enabled: Boolean) = updateConfig { it.copy(demoModeEnabled = enabled) }

    companion object {
        private val KEY_WIDGET_CONFIG = stringPreferencesKey("widget_config_json")
    }
}
