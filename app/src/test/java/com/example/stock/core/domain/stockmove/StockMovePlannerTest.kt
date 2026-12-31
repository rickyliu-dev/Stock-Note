package com.example.stock.core.domain.stockmove

import com.example.stock.core.domain.HoldingDaysCalculator
import com.example.stock.core.domain.model.CostBasisMethod
import com.example.stock.core.domain.model.TransactionType
import com.example.stock.core.domain.stockmove.StockMoveTestLedger.Companion.NEW
import com.example.stock.core.domain.stockmove.StockMoveTestLedger.Companion.OLD
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 股票換帳戶，兩邊每一天的現金都不變（2026-12-30）；代號、金額都是編的 */
class StockMovePlannerTest {

    private val ledger = StockMoveTestLedger()
    private val today = LocalDate(2026, 12, 30)
    private fun day(month: Int, day: Int) = LocalDate(2026, month, day)

    /** 舊帳戶：入金 100,000，買兩檔、領股息、賣一部分；新帳戶：入金 50,000，本來就有一檔一樣的 */
    private fun setUpLedger() {
        ledger.add(OLD, TransactionType.DEPOSIT, day(1, 5), total = 100_000.0)
        ledger.buy(OLD, "1111", day(2, 3), price = 100.0, shares = 200, fee = 28.0)
        ledger.buy(OLD, "2222", day(3, 4), price = 50.0, shares = 300, fee = 21.0)
        ledger.add(OLD, TransactionType.DIVIDEND, day(7, 1), total = 390.0, symbol = "1111")
        ledger.sell(OLD, "1111", day(8, 6), price = 120.0, shares = 50)
        ledger.buy(OLD, "1111", day(10, 7), price = 110.0, shares = 100, fee = 16.0)
        ledger.add(NEW, TransactionType.DEPOSIT, day(5, 4), total = 50_000.0)
        ledger.buy(NEW, "1111", day(6, 5), price = 90.0, shares = 100, fee = 13.0)
        ledger.setPrice("1111", 130.0)
        ledger.setPrice("2222", 40.0)
    }

    private val checkDays = (1..12).flatMap { month -> (1..28).map { LocalDate(2026, month, it) } }

    private fun cashByDay(method: CostBasisMethod = CostBasisMethod.AVERAGE_COST) =
        listOf(OLD, NEW).map { account -> checkDays.map { ledger.cash(account, it, method) } }

    private fun assertSameCash(expected: List<List<Double>>, actual: List<List<Double>>) =
        expected.zip(actual).forEach { (before, after) ->
            before.zip(after).forEachIndexed { i, (a, b) -> assertEquals("${checkDays[i]}", a, b, 0.01) }
        }

    @Test
    fun `移走一檔 兩邊每一天的現金都不變 成本和持有天數跟著走`() = runTest {
        setUpLedger()
        val before = cashByDay()
        val positionBefore = ledger.inventory(ledger.of(OLD), ledger.quotes).positions.getValue("2222")

        ledger.move(OLD, NEW, today) { it.symbol == "2222" }

        assertSameCash(before, cashByDay())
        val moved = ledger.inventory(ledger.of(NEW), ledger.quotes).positions.getValue("2222")
        assertEquals(positionBefore.shares, moved.shares, 0.0)
        assertEquals(positionBefore.totalCost, moved.totalCost, 0.0)
        assertEquals(301, HoldingDaysCalculator.holdingDays(ledger.of(NEW).filter { it.symbol == "2222" }, today))
        assertTrue(ledger.of(OLD).none { it.symbol == "2222" })
    }

    @Test
    fun `成交金額有小數的買進 補的出金入金也是整數`() = runTest {
        ledger.add(OLD, TransactionType.DEPOSIT, day(1, 5), total = 10_000.0)
        ledger.add(OLD, TransactionType.BUY, day(2, 3), total = 2_980.0, symbol = "1111", price = 7.8, shares = 382, fee = 1.0)

        ledger.move(OLD, NEW, today) { it.symbol == "1111" }

        assertEquals(7_020.0, ledger.cash(OLD, today, CostBasisMethod.AVERAGE_COST), 0.0)
        assertEquals(0.0, ledger.cash(NEW, today, CostBasisMethod.AVERAGE_COST), 0.0)
        assertEquals(2_980.0, ledger.of(NEW).last().total, 0.0)
    }

