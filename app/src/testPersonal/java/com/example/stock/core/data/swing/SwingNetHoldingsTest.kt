package com.example.stock.core.data.swing

import com.example.stock.core.data.TaiwanFinancialCalculator
import com.example.stock.core.domain.GetStockInventoryUseCase
import com.example.stock.core.domain.market.DailyClose
import com.example.stock.core.domain.market.MarketDataRepository
import com.example.stock.core.domain.model.Account
import com.example.stock.core.domain.model.AssetSnapshot
import com.example.stock.core.domain.model.TransactionType
import com.example.stock.core.domain.repository.AssetHistoryRepository
import com.example.stock.core.domain.repository.SettingsRepository
import com.example.stock.core.domain.stockmove.StockMoveLog
import com.example.stock.core.domain.stockmove.StockMoveLogRepository
import com.example.stock.core.domain.stockmove.StockMoveTestLedger
import com.example.stock.core.domain.stockmove.StockMoveTestLedger.Companion.NEW
import com.example.stock.core.domain.stockmove.StockMoveTestLedger.Companion.OLD
import com.example.stock.core.domain.swing.fake.FakeSwingClock
import com.example.stock.core.domain.swing.fake.FakeSwingRepository
import com.example.stock.core.domain.swing.model.SwingInputException
import com.example.stock.core.domain.swing.model.SwingQuarter
import com.example.stock.core.domain.swing.model.SwingRecordOwner
import com.example.stock.core.domain.swing.model.SwingSellCost
import com.example.stock.core.domain.swing.model.SwingSettings
import com.example.stock.core.domain.swing.model.SwingSettlement
import com.example.stock.core.domain.swing.model.SwingSettlementCommand
import com.example.stock.core.domain.swing.model.SwingSettlementDraft
import com.example.stock.core.domain.swing.model.SwingSettlementInput
import com.example.stock.core.domain.swing.usecase.AssignLegacySwingRecordsUseCase
import com.example.stock.core.domain.swing.usecase.DeleteLastSwingSettlementUseCase
import com.example.stock.core.domain.swing.usecase.ObserveSwingOverviewUseCase
import com.example.stock.core.domain.swing.usecase.PrepareSwingSettlementUseCase
import com.example.stock.core.domain.swing.usecase.SettleSwingQuarterUseCase
import java.io.IOException
import java.lang.reflect.Proxy
import java.math.BigDecimal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * 季結算的庫存價值 G 先扣賣出手續費與證交稅（2027-01-01）。例子：
 * 2026 Q4 入金 30,000，買 1111 十股（成本 10,854）、2222 五十股（成本 5,927），現金剩 13,219；
 * 12/31 收盤 1,115 和 114，市值 16,850。手續費 2.8 折、最低 1 元：1111 扣 4＋33、2222 扣 2＋17，共 56。
 */
class SwingNetHoldingsTest {

    private val accountId = NEW
    private val q3 = SwingQuarter(2026, 3)
    private val q4 = SwingQuarter(2026, 4)
    private val q1 = SwingQuarter(2027, 1)
    private val lastTradingDay = LocalDate(2026, 12, 31)

    private val ledger = StockMoveTestLedger()
    private val inventory = GetStockInventoryUseCase(TaiwanFinancialCalculator())
    private val settings = MutableStateFlow(
        SettingsRepository.TwSettings(feeRate = "0.1425", discount = "2.8", minFee = "1", showPreDeduct = true)
    )
    private val history = FakeHistory()
    private val market = FakeMarket()
    private val moves = FakeMoves()
    private val repository = FakeSwingRepository()
    private val clock = FakeSwingClock(LocalDate(2027, 1, 1))
    private val source = CoreSwingAccountSource(
        ledger, history, market, FakeSettings(settings), inventory, CoreSwingHoldings(inventory), moves, clock
    )
    private val assign = AssignLegacySwingRecordsUseCase(repository, source)
    private val prepare = PrepareSwingSettlementUseCase(repository, source, clock)
    private val settle = SettleSwingQuarterUseCase(repository, source, clock)
    private val deleteLast = DeleteLastSwingSettlementUseCase(repository, source)
    private val observe = ObserveSwingOverviewUseCase(repository, source, clock, assign)

