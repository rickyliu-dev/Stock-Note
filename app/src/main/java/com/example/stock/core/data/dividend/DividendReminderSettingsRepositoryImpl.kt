package com.example.stock.core.data.dividend

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.example.stock.core.domain.dividend.model.DividendReminderSettings
import com.example.stock.core.domain.dividend.repository.DividendReminderSettingsRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** 配息提醒的開關存在核心的 user_settings DataStore；沒設定過就是全部打開 */
@Singleton
class DividendReminderSettingsRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>
) : DividendReminderSettingsRepository {

    override val settings: Flow<DividendReminderSettings> = dataStore.data.map { prefs ->
        val defaults = DividendReminderSettings()
        DividendReminderSettings(
            enabled = prefs[ENABLED] ?: defaults.enabled,
            upcoming = prefs[UPCOMING] ?: defaults.upcoming,
            record = prefs[RECORD] ?: defaults.record,
            futures = prefs[FUTURES] ?: defaults.futures
        )
    }

    override suspend fun update(settings: DividendReminderSettings) {
        dataStore.edit { prefs ->
            prefs[ENABLED] = settings.enabled
            prefs[UPCOMING] = settings.upcoming
            prefs[RECORD] = settings.record
            prefs[FUTURES] = settings.futures
        }
    }

    private companion object {
        val ENABLED = booleanPreferencesKey("dividend_reminder_enabled")
        val UPCOMING = booleanPreferencesKey("dividend_reminder_upcoming")
        val RECORD = booleanPreferencesKey("dividend_reminder_record")
        val FUTURES = booleanPreferencesKey("dividend_reminder_futures")
    }
}