    @Test
    fun `買進那天來源補出金 目標補入金 備註看得懂`() = runTest {
        setUpLedger()
        ledger.move(OLD, NEW, today) { it.symbol == "2222" }

        val out = ledger.of(OLD).last()
        assertEquals(TransactionType.WITHDRAW, out.type)
        assertEquals(day(3, 4), out.date)
        assertEquals(15_021.0, out.total, 0.0)
        assertEquals("CASH", out.symbol)
        assertEquals("換帳戶：2222 股票2222 移到「新帳戶」，現金不變", out.note)

        val incoming = ledger.of(NEW).last()
        assertEquals(TransactionType.DEPOSIT, incoming.type)
        assertEquals(day(3, 4), incoming.date)
        assertEquals(15_021.0, incoming.total, 0.0)
        assertEquals("換帳戶：2222 股票2222 從「舊帳戶」移來，現金不變", incoming.note)
    }

    @Test
    fun `一次移兩檔 其中一檔有股息和賣出 目標本來也有`() = runTest {
        setUpLedger()
        val before = cashByDay()

        val (plan, record) = ledger.move(OLD, NEW, today) { it.symbol != "CASH" }

        assertSameCash(before, cashByDay())
        // 1111 四天有現金流、2222 一天，兩邊各補一次
        assertEquals(5, plan.addedToSource)
        assertEquals(5, plan.addedToTarget)
        assertEquals(10, record.items.flatMap { it.cashEntryIds }.distinct().size)
        // 1111 剩 250 股 × 130；目標本來就有的 100 股不算在移入的市值
        assertEquals(32_500.0, plan.stocks.first { it.symbol == "1111" }.valueOut, 0.01)
        assertEquals(32_500.0, plan.stocks.first { it.symbol == "1111" }.valueIn, 0.01)
    }

    @Test
    fun `移過去再移回來 現金紀錄抵掉 兩個帳戶和原來一模一樣`() = runTest {
        setUpLedger()
        val oldBefore = ledger.of(OLD)
        val newBefore = ledger.of(NEW)

        ledger.move(OLD, NEW, today) { it.symbol == "1111" }
        // 移回來時新帳戶自己那筆不要動
        val ids = oldBefore.map { it.id }.toSet()
        val (plan, _) = ledger.move(NEW, OLD, today) { it.id in ids }

        assertEquals(oldBefore, ledger.of(OLD))
        assertEquals(newBefore, ledger.of(NEW))
        assertEquals(0, plan.addedToSource + plan.addedToTarget)
        assertEquals(8, plan.offsetEntries)
    }

    @Test
    fun `連兩檔一起移走 只移一檔回來 另一檔補的不動`() = runTest {
        setUpLedger()
        val before = cashByDay()
        val own = ledger.of(OLD).map { it.id }.toSet()

        ledger.move(OLD, NEW, today) { it.symbol != "CASH" }
        ledger.move(NEW, OLD, today) { it.symbol == "1111" && it.id in own }

        assertSameCash(before, cashByDay())
        assertEquals(1, ledger.of(OLD).count { it.note.startsWith("換帳戶") })
        assertEquals(1, ledger.of(NEW).count { it.note.startsWith("換帳戶") })
    }

    @Test
    fun `買進和調整的先後不管怎麼排 每一天都不變`() = runTest {
        setUpLedger()
        // 10/7 買進之後同一天調整；11/2 調整之後同一天又買
        ledger.add(OLD, TransactionType.ADJUSTMENT, day(10, 7), total = 60_000.0)
        ledger.add(OLD, TransactionType.ADJUSTMENT, day(11, 2), total = 58_000.0)
        ledger.buy(OLD, "1111", day(11, 2), price = 115.0, shares = 10, fee = 1.0)
        ledger.add(NEW, TransactionType.ADJUSTMENT, day(9, 1), total = 40_000.0)
        val before = cashByDay()

        ledger.move(OLD, NEW, today) { it.symbol == "1111" }

        assertSameCash(before, cashByDay())
        assertEquals(56_849.0, ledger.cash(OLD), 0.01)
        assertEquals(40_000.0, ledger.cash(NEW), 0.01)
        // 來源 10/7 的買進已經被同一天的調整蓋掉，不用補
        assertTrue(ledger.of(OLD).none { it.date == day(10, 7) && it.note.startsWith("換帳戶") })
    }