    @Before
    fun setUp() {
        ledger.add(accountId, TransactionType.DEPOSIT, LocalDate(2026, 12, 1), total = 30_000.0)
        ledger.add(accountId, TransactionType.BUY, LocalDate(2026, 12, 2), total = 10_854.0, symbol = "1111", price = 1_085.0, shares = 10)
        ledger.add(accountId, TransactionType.BUY, LocalDate(2026, 12, 2), total = 5_927.0, symbol = "2222", price = 118.5, shares = 50)
        price("1111", 1_115.0)
        price("2222", 114.0)
        history.add(accountId, lastTradingDay, totalAssets = 30_069.0, cash = 13_219.0)
        repository.settings.value = SwingSettings(swingAccountId = accountId, profitShareBp = 5_000L, cashCapBp = 8_000L)
    }

    /** 現在的報價和 12/31 收盤一樣 */
    private fun price(symbol: String, value: Double) {
        ledger.setPrice(symbol, value)
        market.closes[lastTradingDay to symbol] = value
    }

    private fun homeUnrealizedProfit() =
        inventory(ledger.of(accountId), ledger.quotes, settings.value).portfolioUnrealizedProfit

    private fun command(draft: SwingSettlementDraft, withdrawn: Long) = SwingSettlementCommand(
        draft.accountId, draft.quarter, draft.input.copy(withdrawn = withdrawn), null, null, recordWithdrawal = true
    )

    /** 更新前的結算：G 存的是還沒扣的市值 */
    private fun settledBeforeUpdate(owner: Long = accountId) = SwingSettlement(
        owner, q4,
        SwingSettlementInput(
            startBase = 0L, newCapital = 30_000L, carriedDebt = 0L, endCash = 13_219L, endHoldings = 16_850L,
            withdrawn = 0L, profitShareBp = 5_000L, cashCapBp = 8_000L
        ),
        null, null, LocalDate(2027, 1, 1), emptyList()
    )

    // ---------- 季末結算 ----------

    @Test
    fun `季末結算的獲利和首頁預扣後的庫存損益一樣`() = runTest {
        val draft = prepare(q4)

        assertEquals(13.0, homeUnrealizedProfit(), 0.001)
        assertEquals(16_850L, draft.endValues!!.holdings)
        assertEquals(SwingSellCost(56L), draft.endValues!!.sellCost)
        assertEquals(13_219L, draft.input.endCash)
        assertEquals(16_794L, draft.input.endHoldings)
        assertEquals(13L, draft.result.excessProfit)
        // 13 × 50% = 6.5 → 7
        assertEquals(7L, draft.result.entitledDividend)
        assertEquals(lastTradingDay, draft.endValuesDate)
    }

    @Test
    fun `首頁的預扣開關關掉 季結算還是扣`() = runTest {
        settings.value = settings.value.copy(showPreDeduct = false)

        assertEquals(69.0, homeUnrealizedProfit(), 0.001)
        assertEquals(16_794L, prepare(q4).input.endHoldings)
        assertEquals(16_794L, source.observeCurrentValues(accountId).first()!!.netHoldings)
    }

    @Test
    fun `更新前結算的季不變 刪掉最後一季可以用預扣後的數字重新結算`() = runTest {
        val old = settledBeforeUpdate()
        repository.saveSettlement(old)

        // 已結算的還是 69 → 35；下一季的起點接 30,069，即時試算的 G 已經預扣
        val before = observe().first()
        assertEquals(old, before.history.single().settlement)
        assertEquals(35L, before.history.single().result.remainingDebt)
        assertEquals(30_069L, before.currentPreview!!.input.startBase)
        assertEquals(16_794L, before.currentPreview!!.input.endHoldings)

        deleteLast(accountId, q4)
        assertEquals(listOf(q4), observe().first().dueQuarters)
        val draft = prepare(q4)
        assertEquals(7L, draft.result.withdrawable)
        settle(command(draft, withdrawn = 0L))

        // Q1 從 30,013 開始，欠帳 7；價格沒動就沒賺沒賠，成本不會再扣一次
        val after = observe().first()
        assertEquals(16_794L, after.history.single().settlement.input.endHoldings)
        val preview = after.currentPreview!!
        assertEquals(q1, preview.quarter)
        assertEquals(30_013L, preview.input.startBase)
        assertEquals(7L, preview.input.carriedDebt)
        assertEquals(30_013L, preview.result.settlementBase)
        assertEquals(0L, preview.result.excessProfit)
        assertEquals(7L, preview.result.entitledDividend)
    }

