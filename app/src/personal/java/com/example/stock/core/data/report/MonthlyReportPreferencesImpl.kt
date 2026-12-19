package com.example.stock.core.data.report

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.stock.core.domain.totalasset.report.MonthlyReportPreferences
import com.example.stock.core.domain.totalasset.report.ReportMonth
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** 月報通知的設定（2026-12-19）：和資產頁的顯示設定一樣存在 user_settings DataStore */
@Singleton
class MonthlyReportPreferencesImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>
) : MonthlyReportPreferences {

    override val enabledFlow: Flow<Boolean> = dataStore.data.map { it[ENABLED] ?: true }

    override suspend fun setEnabled(enabled: Boolean) {
        dataStore.edit { it[ENABLED] = enabled }
    }

    override val lastNotifiedMonthFlow: Flow<ReportMonth?> =
        dataStore.data.map { ReportMonth.parse(it[LAST_NOTIFIED]) }

    override suspend fun setLastNotifiedMonth(month: ReportMonth) {
        dataStore.edit { it[LAST_NOTIFIED] = month.toString() }
    }

    private companion object {
        val ENABLED = booleanPreferencesKey("monthly_report_notify_enabled")
        val LAST_NOTIFIED = stringPreferencesKey("monthly_report_last_notified_month")
    }
}
