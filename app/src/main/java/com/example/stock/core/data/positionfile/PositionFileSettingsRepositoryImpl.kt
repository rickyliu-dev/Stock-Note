package com.example.stock.core.data.positionfile

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import com.example.stock.core.domain.positionfile.PositionFileSettings
import com.example.stock.core.domain.positionfile.PositionFileSettingsRepository
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** 部位檔的設定存在核心的 DataStore（沒有資料庫變更）；沒設定過就是不上傳 */
@Singleton
class PositionFileSettingsRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>
) : PositionFileSettingsRepository {

    override val settings: Flow<PositionFileSettings> = dataStore.data
        .map { prefs ->
            PositionFileSettings(
                accountId = prefs[ACCOUNT_ID],
                remoteFileMayExist = prefs[REMOTE_FILE_MAY_EXIST] ?: false,
                updatedAt = prefs[UPDATED_AT]?.let(Instant::ofEpochMilli)
            )
        }
        .distinctUntilChanged()

    override suspend fun selectAccount(accountId: Long?) {
        dataStore.edit { prefs ->
            if (prefs[ACCOUNT_ID] == accountId) return@edit
            if (accountId == null) prefs.remove(ACCOUNT_ID) else prefs[ACCOUNT_ID] = accountId
            prefs.remove(UPDATED_AT)
        }
    }

    override suspend fun clearDeletedAccount(accountId: Long) {
        dataStore.edit { prefs ->
            if (prefs[ACCOUNT_ID] == accountId) {
                prefs.remove(ACCOUNT_ID)
                prefs.remove(UPDATED_AT)
            }
        }
    }

    override suspend fun markRemoteFileMayExist() {
        dataStore.edit { prefs -> prefs[REMOTE_FILE_MAY_EXIST] = true }
    }

    override suspend fun markUpdated(accountId: Long, at: Instant) {
        dataStore.edit { prefs ->
            if (prefs[ACCOUNT_ID] == accountId) prefs[UPDATED_AT] = at.toEpochMilli()
        }
    }

    override suspend fun markRemoteFileRemoved() {
        dataStore.edit { prefs -> prefs.remove(REMOTE_FILE_MAY_EXIST) }
    }

    private companion object {
        val ACCOUNT_ID = longPreferencesKey("position_file_account_id")
        val REMOTE_FILE_MAY_EXIST = booleanPreferencesKey("position_file_remote_may_exist")
        val UPDATED_AT = longPreferencesKey("position_file_updated_at")
    }
}
