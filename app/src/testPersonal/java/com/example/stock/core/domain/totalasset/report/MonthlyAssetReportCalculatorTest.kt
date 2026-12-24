package com.example.stock.core.domain.totalasset.report

import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.model.OptionSpreadType
import com.example.stock.core.domain.totalasset.TotalAssetFlow
import com.example.stock.core.domain.totalasset.TotalAssetFlowKind
import com.example.stock.core.domain.totalasset.TotalAssetManualEntry
import com.example.stock.core.domain.totalasset.TotalAssetReturnCalculator
import com.example.stock.core.domain.totalasset.TotalAssetChartValue
import com.example.stock.core.domain.totalasset.TotalAssetSnapshot
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 每月資產月報（2026-12-19）：起點是上個月最後一筆、終點是這個月最後一筆 */
class MonthlyAssetReportCalculatorTest {

    private fun point(
        date: LocalDate,
        stock: Long,
        cash: Long = 0L,
        futures: Long = 0L,
        debt: Long = 0L
    ) = TotalAssetSnapshot(
        date = date,
        futuresEquity = futures,
        cash = cash,
        stockValue = stock,
        debt = debt
    )

    private fun spread(
        closeDate: LocalDate? = null,
        realizedPnl: Long? = null,
        takeProfitDate: LocalDate? = null,
        takeProfitAmount: Long? = null
    ) = OptionSpread(
        openDate = LocalDate(2026, 11, 1),
        type = OptionSpreadType.CALL,
        sellStrike = 23000,
        buyStrike = 23100,
        sets = 1,
        premiumTimes100 = 1200,
        closeDate = closeDate,
        realizedPnl = realizedPnl,
        takeProfitDate = takeProfitDate,
        takeProfitAmount = takeProfitAmount
    )

    private val today = LocalDate(2026, 12, 19)

    @Test
    fun `一個月的起點用上個月最後一筆，終點用這個月最後一筆`() {
        val points = listOf(
            point(LocalDate(2026, 10, 31), stock = 900_000, debt = 100_000),
            point(LocalDate(2026, 11, 3), stock = 950_000, debt = 100_000),
            point(LocalDate(2026, 11, 28), stock = 1_000_000, cash = 50_000, futures = 30_000, debt = 90_000)
        )

        val nov = MonthlyAssetReportCalculator.build(points, emptyList(), emptyList(), today)
            .single { it.month == ReportMonth(2026, 11) }

        assertEquals(LocalDate(2026, 10, 31), nov.start.date)
        assertEquals(LocalDate(2026, 11, 28), nov.end.date)
        assertFalse(nov.startsMidMonth)
        assertTrue(nov.isComplete)
        // 淨值 800,000 → 990,000
        assertEquals(190_000L, nov.netChange)
        assertEquals(23.75, nov.netChangePercent!!, 1e-9)
        assertEquals(180_000L, nov.assetChange)
        assertEquals(-10_000L, nov.debtChange)
        assertEquals(100_000L, nov.stockChange)
        assertEquals(50_000L, nov.cashChange)
        assertEquals(30_000L, nov.futuresChange)
    }

    @Test
    fun `最早的月份從第一筆紀錄起算，沒有紀錄的月份不出`() {
        val points = listOf(
            point(LocalDate(2026, 9, 10), stock = 500_000),
            point(LocalDate(2026, 9, 30), stock = 520_000),
            // 10 月一筆都沒有
            point(LocalDate(2026, 11, 20), stock = 600_000)
        )

        val reports = MonthlyAssetReportCalculator.build(points, emptyList(), emptyList(), today)

        assertEquals(listOf(ReportMonth(2026, 11), ReportMonth(2026, 9)), reports.map { it.month })
        val sep = reports.last()
        assertTrue(sep.startsMidMonth)
        assertEquals(LocalDate(2026, 9, 10), sep.start.date)
        assertEquals(20_000L, sep.netChange)
        // 11 月的起點是 9/30（上個月沒有，用更早的最後一筆）
        assertEquals(LocalDate(2026, 9, 30), reports.first().start.date)
    }

