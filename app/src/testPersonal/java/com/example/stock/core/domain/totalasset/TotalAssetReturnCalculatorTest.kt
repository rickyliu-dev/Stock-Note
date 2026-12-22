package com.example.stock.core.domain.totalasset

import com.example.stock.core.domain.hedge.model.FuturesCashTransfer
import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 整體資產「扣掉入出金」（2026-12-18）：轉薪水進來不算上漲，報酬用時間加權 */
class TotalAssetReturnCalculatorTest {

    private fun day(d: Int) = LocalDate(2026, 12, d)

    private fun point(d: Int, total: Long, debt: Long? = null) =
        TotalAssetSnapshot(date = day(d), futuresEquity = 0L, cash = 0L, stockValue = total, debt = debt)

    private fun flow(d: Int, amount: Long) = TotalAssetFlow(day(d), amount, TotalAssetFlowKind.CASH, 1L)

    @Test
    fun `入金不算上漲`() {
        val points = listOf(point(1, 100_000), point(2, 150_000))
        val result = TotalAssetReturnCalculator.adjust(points, listOf(flow(2, 50_000)))

        assertEquals(0L, result.change!!.gain)
        assertEquals(50_000L, result.change!!.flows)
        assertEquals(0.0, result.change!!.percent!!, 1e-9)
        assertEquals(listOf(0.0, 0.0), result.percents)
    }

    @Test
    fun `沒有入出金時和一般漲跌一樣`() {
        val points = listOf(point(1, 100_000), point(2, 110_000), point(3, 99_000))
        val result = TotalAssetReturnCalculator.adjust(points, emptyList())

        assertEquals(-1_000L, result.change!!.gain)
        assertEquals(10.0, result.percents[1], 1e-9)
        assertEquals(-1.0, result.percents[2], 1e-9)
        assertEquals(-1.0, result.change!!.percent!!, 1e-9)
    }

    @Test
    fun `每段連乘，本金變大不會稀釋報酬`() {
        // 第一段 +10%；第二天轉進 110,000（資產翻倍），第二段再 +10%
        val points = listOf(point(1, 100_000), point(2, 110_000), point(3, 242_000))
        val flows = listOf(flow(3, 110_000))
        val result = TotalAssetReturnCalculator.adjust(points, flows)

        // 第二段：賺 242,000 − 110,000 − 110,000 = 22,000，分母 110,000 + 110,000 / 2 = 165,000
        val second = 22_000.0 / 165_000.0
        assertEquals((1.1 * (1 + second) - 1) * 100, result.change!!.percent!!, 1e-9)
        assertEquals(32_000L, result.change!!.gain)
    }

    @Test
    fun `只算兩天之間的入出金，第一天當天的不算`() {
        val points = listOf(point(5, 100_000), point(6, 100_000))
        val flows = listOf(flow(5, 30_000), flow(6, -20_000), flow(7, 999))
        val result = TotalAssetReturnCalculator.adjust(points, flows)

        assertEquals(-20_000L, result.change!!.flows)
        assertEquals(20_000L, result.change!!.gain)
    }

    @Test
    fun `淨值模式：質押借錢放進帳戶不算賺，還款也不算賺`() {
        val points = listOf(
            point(1, 100_000, debt = 0),
            point(2, 150_000, debt = 50_000), // 借 50,000 記成入金
            point(3, 150_000, debt = 40_000)  // 從外面拿 10,000 還款
        )
        val flows = listOf(flow(2, 50_000))
        val result = TotalAssetReturnCalculator.adjust(points, flows, TotalAssetChartValue.NET)

        assertEquals(0L, result.change!!.gain)
        assertEquals(40_000L, result.change!!.debtChange)
        assertEquals(0.0, result.change!!.percent!!, 1e-9)
    }