    @Test
    fun `只移買進 留下的賣出沒有股票可賣 現金還是不變`() = runTest {
        setUpLedger()
        val firstBuy = ledger.of(OLD).first { it.symbol == "1111" }.id
        CostBasisMethod.entries.forEach { method ->
            val before = cashByDay(method)
            ledger.move(OLD, NEW, today, method) { it.id == firstBuy }
            assertSameCash(before, cashByDay(method))
            ledger.move(NEW, OLD, today, method) { it.id == firstBuy }
            assertSameCash(before, cashByDay(method))
        }
    }

    @Test
    fun `沒開現金管理的帳戶不補`() = runTest {
        setUpLedger()
        ledger.setAccount(ledger.account(NEW).copy(isCashManagementEnabled = false))
        val before = ledger.cash(OLD)

        val (plan, _) = ledger.move(OLD, NEW, today) { it.symbol == "2222" }

        assertEquals(before, ledger.cash(OLD), 0.01)
        assertEquals(1, plan.addedToSource)
        assertEquals(0, plan.addedToTarget)
        assertTrue(ledger.of(NEW).none { it.note.startsWith("換帳戶") })
    }

    @Test
    fun `自己選了入金一起移 那筆錢照樣跟著過去`() = runTest {
        setUpLedger()

        val (plan, _) = ledger.move(OLD, NEW, today) { it.type == TransactionType.DEPOSIT || it.symbol == "2222" }

        assertEquals(1, plan.cashRecordCount)
        // 舊帳戶少 100,000、新帳戶多 100,000，2222 的買進不影響
        assertEquals(100_000.0, ledger.cash(NEW) - (50_000.0 - 9_013.0), 0.01)
    }

    @Test
    fun `已經賣光的股票移走 市值是 0`() = runTest {
        ledger.add(OLD, TransactionType.DEPOSIT, day(1, 5), total = 10_000.0)
        ledger.buy(OLD, "3333", day(2, 2), price = 10.0, shares = 100)
        ledger.sell(OLD, "3333", day(3, 2), price = 12.0, shares = 100)
        val before = ledger.cash(OLD)

        val (plan, _) = ledger.move(OLD, NEW, today) { it.symbol == "3333" }

        assertEquals(before, ledger.cash(OLD), 0.01)
        assertEquals(0.0, ledger.cash(NEW), 0.01)
        assertEquals(0.0, plan.stocks.single().valueOut, 0.0)
    }

    @Test
    fun `重算走勢 舊帳戶像沒買過 新帳戶像一直都有 過去的現金都不變`() = runTest {
        setUpLedger()
        val date = day(9, 15)
        val oldBefore = ledger.snapshot(OLD, date)
        val newBefore = ledger.snapshot(NEW, date)

        ledger.move(OLD, NEW, today) { it.symbol == "2222" }

        val oldAfter = ledger.snapshot(OLD, date)
        val newAfter = ledger.snapshot(NEW, date)
        assertEquals(oldBefore.cashBalance, oldAfter.cashBalance, 0.01)
        assertEquals(newBefore.cashBalance, newAfter.cashBalance, 0.01)
        // 300 股 × 40 = 12,000 從舊帳戶換到新帳戶
        assertEquals(-12_000.0, oldAfter.totalAssets - oldBefore.totalAssets, 0.01)
        assertEquals(12_000.0, newAfter.totalAssets - newBefore.totalAssets, 0.01)
        // 投入本金跟著成本 15,021 走，累積損益只差這一檔的 −3,021
        assertEquals(-15_021.0, oldAfter.investedCapital - oldBefore.investedCapital, 0.01)
        assertEquals(15_021.0, newAfter.investedCapital - newBefore.investedCapital, 0.01)
    }
}