    @Test
    fun `虧損季 預扣後虧更多 分紅 0 下一季從預扣後的金額開始`() = runTest {
        price("1111", 1_000.0)
        history.add(accountId, lastTradingDay, totalAssets = 28_919.0, cash = 13_219.0)

        val draft = prepare(q4)

        // 10,000 扣 3＋30、5,700 扣 2＋17 → 15,648；28,867 − 30,000 = −1,133
        assertEquals(15_648L, draft.input.endHoldings)
        assertEquals(-1_133.0, homeUnrealizedProfit(), 0.001)
        assertEquals(0L, draft.result.excessProfit)
        assertEquals(0L, draft.result.entitledDividend)
        assertEquals(28_867L, draft.result.retained)
    }

    @Test
    fun `市值有賺但扣掉賣出成本就沒賺 不分紅`() = runTest {
        price("1111", 1_109.0)
        history.add(accountId, lastTradingDay, totalAssets = 30_009.0, cash = 13_219.0)

        assertEquals(0L, prepare(q4).result.excessProfit)
    }

    @Test
    fun `賣掉以後現金就是預扣後的金額 成本沒有扣兩次`() = runTest {
        settle(command(prepare(q4), withdrawn = 0L))
        // 照同樣的價格、同樣的手續費和稅在 1/4 全部賣掉
        clock.date = LocalDate(2027, 1, 4)
        ledger.add(accountId, TransactionType.SELL, clock.date, total = 11_113.0, symbol = "1111", price = 1_115.0, shares = 10)
        ledger.add(accountId, TransactionType.SELL, clock.date, total = 5_681.0, symbol = "2222", price = 114.0, shares = 50)

        val preview = observe().first().currentPreview!!
        assertEquals(30_013L, preview.input.endCash)
        assertEquals(0L, preview.input.endHoldings)
        assertEquals(0L, preview.result.excessProfit)
    }

    // ---------- 各種股票 ----------

    @Test
    fun `多檔 最低手續費 ETF 稅率 美股代號 都和首頁同一套`() = runTest {
        settings.value = SettingsRepository.TwSettings(feeRate = "0.1425", discount = "6", minFee = "20", showPreDeduct = true)
        ledger.add(accountId, TransactionType.DEPOSIT, LocalDate(2026, 12, 3), total = 200_000.0)
        ledger.buy(accountId, "0099", LocalDate(2026, 12, 3), price = 100.0, shares = 1_000)
        ledger.buy(accountId, "ABCD", LocalDate(2026, 12, 3), price = 500.0, shares = 2)
        price("0099", 100.0)
        ledger.setPrice("ABCD", 500.0)
        history.add(accountId, lastTradingDay, totalAssets = 230_069.0, cash = 112_219.0)

        val now = source.observeCurrentValues(accountId).first()!!
        // 1111：20＋33、2222：20＋17、0099（ETF 0.1%）：85＋100、ABCD：20＋3（首頁對美股也是這樣扣）
        assertEquals(53L + 37L + 185L + 23L, now.sellCost.amount)
        val position = inventory(ledger.of(accountId), ledger.quotes, settings.value).positions.values
        assertEquals(position.sumOf { it.netMarketValue }, now.netHoldings.toDouble(), 0.001)

        // 美股沒有歷史收盤，季末用平均成本估，並且說得出是哪一檔
        val end = prepare(q4).endValues!!
        assertEquals(now.sellCost.amount, end.sellCost.amount)
        assertEquals(listOf("股票ABCD"), end.sellCost.estimatedStocks)
    }