    @Test
    fun `淨值模式分母是淨值，看自己的錢的報酬`() {
        // 資產 200,000、負債 100,000，賺 10,000：資產模式 5%，淨值模式 10%
        val points = listOf(point(1, 200_000, debt = 100_000), point(2, 210_000, debt = 100_000))
        assertEquals(5.0, TotalAssetReturnCalculator.adjust(points, emptyList()).change!!.percent!!, 1e-9)
        assertEquals(
            10.0,
            TotalAssetReturnCalculator.adjust(points, emptyList(), TotalAssetChartValue.NET).change!!.percent!!,
            1e-9
        )
    }

    @Test
    fun `前一天是 0 又沒有入金的那段算不出來，略過`() {
        val points = listOf(point(1, 0), point(2, 0))
        val result = TotalAssetReturnCalculator.adjust(points, emptyList())
        assertNull(result.change!!.percent)
        assertEquals(listOf(0.0, 0.0), result.percents)
    }

    @Test
    fun `從 0 開始轉錢進來也算得出報酬`() {
        // 第一天沒錢，第二天轉 100,000 進來、當天變 101,000
        val points = listOf(point(1, 0), point(2, 101_000))
        val result = TotalAssetReturnCalculator.adjust(points, listOf(flow(2, 100_000)))
        assertEquals(1_000L, result.change!!.gain)
        assertEquals(2.0, result.change!!.percent!!, 1e-9)
    }

    @Test
    fun `選的帳戶加期貨出入金，沒選的帳戶不算`() {
        val accountFlows = listOf(
            TotalAssetFlow(day(1), 10_000, TotalAssetFlowKind.CASH, 1L),
            TotalAssetFlow(day(1), 20_000, TotalAssetFlowKind.CASH, 2L)
        )
        val transfers = listOf(
            FuturesCashTransfer(
                date = day(2), direction = FuturesCashTransferDirection.DEPOSIT, amount = 5_000,
                cashAccountId = 1L, coreTransactionId = null
            ),
            FuturesCashTransfer(
                date = day(3), direction = FuturesCashTransferDirection.WITHDRAW, amount = 3_000,
                cashAccountId = FuturesCashTransfer.NO_CASH_ACCOUNT, coreTransactionId = null
            )
        )
        val selected = TotalAssetReturnCalculator.selectFlows(accountFlows, transfers, setOf(1L))

        assertEquals(listOf(10_000L, 5_000L, -3_000L), selected.map { it.amount })
        assertEquals(listOf(1L, null, null), selected.map { it.accountId })
    }

    @Test
    fun `碰到手動點的那段不扣入出金，其他段照扣`() {
        val manual = TotalAssetManualEntry(day(1), total = 100_000L, debt = 0L).toSnapshot()
        val points = listOf(manual, point(5, 200_000), point(6, 250_000))
        // 12/3 那筆（例如剛開始用時的調整）落在手動點到第一個自動點之間，不扣；12/6 的入金照扣
        val result = TotalAssetReturnCalculator.adjust(points, listOf(flow(3, 100_000), flow(6, 50_000)))

        assertEquals(100_000L, result.change!!.gain)
        assertEquals(50_000L, result.change!!.flows)
        assertEquals(100.0, result.percents[1], 1e-9)
        assertEquals(100.0, result.percents[2], 1e-9)
    }

    @Test
    fun `淨值模式碰到手動點時看淨值變化，借錢不算賺`() {
        val first = TotalAssetManualEntry(day(1), total = 300_000L, debt = 100_000L).toSnapshot()
        val second = TotalAssetManualEntry(day(10), total = 420_000L, debt = 200_000L).toSnapshot()
        // 質押借 10 萬放進帳戶，另外賺 2 萬：淨值 20 萬 → 22 萬
        val result = TotalAssetReturnCalculator.adjust(listOf(first, second), listOf(flow(5, 999)), TotalAssetChartValue.NET)

        assertEquals(20_000L, result.change!!.gain)
        assertEquals(0L, result.change!!.flows)
        assertEquals(100_000L, result.change!!.debtChange)
        assertEquals(10.0, result.change!!.percent!!, 1e-9)
    }
}
