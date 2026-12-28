package com.example.stock.core.data.hedge

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.example.stock.core.domain.hedge.repository.FuturesDisplayPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** 存在核心的 user_settings DataStore（只是顯示偏好，不進避險資料庫） */
@Singleton
class FuturesDisplayPreferencesImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>
) : FuturesDisplayPreferences {

    override val groupedFlow: Flow<Boolean> = dataStore.data.map { it[GROUPED] ?: false }

    override suspend fun setGrouped(grouped: Boolean) {
        dataStore.edit { it[GROUPED] = grouped }
    }

    /** 選擇權已平倉預設「彙總」（2026-12-18） */
    override val optionClosedGroupedFlow: Flow<Boolean> = dataStore.data.map { it[OPTION_CLOSED_GROUPED] ?: true }

    override suspend fun setOptionClosedGrouped(grouped: Boolean) {
        dataStore.edit { it[OPTION_CLOSED_GROUPED] = grouped }
    }

    override val optionTransferGroupedFlow: Flow<Boolean> = dataStore.data.map { it[OPTION_TRANSFER_GROUPED] ?: true }

    override suspend fun setOptionTransferGrouped(grouped: Boolean) {
        dataStore.edit { it[OPTION_TRANSFER_GROUPED] = grouped }
    }

    override val cashTransferGroupedFlow: Flow<Boolean> = dataStore.data.map { it[CASH_TRANSFER_GROUPED] ?: false }

    override suspend fun setCashTransferGrouped(grouped: Boolean) {
        dataStore.edit { it[CASH_TRANSFER_GROUPED] = grouped }
    }

    private companion object {
        val GROUPED = booleanPreferencesKey("hedge_futures_positions_grouped")
        // 2026-12-18 改預設為彙總時換新 key，舊的「明細」選擇不沿用
        val OPTION_CLOSED_GROUPED = booleanPreferencesKey("hedge_option_closed_grouped_v2")
        val OPTION_TRANSFER_GROUPED = booleanPreferencesKey("hedge_option_transfer_grouped")
        val CASH_TRANSFER_GROUPED = booleanPreferencesKey("hedge_cash_transfer_grouped")
    }
}
