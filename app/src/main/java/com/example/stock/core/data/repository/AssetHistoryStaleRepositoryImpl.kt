package com.example.stock.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.stock.core.domain.asset.AssetHistoryStaleRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate

/** 走勢過期日期存在核心的 user_settings DataStore，每個帳戶一個 key（不動資料庫） */
@Singleton
class AssetHistoryStaleRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>
) : AssetHistoryStaleRepository {

    override fun staleFrom(accountId: Long): Flow<LocalDate?> =
        dataStore.data
            .map { prefs -> prefs[key(accountId)]?.let { runCatching { LocalDate.parse(it) }.getOrNull() } }
            .distinctUntilChanged()

    override suspend fun markStale(accountId: Long, from: LocalDate) {
        dataStore.edit { prefs ->
            val current = prefs[key(accountId)]?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            if (current == null || from < current) prefs[key(accountId)] = from.toString()
        }
    }

    override suspend fun clearStale(accountId: Long) {
        dataStore.edit { prefs -> prefs.remove(key(accountId)) }
    }

    private fun key(accountId: Long) = stringPreferencesKey("asset_history_stale_from_$accountId")
}
