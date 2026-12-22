package com.example.stock.core.data.hedge

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.stock.core.domain.totalasset.TotalAssetDisplayPreferences
import com.example.stock.core.domain.totalasset.TotalAssetHistoryFilter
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

    override val netWorthGoalFlow: Flow<Long?> = dataStore.data.map { prefs -> prefs[NET_WORTH_GOAL]?.takeIf { it > 0L } }

    override suspend fun setNetWorthGoal(goal: Long?) {
        dataStore.edit {
            if (goal == null) it.remove(NET_WORTH_GOAL) else it[NET_WORTH_GOAL] = goal
        }
    }

    override val historyFilterFlow: Flow<TotalAssetHistoryFilter> = dataStore.data.map { prefs ->
        TotalAssetHistoryFilter.entries.firstOrNull { it.name == prefs[HISTORY_FILTER] } ?: TotalAssetHistoryFilter.ALL
    }

    override suspend fun setHistoryFilter(filter: TotalAssetHistoryFilter) {
        dataStore.edit { it[HISTORY_FILTER] = filter.name }
    }

    private companion object {
        val HISTORY_FILTER = stringPreferencesKey("total_asset_history_filter")
        val NET_WORTH_GOAL = longPreferencesKey("total_asset_net_worth_goal")
        val FLOW_ADJUSTED = booleanPreferencesKey("total_asset_flow_adjusted")
        val SHOW_MULTI_TREND = booleanPreferencesKey("total_asset_show_multi_account_trend")
    }
}