    @Test
    fun `代號帶 TW 後綴也查得到收盤`() = runTest {
        ledger.add(accountId, TransactionType.BUY, LocalDate(2026, 12, 3), total = 1_000.0, symbol = "3333.TW", price = 100.0, shares = 10)
        market.closes[lastTradingDay to "3333"] = 200.0

        val cost = source.valuesOnOrBefore(accountId, lastTradingDay)!!.sellCost
        // 2,000：手續費 1（最低）、稅 6
        assertEquals(SwingSellCost(56L + 7L), cost)
    }

    // ---------- 收盤價、快照 ----------

    @Test
    fun `抓不到某檔收盤價 用平均成本估 並列出名稱`() = runTest {
        market.closes.remove(lastTradingDay to "2222")

        val values = source.valuesOnOrBefore(accountId, lastTradingDay)!!

        assertEquals(listOf("股票2222"), values.sellCost.estimatedStocks)
        // 平均成本 5,927：手續費 2、稅 17，剛好一樣
        assertEquals(56L, values.sellCost.amount)
        assertEquals(16_850L, values.holdings)
    }

    @Test
    fun `沒有網路 全部用平均成本估 不會當掉也不會沒扣`() = runTest {
        market.offline = true

        val cost = source.valuesOnOrBefore(accountId, lastTradingDay)!!.sellCost

        assertEquals(listOf("股票1111", "股票2222"), cost.estimatedStocks)
        // 10,854：4＋32、5,927：2＋17
        assertEquals(55L, cost.amount)
    }

    @Test
    fun `快照早於季末時 用快照那天的持股和收盤`() = runTest {
        ledger.buy(accountId, "1111", lastTradingDay, price = 1_115.0, shares = 10)
        history.clear(accountId)
        history.add(accountId, LocalDate(2026, 12, 30), totalAssets = 29_719.0, cash = 13_219.0)
        market.closes[LocalDate(2026, 12, 30) to "1111"] = 1_090.0
        market.closes[LocalDate(2026, 12, 30) to "2222"] = 112.0

        val values = prepare(q4).endValues!!

        assertEquals(LocalDate(2026, 12, 30), values.date)
        // 10,900：4＋32、5,600：2＋16；12/31 才買的不算
        assertEquals(SwingSellCost(54L), values.sellCost)
    }

    @Test
    fun `沒有快照時不猜 讓使用者填`() = runTest {
        history.clear(accountId)

        val draft = prepare(q4)

        assertEquals(null, draft.endValues)
        assertEquals(0L, draft.input.endHoldings)
    }

    // ---------- 換帳戶、補登、舊紀錄 ----------

    @Test
    fun `季末之後才換帳戶的股票 照季末當時在哪個帳戶算`() = runTest {
        ledger.add(OLD, TransactionType.DEPOSIT, LocalDate(2026, 12, 1), total = 50_000.0)
        ledger.buy(OLD, "3333", LocalDate(2026, 12, 2), price = 100.0, shares = 100)
        price("3333", 100.0)
        history.add(OLD, lastTradingDay, totalAssets = 50_000.0, cash = 40_000.0)
        val before = source.valuesOnOrBefore(OLD, lastTradingDay)!!

        move(OLD, NEW, LocalDate(2027, 1, 4), "3333")
        move(NEW, OLD, LocalDate(2027, 1, 5), "1111")

        // 3333 移走了還是算在舊帳戶的季末；新帳戶季末沒有 3333、還有 1111
        assertEquals(SwingSellCost(33L), before.sellCost)
        assertEquals(before, source.valuesOnOrBefore(OLD, lastTradingDay))
        assertEquals(SwingSellCost(56L), source.valuesOnOrBefore(NEW, lastTradingDay)!!.sellCost)
    }

