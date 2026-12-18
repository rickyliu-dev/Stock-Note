package com.example.stock.core.data.hedge

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.example.stock.core.domain.totalasset.TotalAssetDisplayPreferences
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** 資產頁的顯示設定（2026-12-18）：和質押提醒線一樣存在 user_settings DataStore */
@Singleton
class TotalAssetDisplayPreferencesImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>
) : TotalAssetDisplayPreferences {

    override val flowAdjustedFlow: Flow<Boolean> = dataStore.data.map { it[FLOW_ADJUSTED] ?: true }

    override suspend fun setFlowAdjusted(enabled: Boolean) {
        dataStore.edit { it[FLOW_ADJUSTED] = enabled }
    }

    override val showMultiAccountTrendFlow: Flow<Boolean> = dataStore.data.map { it[SHOW_MULTI_TREND] ?: true }

    override suspend fun setShowMultiAccountTrend(show: Boolean) {
        dataStore.edit { it[SHOW_MULTI_TREND] = show }
    }

    private companion object {
        val FLOW_ADJUSTED = booleanPreferencesKey("total_asset_flow_adjusted")
        val SHOW_MULTI_TREND = booleanPreferencesKey("total_asset_show_multi_account_trend")
    }
}
