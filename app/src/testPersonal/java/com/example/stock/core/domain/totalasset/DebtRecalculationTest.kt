package com.example.stock.core.domain.totalasset

import com.example.stock.core.domain.debt.BalanceCorrection
import com.example.stock.core.domain.debt.DebtRecord
import com.example.stock.core.domain.debt.DebtType
import com.example.stock.core.domain.debt.PrincipalChange
import com.example.stock.core.domain.totalasset.report.MonthlyAssetReport
import com.example.stock.core.domain.totalasset.report.MonthlyAssetReportCalculator
import com.example.stock.core.domain.totalasset.report.ReportMonth
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 過去紀錄的「重算負債」（2026-12-24 Ricky：負債 12/24 才加完，12/18 起存的負債太少） */
class DebtRecalculationTest {

    private fun day(d: Int, month: Int = 12) = LocalDate(2026, month, d)
    private val today = day(24)

    private fun auto(d: Int, debt: Long?, stock: Long = 1_970_000L) = TotalAssetSnapshot(
        date = day(d), futuresEquity = 10_000L, cash = 20_000L, stockValue = stock, debt = debt
    )

    private fun pledge(principal: Long, start: LocalDate, name: String = "質押") =
        DebtRecord(type = DebtType.PLEDGE, name = name, principal = principal, annualRatePpm = 0L, startDate = start)

    /** 沒約定怎麼還的借款，剩餘就是本金 */
    private fun loan(principal: Long, start: LocalDate, name: String = "貸款") =
        DebtRecord(type = DebtType.LOAN, name = name, principal = principal, annualRatePpm = 0L, startDate = start)

    private val allDebts = listOf(pledge(300_000L, day(1, 6)), loan(500_000L, day(1, 1)))

    /** 12/18 一筆都沒加、12/20 加了質押、12/24 才全部加完 */
    private val recorded = listOf(auto(18, 0L), auto(20, 300_000L), auto(24, 800_000L))

    private fun plan(
        snapshots: List<TotalAssetSnapshot> = recorded,
        records: List<DebtRecord> = allDebts,
        from: LocalDate = day(18)
    ) = DebtRecalculation.plan(snapshots, records, from, today)

    /** 和資料庫一樣：只換負債，現在存的不是 before 就不動 */
    private fun List<TotalAssetSnapshot>.apply(days: List<DebtRecalculationDay>) = map { snapshot ->
        val change = days.firstOrNull { it.date == snapshot.date && it.before == snapshot.debt }
        if (change == null) snapshot else snapshot.copy(debt = change.after)
    }

    @Test
    fun `列出前後的負債和淨值，今天不列`() {
        val days = plan()
        assertEquals(
            listOf(
                DebtRecalculationDay(day(18), total = 2_000_000L, before = 0L, after = 800_000L),
                DebtRecalculationDay(day(20), total = 2_000_000L, before = 300_000L, after = 800_000L)
            ),
            days
        )
        assertEquals(2_000_000L, days.first().netBefore)
        assertEquals(1_200_000L, days.first().netAfter)
    }

    @Test
    fun `只算選的那天以後`() {
        assertEquals(listOf(day(20)), plan(from = day(19)).map { it.date })
        assertTrue(plan(from = today).isEmpty())
    }

    @Test
    fun `已經對的日子和沒存負債的舊紀錄不列，存過再算一次就沒有要改的`() {
        assertEquals(listOf(day(20)), plan(listOf(auto(18, 800_000L), auto(19, null), auto(20, 1L))).map { it.date })
        assertTrue(plan(recorded.apply(plan())).isEmpty())
    }

    @Test
    fun `那天之後才借的算 0，而且會列出來提醒`() {
        val records = listOf(pledge(300_000L, day(20), "後來借的"), loan(500_000L, day(24), "日期沒改"), loan(100_000L, day(1)))
        assertEquals(listOf(100_000L, 400_000L), plan(records = records, snapshots = listOf(auto(18, 0L), auto(20, 0L))).map { it.after })
        val collateralOnly = pledge(0L, day(22), "只補擔保品")
        assertEquals(
            listOf("後來借的", "日期沒改"),
            DebtRecalculation.startingAfter(records + collateralOnly, from = day(18), today = today).map { it.name }
        )
        assertEquals(
            listOf("日期沒改"),
            DebtRecalculation.startingAfter(records, from = day(20), today = today).map { it.name }
        )
    }

