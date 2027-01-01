package com.example.stock.core.data.stockmove

import com.example.stock.core.data.hedge.CoreTotalAssetFlowMapper
import com.example.stock.core.data.swing.CoreSwingAccountOpening
import com.example.stock.core.data.swing.CoreSwingCashFlows
import com.example.stock.core.data.swing.SwingStockMoveHook
import com.example.stock.core.domain.model.CostBasisMethod
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import com.example.stock.core.domain.repository.SettingsRepository
import com.example.stock.core.domain.stockmove.StockMoveLog
import com.example.stock.core.domain.stockmove.StockMoveLogRepository
import com.example.stock.core.domain.stockmove.StockMoveNotice
import com.example.stock.core.domain.stockmove.StockMoveTestLedger
import com.example.stock.core.domain.stockmove.StockMoveTestLedger.Companion.NEW
import com.example.stock.core.domain.stockmove.StockMoveTestLedger.Companion.OLD
import com.example.stock.core.domain.swing.calc.SwingDueCalculator
import com.example.stock.core.domain.swing.calc.SwingNewCapitalCalculator
import com.example.stock.core.domain.swing.fake.FakeSwingAccountSource
import com.example.stock.core.domain.swing.fake.FakeSwingClock
import com.example.stock.core.domain.swing.fake.FakeSwingRepository
import com.example.stock.core.domain.swing.fake.SwingTestData
import com.example.stock.core.domain.swing.model.SwingAccountOpening
import com.example.stock.core.domain.swing.model.SwingAccountValues
import com.example.stock.core.domain.swing.model.SwingQuarter
import com.example.stock.core.domain.swing.model.SwingSellCost
import com.example.stock.core.domain.swing.model.SwingSettings
import com.example.stock.core.domain.swing.usecase.PrepareSwingSettlementUseCase
import com.example.stock.core.domain.totalasset.TotalAssetFlowKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/**
 * 換帳戶以後的波段季結算和整體資產（2026-12-30），數字都是編的：
 * 舊帳戶 2026/1/5 入金 100,000，10/7 買 1111 花 10,000，移動時市值 13,000。
 * 季結算都用預扣賣出成本後的金額（2027-01-01）：13,000 − 手續費 20（最低）− 證交稅 39 ＝ 12,941。
 */
class StockMoveSwingTest {

    private val ledger = StockMoveTestLedger()
    private val logs = object : StockMoveLogRepository {
        val all = MutableStateFlow<List<StockMoveLog>>(emptyList())
        override fun observeAll(): Flow<List<StockMoveLog>> = all
        override suspend fun add(logs: List<StockMoveLog>) {
            all.value += logs.mapIndexed { i, log -> log.copy(id = all.value.size + i + 1L) }
        }
    }
    private val hook = StockMoveLogHook(logs)
    private val q3 = SwingQuarter(2026, 3)
    private val q4 = SwingQuarter(2026, 4)
    private val q1 = SwingQuarter(2027, 1)

    private suspend fun move(from: Long, to: Long, date: LocalDate, select: (TransactionItem) -> Boolean) =
        hook.onMoved(ledger.move(from, to, date, select = select).second)

    private fun net(symbol: String, value: Double) =
        ledger.inventory.netSellValue(symbol, value, SettingsRepository.TwSettings())

    private fun cashFlows(accountId: Long) = CoreSwingCashFlows.of(accountId, ledger.of(accountId), logs.all.value, ::net)

    private fun newCapital(accountId: Long, quarter: SwingQuarter) =
        SwingNewCapitalCalculator.newCapital(cashFlows(accountId), emptySet(), quarter)

    private fun opening(accountId: Long): SwingAccountOpening? = CoreSwingAccountOpening.of(
        ledger.account(accountId).initialBalance, ledger.of(accountId), logs.all.value, accountId
    ) { ledger.inventory.calculateBase(it) }

    /** 季結算看的資產：現金＋預扣後的庫存 */
    private fun assets(accountId: Long): Double =
        ledger.cash(accountId) + ledger.inventory(ledger.of(accountId), ledger.quotes).positions.values.sumOf { net(it.symbol, it.marketValue) }

    private fun flows(accountId: Long, moves: List<StockMoveLog> = logs.all.value) = CoreTotalAssetFlowMapper.flows(
        accountId, ledger.account(accountId).isCashManagementEnabled, ledger.account(accountId).initialBalance, ledger.of(accountId), moves
    ) { ledger.inventory.calculateBase(it) }