    @Test
    fun `補登第一季 起點和季末都先扣賣出成本 價格沒動就沒賺沒賠`() = runTest {
        val third = 3L
        ledger.setAccount(Account(id = third, name = "很久以前就有的", isCashManagementEnabled = true))
        ledger.add(third, TransactionType.DEPOSIT, LocalDate(2026, 6, 1), total = 20_000.0)
        ledger.buy(third, "3333", LocalDate(2026, 6, 2), price = 100.0, shares = 100)
        history.add(third, LocalDate(2026, 9, 30), totalAssets = 20_000.0, cash = 10_000.0)
        history.add(third, lastTradingDay, totalAssets = 20_000.0, cash = 10_000.0)
        market.closes[LocalDate(2026, 9, 30) to "3333"] = 100.0
        market.closes[lastTradingDay to "3333"] = 100.0
        repository.settings.value = SwingSettings(swingAccountId = third)

        val draft = prepare(q4)

        assertTrue(draft.isBackfill)
        assertEquals(SwingSellCost(33L), draft.startSellCost)
        assertEquals(19_967L, draft.input.startBase)
        assertEquals(19_967L, draft.result.settlementBase)
        assertEquals(0L, draft.result.excessProfit)
        // 沒有更早的快照時照舊由使用者填
        assertEquals(0L, prepare(q3).input.startBase)
    }

    @Test
    fun `更新前還沒確認帳戶的舊紀錄 還是用沒扣的市值認得出來`() = runTest {
        repository.saveSettlement(settledBeforeUpdate(SwingRecordOwner.UNASSIGNED))
        market.offline = true

        assign.assignIfProven()

        assertEquals(accountId, repository.settlements.value.single().accountId)
        assertEquals(16_850L, repository.settlements.value.single().input.endHoldings)
    }

    @Test
    fun `已經結算的季不能再準備一次 要先刪掉`() = runTest {
        repository.saveSettlement(settledBeforeUpdate())

        assertThrows(SwingInputException::class.java) { runBlocking { prepare(q4) } }
    }

    private suspend fun move(from: Long, to: Long, date: LocalDate, symbol: String) {
        val (_, record) = ledger.move(from, to, date) { it.symbol == symbol }
        moves.add(
            record.items.map {
                StockMoveLog(
                    date = date, symbol = it.symbol, name = it.name, sourceAccountId = from, targetAccountId = to,
                    valueOut = it.valueOut.toLong(), valueIn = it.valueIn.toLong(),
                    transactionIds = it.transactionIds.toSet(), cashEntryIds = it.cashEntryIds.toSet()
                )
            }
        )
    }

    private class FakeMoves : StockMoveLogRepository {
        private val all = MutableStateFlow<List<StockMoveLog>>(emptyList())
        override fun observeAll(): Flow<List<StockMoveLog>> = all
        override suspend fun add(logs: List<StockMoveLog>) {
            all.value += logs.mapIndexed { i, log -> log.copy(id = all.value.size + i + 1L) }
        }
    }

    private class FakeHistory : AssetHistoryRepository by unused() {
        private val all = mutableMapOf<Pair<Long, String>, AssetSnapshot>()

        fun add(accountId: Long, date: LocalDate, totalAssets: Double, cash: Double) {
            all[accountId to date.toString()] = AssetSnapshot(accountId, date.toString(), totalAssets, cash)
        }

        override fun snapshots(accountId: Long): Flow<List<AssetSnapshot>> = flowOf(all.values.filter { it.accountId == accountId })

        override suspend fun clear(accountId: Long) {
            all.keys.removeAll { it.first == accountId }
        }
    }

    private class FakeMarket : MarketDataRepository by unused() {
        /** (日期, 純代號) → 收盤 */
        val closes = mutableMapOf<Pair<LocalDate, String>, Double>()
        var offline = false

        override suspend fun closeOnOrBefore(date: LocalDate, symbol: String): DailyClose? {
            if (offline) throw IOException("沒有網路")
            return closes[date to symbol]?.let { DailyClose(null, null, null, BigDecimal.valueOf(it), null, 0L, false) }
        }
    }

    private class FakeSettings(override val twSettingsFlow: Flow<SettingsRepository.TwSettings>) : SettingsRepository by unused()

    private companion object {
        /** 這個測試用不到的方法，呼叫到就失敗 */
        inline fun <reified T : Any> unused(): T = Proxy.newProxyInstance(
            T::class.java.classLoader, arrayOf(T::class.java)
        ) { _, method, _ -> error("測試沒有準備 ${method.name}") } as T
    }
}