    @Test
    fun `質押用那天的借款加未付利息：利息從繳的那天重新累計，還款前用原本的金額`() {
        // 365,000 元、3.65%：每天利息 36.5 元；12/15 繳清利息，12/20 還 100,000
        val record = pledge(265_000L, day(1, 6)).copy(
            annualRatePpm = 36_500L,
            balanceCorrections = listOf(BalanceCorrection(day(15), 0L)),
            principalChanges = listOf(PrincipalChange(day(20), before = 365_000L))
        )
        val days = plan(listOf(auto(18, 0L), auto(20, 0L), auto(22, 0L)), listOf(record))
        assertEquals(listOf(365_110L, 265_183L, 265_236L), days.map { it.after })
    }

    @Test
    fun `負債紀錄刪掉後重算變 0`() {
        assertEquals(listOf(0L), plan(records = emptyList(), from = day(19)).map { it.after })
    }

    @Test
    fun `預設從第一筆自動紀錄開始，只有今天或沒有紀錄時不能重算`() {
        assertEquals(day(18), DebtRecalculation.defaultStart(recorded.map { it.date }, today))
        assertNull(DebtRecalculation.defaultStart(listOf(today), today))
        assertNull(DebtRecalculation.defaultStart(emptyList(), today))
        assertTrue(plan(emptyList()).isEmpty())
    }

    @Test
    fun `資產金額和手動紀錄都不變`() {
        val manual = listOf(TotalAssetManualEntry(day(20), total = 999L, debt = 1L), TotalAssetManualEntry(day(28, 11), 888L, 2L))
        val before = TotalAssetHistory.merge(recorded, manual)
        val after = TotalAssetHistory.merge(recorded.apply(plan()), manual)
        assertEquals(before.map { it.copy(debt = null) }, after.map { it.copy(debt = null) })
        assertEquals(before.filter { it.manual }, after.filter { it.manual })
        assertTrue(plan(before).none { it.date == day(20) })
    }

    private val november = TotalAssetManualEntry(day(28, 11), total = 2_000_000L, debt = 800_000L)

    private fun merged(fixed: Boolean) =
        TotalAssetHistory.merge(if (fixed) recorded.apply(plan()) else recorded, listOf(november))

    @Test
    fun `淨值走勢不再衝高又掉下來，扣不扣出入金都一樣`() {
        fun adjusted(points: List<TotalAssetSnapshot>) =
            TotalAssetReturnCalculator.adjust(points, emptyList(), TotalAssetChartValue.NET)

        val wrong = adjusted(merged(fixed = false))
        assertNotEquals(0L, wrong.change!!.gain)

        val points = merged(fixed = true)
        assertEquals(listOf(1_200_000L, 1_200_000L, 1_200_000L, 1_200_000L), points.map { it.net })
        val right = adjusted(points)
        assertEquals(0L, right.change!!.gain)
        assertEquals(0L, right.change!!.debtChange)
        assertEquals(listOf(0.0, 0.0, 0.0, 0.0), right.percents)
        assertEquals(listOf(0.0, 0.0, 0.0, 0.0), TotalAssetChartCalculator.percentSeries(points, TotalAssetChartValue.NET))
    }

    @Test
    fun `月報和淨值目標用重算後的負債`() {
        fun december(points: List<TotalAssetSnapshot>): MonthlyAssetReport =
            MonthlyAssetReportCalculator.build(points, emptyList(), emptyList(), today).first { it.month == ReportMonth(2026, 12) }

        // 最後一筆自動紀錄是 12/20：重算前月報的負債是舊的
        val untilYesterday = recorded.filter { it.date < today }
        val wrong = december(TotalAssetHistory.merge(untilYesterday, listOf(november)))
        val right = december(TotalAssetHistory.merge(untilYesterday.apply(plan()), listOf(november)))
        assertNotEquals(0L, wrong.netChange)
        assertEquals(0L, right.netChange)

        val september = TotalAssetManualEntry(day(1, 9), total = 2_000_000L, debt = 800_000L)
        fun pace(points: List<TotalAssetSnapshot>) = NetWorthGoalCalculator
            .progress(10_000_000L, TotalAssetHistory.merge(points, listOf(september)))!!.pace!!.monthlyGain
        assertNotEquals(0L, pace(untilYesterday))
        assertEquals(0L, pace(untilYesterday.apply(plan())))
    }
}