    @Before
    fun setUp() {
        ledger.add(OLD, TransactionType.DEPOSIT, LocalDate(2026, 1, 5), total = 100_000.0)
        ledger.buy(OLD, "1111", LocalDate(2026, 10, 7), price = 100.0, shares = 100)
        ledger.setPrice("1111", 130.0)
    }

    @Test
    fun `移走的股票照市值算移出 不變成虧損 之前的季不變`() = runTest {
        val before = assets(OLD)
        assertEquals(102_941.0, before, 0.0)

        move(OLD, NEW, LocalDate(2027, 1, 4)) { it.symbol == "1111" }

        // 10/7 補的那筆出金不算進第四季
        assertEquals(0L, newCapital(OLD, q4))
        assertEquals(-12_941L, newCapital(OLD, q1))
        // 2027 Q1：期末 90,000 − 起點 102,941 − C(−12,941) = 0，沒賺沒賠；賣出成本不會因為移動又加回來
        assertEquals(0.0, assets(OLD) - before - newCapital(OLD, q1), 0.0)
        assertEquals(0L, newCapital(NEW, q4))
        assertEquals(12_941L, newCapital(NEW, q1))
        assertEquals(0.0, assets(NEW) - newCapital(NEW, q1), 0.0)
    }

    @Test
    fun `1月1日開的新帳戶 入金加移進來的股票 從 2027 Q1 開始 不賺不賠`() = runTest {
        val newYear = LocalDate(2027, 1, 1)
        ledger.add(NEW, TransactionType.DEPOSIT, newYear, total = 87_000.0)
        move(OLD, NEW, newYear) { it.symbol == "1111" }

        // 股票的買進日期還是 2026/10/7，但帳戶從 1/1 算起
        assertEquals(LocalDate(2026, 10, 7), ledger.of(NEW).minOf { it.date })
        assertEquals(SwingAccountOpening(newYear, 0L), opening(NEW))
        assertEquals(99_941L, opening(NEW)!!.capital + newCapital(NEW, q1))
        assertEquals(99_941.0, assets(NEW), 0.0)
    }

    @Test
    fun `舊帳戶結算到 2026 Q4 後換新帳戶 第一次問 2027 Q1 只有移進來以後賺的才算獲利`() = runTest {
        val newYear = LocalDate(2027, 1, 1)
        ledger.add(NEW, TransactionType.DEPOSIT, newYear, total = 87_000.0)
        move(OLD, NEW, newYear) { it.symbol == "1111" }
        ledger.setPrice("1111", 140.0)

        val repository = FakeSwingRepository()
        repository.settings.value = SwingSettings(swingAccountId = NEW)
        repository.settlements.value = listOf(SwingTestData.q3Settlement.copy(accountId = OLD, quarter = q4))
        val source = FakeSwingAccountSource()
        source.openings.value = mapOf(NEW to opening(NEW)!!)
        source.cashFlows.value = mapOf(NEW to cashFlows(NEW))
        // 14,000 − 手續費 20 − 證交稅 42
        source.snapshots = mapOf(
            NEW to listOf(SwingAccountValues(LocalDate(2027, 3, 31), cash = 87_000L, holdings = 14_000L, sellCost = SwingSellCost(62L)))
        )
        val clock = FakeSwingClock(LocalDate(2027, 4, 1))

        assertEquals(listOf(q1), SwingDueCalculator.dueQuarters(NEW, repository.settlements.value, opening(NEW), clock.date))
        val draft = PrepareSwingSettlementUseCase(repository, source, clock)(q1)
        assertEquals(0L, draft.input.startBase)
        assertEquals(99_941L, draft.input.newCapital)
        assertEquals(12_941L, draft.movedStocks)
        // 移進來時 12,941、季末 13,938，只賺 997；之前在舊帳戶賺的 3,000 不算，賣出成本也不會重複扣
        assertEquals(997L, draft.result.excessProfit)
    }

