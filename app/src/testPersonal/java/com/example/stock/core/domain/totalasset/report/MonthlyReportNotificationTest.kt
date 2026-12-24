package com.example.stock.core.domain.totalasset.report

import com.example.stock.core.domain.totalasset.TotalAssetSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 月報通知（2026-12-19）：每月 1 號以後推上個月一次 */
class MonthlyReportNotificationTest {

    private class FakePreferences(enabled: Boolean = true, last: ReportMonth? = null) : MonthlyReportPreferences {
        val enabled = MutableStateFlow(enabled)
        val last = MutableStateFlow(last)
        override val enabledFlow: Flow<Boolean> = this.enabled
        override suspend fun setEnabled(enabled: Boolean) {
            this.enabled.value = enabled
        }
        override val lastNotifiedMonthFlow: Flow<ReportMonth?> = this.last
        override suspend fun setLastNotifiedMonth(month: ReportMonth) {
            last.value = month
        }
    }

    private class FakeNotifier(var allowed: Boolean = true) : MonthlyReportNotifier {
        val sent = mutableListOf<MonthlyAssetReport>()
        override fun canNotify(): Boolean = allowed
        override fun notify(report: MonthlyAssetReport) {
            sent += report
        }
    }

    private fun report(
        month: ReportMonth,
        netChange: Long = 12_345L,
        netFlow: Long = 0L,
        debtChange: Long = 0L,
        realized: Long = 0L,
        closed: Int = 0,
        takeProfit: Long = 0L,
        takeProfitCount: Int = 0,
        complete: Boolean = true
    ): MonthlyAssetReport {
        val start = TotalAssetSnapshot(month.firstDay, 0, 0, 1_000_000, debt = 100_000)
        val end = TotalAssetSnapshot(month.lastDay, 0, 0, 1_000_000 + netChange + debtChange, debt = 100_000 + debtChange)
        return MonthlyAssetReport(
            month = month,
            start = start,
            end = end,
            startsMidMonth = false,
            isComplete = complete,
            netFlow = netFlow,
            netChangeExcludingFlows = netChange - (netFlow - debtChange),
            includesManual = false,
            optionRealizedPnl = realized,
            optionClosedCount = closed,
            takeProfitAmount = takeProfit,
            takeProfitCount = takeProfitCount
        )
    }

    private val nov = ReportMonth(2026, 11)
    private val dec = ReportMonth(2026, 12)

    @Test
    fun `第一次用不推舊的月份，只記下上個月`() = runTest {
        val prefs = FakePreferences(last = null)
        val notifier = FakeNotifier()

        val result = CheckMonthlyReportNotificationUseCase.check(prefs, notifier, nov) { listOf(report(nov)) }

        assertEquals(MonthlyReportCheckResult.INITIALIZED, result)
        assertEquals(nov, prefs.last.value)
        assertTrue(notifier.sent.isEmpty())
    }

    @Test
    fun `月初推上個月一次，之後再檢查不重推`() = runTest {
        val prefs = FakePreferences(last = nov)
        val notifier = FakeNotifier()
        var loads = 0
        val load: suspend () -> List<MonthlyAssetReport> = {
            loads++
            listOf(report(ReportMonth(2027, 1), complete = false), report(dec), report(nov))
        }

        assertEquals(MonthlyReportCheckResult.NOTIFIED, CheckMonthlyReportNotificationUseCase.check(prefs, notifier, dec, load))
        assertEquals(MonthlyReportCheckResult.UP_TO_DATE, CheckMonthlyReportNotificationUseCase.check(prefs, notifier, dec, load))

        assertEquals(listOf(dec), notifier.sent.map { it.month })
        assertEquals(dec, prefs.last.value)
        // 已經處理過時不讀資料
        assertEquals(1, loads)
    }

    @Test
    fun `好幾個月沒開只推最近一個月`() = runTest {
        val prefs = FakePreferences(last = ReportMonth(2026, 9))
        val notifier = FakeNotifier()

        CheckMonthlyReportNotificationUseCase.check(prefs, notifier, dec) { listOf(report(dec), report(nov)) }

        assertEquals(listOf(dec), notifier.sent.map { it.month })
    }

    @Test
    fun `沒有權限時先不記，允許之後再推`() = runTest {
        val prefs = FakePreferences(last = nov)
        val notifier = FakeNotifier(allowed = false)
        val load: suspend () -> List<MonthlyAssetReport> = { listOf(report(dec)) }

        assertEquals(MonthlyReportCheckResult.NO_PERMISSION, CheckMonthlyReportNotificationUseCase.check(prefs, notifier, dec, load))
        assertEquals(nov, prefs.last.value)

        notifier.allowed = true
        assertEquals(MonthlyReportCheckResult.NOTIFIED, CheckMonthlyReportNotificationUseCase.check(prefs, notifier, dec, load))
    }

    @Test
    fun `上個月沒有紀錄：不推，記成已處理`() = runTest {
        val prefs = FakePreferences(last = nov)
        val notifier = FakeNotifier()

        val result = CheckMonthlyReportNotificationUseCase.check(prefs, notifier, dec) { listOf(report(nov)) }

        assertEquals(MonthlyReportCheckResult.NO_DATA, result)
        assertEquals(dec, prefs.last.value)
        assertTrue(notifier.sent.isEmpty())
    }

    @Test
    fun `關掉時什麼都不做`() = runTest {
        val prefs = FakePreferences(enabled = false, last = nov)
        val notifier = FakeNotifier()

        val result = CheckMonthlyReportNotificationUseCase.check(prefs, notifier, dec) { listOf(report(dec)) }

        assertEquals(MonthlyReportCheckResult.DISABLED, result)
        assertEquals(nov, prefs.last.value)
    }

    @Test
    fun `通知文字`() {
        val full = report(
            dec,
            netChange = 12_345L,
            netFlow = 4_345L,
            debtChange = -5_000L,
            realized = 3_000L,
            closed = 2,
            takeProfit = 20_000L,
            takeProfitCount = 1
        )
        assertEquals("12 月資產月報", MonthlyReportText.title(full))
        // 起點淨值 900,000：+12,345 是 +1.4%
        assertEquals(
            "淨值 +12,345（+1.4%），扣掉出入金 +3,000。負債 −5,000。收租 +3,000、取利 +20,000。",
            MonthlyReportText.body(full)
        )

        // 沒有記出入金，但還了貸款：一樣要顯示扣掉後的數字
        assertEquals(
            "淨值 +5,000（+0.6%），扣掉出入金 0。負債 −5,000。",
            MonthlyReportText.body(report(nov, netChange = 5_000L, debtChange = -5_000L))
        )

        val plain = report(nov, netChange = -5_000L)
        assertEquals("淨值 −5,000（−0.6%）。", MonthlyReportText.body(plain))
        assertEquals("12 月資產月報（到 12/31）", MonthlyReportText.title(report(dec, complete = false)))
    }

    @Test
    fun `金額和百分比格式`() {
        assertEquals("0", MonthlyReportText.signed(0L))
        assertEquals("+1,234,567", MonthlyReportText.signed(1_234_567L))
        assertEquals("−12", MonthlyReportText.signed(-12L))
        assertEquals("0.0%", MonthlyReportText.signedPercent(0.04))
        assertEquals("+2.5%", MonthlyReportText.signedPercent(2.46))
    }
}
