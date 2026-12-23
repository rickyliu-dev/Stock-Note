package com.example.stock.core.data.hedge

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.example.stock.core.domain.debt.PledgeAlertPreferences
import com.example.stock.core.domain.debt.PledgeAlertThresholds
import com.example.stock.core.domain.debt.PledgeRatioMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** 質押維持率提醒線（2026-12-18）和每家公司的維持率算法（2026-12-23）：和主題顏色一樣存在 user_settings DataStore */
@Singleton
class PledgeAlertPreferencesImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>
) : PledgeAlertPreferences {

    override val thresholdsFlow: Flow<PledgeAlertThresholds> = dataStore.data.map {
        PledgeAlertThresholds.fromStored(it[WATCH], it[TOP_UP])
    }

    override suspend fun setThresholds(thresholds: PledgeAlertThresholds) {
        dataStore.edit {
            it[WATCH] = thresholds.watchPercent
            it[TOP_UP] = thresholds.topUpPercent
        }
    }

    override val separateCompaniesFlow: Flow<Set<String>> = dataStore.data.map { it[SEPARATE_COMPANIES].orEmpty() }

    override suspend fun setRatioMode(companyKey: String, mode: PledgeRatioMode) {
        dataStore.edit {
            val current = it[SEPARATE_COMPANIES].orEmpty()
            it[SEPARATE_COMPANIES] = when (mode) {
                PledgeRatioMode.SEPARATE -> current + companyKey
                PledgeRatioMode.COMBINED -> current - companyKey
            }
        }
    }

    private companion object {
        val WATCH = intPreferencesKey("pledge_alert_watch_percent")
        val TOP_UP = intPreferencesKey("pledge_alert_top_up_percent")
        val SEPARATE_COMPANIES = stringSetPreferencesKey("pledge_ratio_separate_companies")
    }
}