    @Test
    fun `這個月還沒過完：標成進行中，今天以後的點不算`() {
        val points = listOf(
            point(LocalDate(2026, 11, 30), stock = 1_000_000),
            point(LocalDate(2026, 12, 18), stock = 1_020_000),
            point(LocalDate(2026, 12, 25), stock = 9_999_999)
        )

        val dec = MonthlyAssetReportCalculator.build(points, emptyList(), emptyList(), today).first()

        assertEquals(ReportMonth(2026, 12), dec.month)
        assertFalse(dec.isComplete)
        assertEquals(LocalDate(2026, 12, 18), dec.end.date)
        assertEquals(20_000L, dec.netChange)
    }

    @Test
    fun `出入金只算起點之後到終點（含），扣掉後是真正的賺賠`() {
        val points = listOf(
            point(LocalDate(2026, 11, 30), stock = 1_000_000),
            point(LocalDate(2026, 12, 18), stock = 1_100_000)
        )
        val flows = listOf(
            TotalAssetFlow(LocalDate(2026, 11, 30), 999, TotalAssetFlowKind.CASH, 1L),
            TotalAssetFlow(LocalDate(2026, 12, 5), 50_000, TotalAssetFlowKind.CASH, 1L),
            TotalAssetFlow(LocalDate(2026, 12, 18), 30_000, TotalAssetFlowKind.CASH, 1L),
            TotalAssetFlow(LocalDate(2026, 12, 19), 7_777, TotalAssetFlowKind.CASH, 1L)
        )

        val dec = MonthlyAssetReportCalculator.build(points, flows, emptyList(), today).first()

        assertEquals(80_000L, dec.netFlow)
        assertEquals(20_000L, dec.netChangeExcludingFlows)
        assertEquals(2.0, dec.netChangeExcludingFlowsPercent!!, 1e-9)
    }

    @Test
    fun `從帳戶拿錢還貸款：負債變少不算賺`() {
        // 還 10,000：現金少 10,000、負債少 10,000，股票漲 2,000 才是賺的
        val points = listOf(
            point(LocalDate(2026, 11, 30), stock = 1_000_000, cash = 50_000, debt = 200_000),
            point(LocalDate(2026, 12, 18), stock = 1_002_000, cash = 40_000, debt = 190_000)
        )
        val flows = listOf(TotalAssetFlow(LocalDate(2026, 12, 10), -10_000, TotalAssetFlowKind.CASH, 1L))

        val dec = MonthlyAssetReportCalculator.build(points, flows, emptyList(), today).first()

        assertEquals(2_000L, dec.netChange)
        assertEquals(-10_000L, dec.netFlow)
        assertEquals(-10_000L, dec.debtChange)
        assertEquals(2_000L, dec.netChangeExcludingFlows)
        assertTrue(dec.hasFlowAdjustment)
    }

    @Test
    fun `用沒記在 App 的錢還貸款：淨值變多，扣掉後是 0`() {
        val points = listOf(
            point(LocalDate(2026, 11, 30), stock = 1_000_000, debt = 200_000),
            point(LocalDate(2026, 12, 18), stock = 1_000_000, debt = 190_000)
        )

        val dec = MonthlyAssetReportCalculator.build(points, emptyList(), emptyList(), today).first()

        assertEquals(10_000L, dec.netChange)
        assertEquals(0L, dec.netFlow)
        assertEquals(0L, dec.netChangeExcludingFlows)
        assertTrue(dec.hasFlowAdjustment)
    }

