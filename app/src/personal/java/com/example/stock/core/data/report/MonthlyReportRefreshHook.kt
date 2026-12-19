package com.example.stock.core.data.report

import android.util.Log
import com.example.stock.core.domain.QuoteRefreshHook
import com.example.stock.core.domain.totalasset.report.CheckMonthlyReportNotificationUseCase
import com.example.stock.core.domain.totalasset.report.MonthlyReportPreferences
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/**
 * 首頁更新報價後檢查月報（2026-12-19）：月初第一次打開 App 就推上個月的月報，順便確認背景每天的檢查有排上。
 * 上個月已經處理過時很快結束，不讀資料。由 MonthlyReportModule 用 @IntoSet 放進 Set<QuoteRefreshHook>。
 * 和 HedgeQuoteRefreshHook 分開，之後合併其他分支比較不會衝突。
 */
class MonthlyReportRefreshHook @Inject constructor(
    private val scheduler: MonthlyReportScheduler,
    private val preferences: MonthlyReportPreferences,
    private val checkMonthlyReport: CheckMonthlyReportNotificationUseCase
) : QuoteRefreshHook {

    override suspend fun onQuotesRefreshed() {
        try {
            if (preferences.enabledFlow.first()) scheduler.ensureScheduled() else scheduler.cancel()
            checkMonthlyReport()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("MonthlyReportRefreshHook", "月報檢查失敗", e)
        }
    }
}
