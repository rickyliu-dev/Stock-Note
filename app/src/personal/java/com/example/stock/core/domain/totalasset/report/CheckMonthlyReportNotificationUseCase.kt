package com.example.stock.core.domain.totalasset.report

import com.example.stock.core.domain.hedge.repository.HedgeClock
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** 檢查一次的結果（測試和 log 用） */
enum class MonthlyReportCheckResult {
    /** 設定關掉了 */
    DISABLED,

    /** 第一次用：記下上個月當成已處理，不推舊的月份 */
    INITIALIZED,

    /** 上個月已經處理過 */
    UP_TO_DATE,

    /** 沒有通知權限或通知被關掉：先不記，之後打開權限再推 */
    NO_PERMISSION,

    /** 上個月沒有任何紀錄，不推，記成已處理 */
    NO_DATA,

    /** 推了上個月的月報 */
    NOTIFIED
}

/**
 * 每月 1 號以後第一次檢查時，推上個月的月報通知（2026-12-19）。
 * 背景每天檢查一次（MonthlyReportWorker），首頁更新報價後也檢查一次，所以月底沒開 App 的話，下次打開就會推。
 *
 * - 一個月只推一次；好幾個月沒開時只推最近一個月（舊的月份在月報頁看得到）
 * - 第一次用（還沒記過任何月份）不推，從下個月開始
 * - 上個月已經處理過時直接結束，不讀資料，所以一天檢查很多次也不會變慢
 */
class CheckMonthlyReportNotificationUseCase @Inject constructor(
    private val observeReports: ObserveMonthlyAssetReportsUseCase,
    private val preferences: MonthlyReportPreferences,
    private val notifier: MonthlyReportNotifier,
    private val clock: HedgeClock
) {

    suspend operator fun invoke(): MonthlyReportCheckResult =
        check(preferences, notifier, ReportMonth.of(clock.today()).previous()) {
            observeReports().first()
        }

    companion object {
        /** 判斷邏輯（拆出來，測試不用組整套資料來源） */
        suspend fun check(
            preferences: MonthlyReportPreferences,
            notifier: MonthlyReportNotifier,
            previous: ReportMonth,
            loadReports: suspend () -> List<MonthlyAssetReport>
        ): MonthlyReportCheckResult {
            if (!preferences.enabledFlow.first()) return MonthlyReportCheckResult.DISABLED
            val last = preferences.lastNotifiedMonthFlow.first()
            if (last == null) {
                preferences.setLastNotifiedMonth(previous)
                return MonthlyReportCheckResult.INITIALIZED
            }
            if (last >= previous) return MonthlyReportCheckResult.UP_TO_DATE
            if (!notifier.canNotify()) return MonthlyReportCheckResult.NO_PERMISSION
            val report = loadReports().firstOrNull { it.month == previous }
            report?.let { notifier.notify(it) }
            preferences.setLastNotifiedMonth(previous)
            return if (report == null) MonthlyReportCheckResult.NO_DATA else MonthlyReportCheckResult.NOTIFIED
        }
    }
}
