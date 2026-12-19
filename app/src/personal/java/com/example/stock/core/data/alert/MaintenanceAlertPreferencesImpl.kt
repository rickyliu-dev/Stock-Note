package com.example.stock.core.data.alert

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.stock.core.domain.alert.HedgeAlertZone
import com.example.stock.core.domain.alert.MaintenanceAlertPreferences
import com.example.stock.core.domain.alert.MaintenanceAlertSettings
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** 維持率通知（2026-12-19）：和質押提醒線一樣存在 user_settings DataStore */
@Singleton
class MaintenanceAlertPreferencesImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>
) : MaintenanceAlertPreferences {

    override val settingsFlow: Flow<MaintenanceAlertSettings> = dataStore.data.map {
        MaintenanceAlertSettings(hedgeEnabled = it[HEDGE_ENABLED] ?: false)
    }

    override suspend fun setHedgeEnabled(enabled: Boolean) {
        dataStore.edit {
            it[HEDGE_ENABLED] = enabled
            it.remove(HEDGE_ZONE)
        }
    }

    override suspend fun lastHedgeZone(): HedgeAlertZone? =
        dataStore.data.first()[HEDGE_ZONE]?.let { name -> HedgeAlertZone.entries.firstOrNull { it.name == name } }

    override suspend fun setLastHedgeZone(zone: HedgeAlertZone?) {
        dataStore.edit {
            if (zone == null) it.remove(HEDGE_ZONE) else it[HEDGE_ZONE] = zone.name
        }
    }

    private companion object {
        val HEDGE_ENABLED = booleanPreferencesKey("maintenance_alert_hedge_enabled")
        val HEDGE_ZONE = stringPreferencesKey("maintenance_alert_hedge_last_zone")
    }
}