    @Test
    fun `質押借錢放進帳戶：不算虧，和整體資產頁淨值模式同一個數字`() {
        val points = listOf(
            point(LocalDate(2026, 11, 30), stock = 1_000_000, debt = 100_000),
            point(LocalDate(2026, 12, 5), stock = 1_000_000, cash = 200_000, debt = 300_000),
            point(LocalDate(2026, 12, 18), stock = 1_207_000, debt = 300_000)
        )
        val flows = listOf(TotalAssetFlow(LocalDate(2026, 12, 5), 200_000, TotalAssetFlowKind.CASH, 1L))

        val dec = MonthlyAssetReportCalculator.build(points, flows, emptyList(), today).first()
        val page = TotalAssetReturnCalculator.adjust(points, flows, TotalAssetChartValue.NET).change!!

        assertEquals(7_000L, dec.netChangeExcludingFlows)
        assertEquals(page.gain, dec.netChangeExcludingFlows)
        assertEquals(page.flows, dec.netFlow)
        assertFalse(dec.includesManual)
        assertTrue(dec.hasBreakdown)
    }

    @Test
    fun `手動補的紀錄：碰到的那段不扣出入金，沒有股票現金期貨的明細`() {
        val points = listOf(
            TotalAssetManualEntry(LocalDate(2026, 10, 31), total = 900_000, debt = 100_000).toSnapshot(),
            point(LocalDate(2026, 11, 10), stock = 950_000, debt = 100_000),
            point(LocalDate(2026, 11, 28), stock = 1_000_000, debt = 90_000)
        )
        val flows = listOf(
            // 手動那段：不扣
            TotalAssetFlow(LocalDate(2026, 11, 5), 30_000, TotalAssetFlowKind.CASH, 1L),
            // 自動存的那段：扣
            TotalAssetFlow(LocalDate(2026, 11, 20), 20_000, TotalAssetFlowKind.CASH, 1L)
        )

        val nov = MonthlyAssetReportCalculator.build(points, flows, emptyList(), today)
            .single { it.month == ReportMonth(2026, 11) }

        assertEquals(110_000L, nov.netChange)
        assertEquals(20_000L, nov.netFlow)
        // 50,000（手動那段的淨值變化）＋ 60,000 − 20,000 − 還款 10,000
        assertEquals(80_000L, nov.netChangeExcludingFlows)
        assertTrue(nov.includesManual)
        assertFalse(nov.hasBreakdown)
    }

    @Test
    fun `收租算這個月平倉的已實現損益，取利算這個月的取利日`() {
        val points = listOf(
            point(LocalDate(2026, 11, 30), stock = 1_000_000),
            point(LocalDate(2026, 12, 18), stock = 1_000_000)
        )
        val spreads = listOf(
            spread(closeDate = LocalDate(2026, 12, 2), realizedPnl = 3_000),
            spread(closeDate = LocalDate(2026, 12, 9), realizedPnl = -1_200, takeProfitDate = LocalDate(2026, 12, 8), takeProfitAmount = 20_000),
            // 上個月平倉、這個月取利
            spread(closeDate = LocalDate(2026, 11, 25), realizedPnl = 5_000, takeProfitDate = LocalDate(2026, 12, 1), takeProfitAmount = 8_000),
            // 還沒平倉
            spread()
        )

        val dec = MonthlyAssetReportCalculator.build(points, emptyList(), spreads, today).first()

        assertEquals(1_800L, dec.optionRealizedPnl)
        assertEquals(2, dec.optionClosedCount)
        assertEquals(28_000L, dec.takeProfitAmount)
        assertEquals(2, dec.takeProfitCount)
        assertTrue(dec.hasOptionActivity)
    }

    @Test
    fun `起點淨值不是正數時沒有百分比`() {
        val points = listOf(
            point(LocalDate(2026, 11, 30), stock = 100_000, debt = 200_000),
            point(LocalDate(2026, 12, 18), stock = 150_000, debt = 200_000)
        )

        val dec = MonthlyAssetReportCalculator.build(points, emptyList(), emptyList(), today).first()

        assertEquals(50_000L, dec.netChange)
        assertNull(dec.netChangePercent)
    }

    @Test
    fun `沒有任何紀錄時是空清單`() {
        assertTrue(MonthlyAssetReportCalculator.build(emptyList(), emptyList(), emptyList(), today).isEmpty())
    }
}
