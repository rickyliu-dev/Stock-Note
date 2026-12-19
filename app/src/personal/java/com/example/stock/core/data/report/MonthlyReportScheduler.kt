package com.example.stock.core.data.report

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 排每天一次的月報檢查（2026-12-19）。KEEP：已經排過就不動，所以每次打開 App 都可以呼叫。
 * 不限網路：沒網路時往前推估的點可能少一些，但真實紀錄都在手機上。
 */
@Singleton
class MonthlyReportScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {

    fun ensureScheduled() {
        val request = PeriodicWorkRequestBuilder<MonthlyReportWorker>(1, TimeUnit.DAYS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun cancel() {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }

    private companion object {
        const val WORK_NAME = "monthly_asset_report"
    }
}