    @Test
    fun `確認視窗 上一季還沒結算會提醒 不牽涉波段帳戶就不多說`() = runTest {
        val plan = ledger.planner.plan(
            LocalDate(2027, 1, 1), ledger.account(OLD), ledger.of(OLD), ledger.account(NEW), ledger.of(NEW),
            ledger.of(OLD).filter { it.symbol == "1111" }.map { it.id }.toSet(), ledger.quotes, CostBasisMethod.AVERAGE_COST
        )
        val repository = FakeSwingRepository()
        val source = FakeSwingAccountSource().apply { openings.value = mapOf(OLD to opening(OLD)!!) }
        val notices = SwingStockMoveHook(repository, source, FakeSwingClock(LocalDate(2027, 1, 1)))
        repository.settlements.value = listOf(SwingTestData.q3Settlement.copy(accountId = OLD))

        assertEquals(emptyList<StockMoveNotice>(), notices.noticesBefore(plan))

        repository.settings.value = SwingSettings(swingAccountId = OLD)
        assertEquals(
            listOf(
                StockMoveNotice("2026 Q4 還沒結算。建議先到波段頁結算再移動，不然季末的庫存可能會算錯。", isWarning = true),
                StockMoveNotice("波段季結算會照現在的市值 13,000 元，先扣賣出手續費和稅，當成今天移出的資金，不算賺賠。")
            ),
            notices.noticesBefore(plan)
        )
    }

    @Test
    fun `用初始餘額或調整開戶 先移股票再記錢 也不賺不賠`() = runTest {
        val newYear = LocalDate(2027, 1, 1)
        move(OLD, NEW, newYear) { it.symbol == "1111" }
        assertEquals(SwingAccountOpening(newYear, 0L), opening(NEW))

        ledger.add(NEW, TransactionType.ADJUSTMENT, LocalDate(2027, 1, 4), total = 87_000.0)
        assertEquals(SwingAccountOpening(newYear, 87_000L), opening(NEW))
        assertEquals(99_941L, opening(NEW)!!.capital + newCapital(NEW, q1))
        assertEquals(99_941.0, assets(NEW), 0.0)
    }

    @Test
    fun `舊帳戶把最早買的移走 開始的日期和錢不變`() = runTest {
        val third = 3L
        ledger.setAccount(ledger.account(OLD).copy(id = third, name = "第三個", initialBalance = 50_000.0))
        ledger.buy(third, "1111", LocalDate(2026, 8, 3), price = 100.0, shares = 100)
        ledger.add(third, TransactionType.DEPOSIT, LocalDate(2026, 11, 2), total = 1_000.0)
        val before = opening(third)

        move(third, NEW, LocalDate(2027, 1, 4)) { it.symbol == "1111" }

        assertEquals(SwingAccountOpening(LocalDate(2026, 8, 3), 50_000L), before)
        assertEquals(before, opening(third))
        assertEquals(0L, newCapital(third, q3))
    }

    @Test
    fun `移走又移回來 資金進出抵掉 起點和原來一樣`() = runTest {
        val before = opening(OLD)
        move(OLD, NEW, LocalDate(2027, 1, 4)) { it.symbol == "1111" }
        ledger.setPrice("1111", 150.0)
        move(NEW, OLD, LocalDate(2027, 2, 1)) { it.symbol == "1111" }

        assertEquals(before, opening(OLD))
        // 在新帳戶那段漲的是新帳戶賺的，回來時算移入：15,000 預扣 20、45 後 14,935 − 12,941
        assertEquals(1_994L, newCapital(OLD, q1))
        assertEquals(-1_994L, newCapital(NEW, q1))
        assertEquals(0.0, assets(NEW), 0.0)
    }

    @Test
    fun `整體資產 兩個帳戶都選時抵掉 只選一個時那天照市值算`() = runTest {
        move(OLD, NEW, LocalDate(2027, 1, 4)) { it.symbol == "1111" }

        val old = flows(OLD)
        val new = flows(NEW)
        // 10/7 補的不列；1/4 舊帳戶 −13,000、新帳戶 +13,000
        assertEquals(listOf(-13_000L), old.filter { it.date > LocalDate(2026, 1, 5) }.map { it.amount })
        assertEquals(listOf(13_000L), new.map { it.amount })
        assertEquals(setOf(LocalDate(2027, 1, 4)), new.map { it.date }.toSet())
        assertEquals(TotalAssetFlowKind.STOCK_MOVE, new.single().kind)
    }

    @Test
    fun `整體資產 新帳戶沒開現金管理時 買股那天兩邊剛好抵掉`() = runTest {
        ledger.setAccount(ledger.account(NEW).copy(isCashManagementEnabled = false))
        move(OLD, NEW, LocalDate(2027, 1, 4)) { it.symbol == "1111" }

        // 呼叫端有一邊沒開現金管理時不傳 moves
        val all = (flows(OLD, emptyList()) + flows(NEW, emptyList())).filter { it.date > LocalDate(2026, 1, 5) }
        assertEquals(listOf(-10_000L, 10_000L), all.map { it.amount })
        assertEquals(setOf(LocalDate(2026, 10, 7)), all.map { it.date }.toSet())
    }
}
