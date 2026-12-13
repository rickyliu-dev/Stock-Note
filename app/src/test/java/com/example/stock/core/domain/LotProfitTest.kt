package com.example.stock.core.domain

import com.example.stock.core.data.TaiwanFinancialCalculator
import com.example.stock.core.domain.model.CostBasisMethod
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import com.example.stock.core.domain.quote.StockQuote
import com.example.stock.core.domain.repository.SettingsRepository.TwSettings
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 沖銷方式 (平均／先進先出／後進先出) 對已實現損益、剩餘成本，以及每筆買入預估損益的影響
 * 用真的台股手續費與證交稅公式，順便驗證最低手續費每筆各自計算
 */
class LotProfitTest {

    private val useCase = GetStockInventoryUseCase(TaiwanFinancialCalculator())

    // 手續費 0.1425%、2.8 折、最低 20 元；不開預扣，確認每筆預估損益仍會扣稅費
    private val settings = TwSettings(feeRate = "0.1425", discount = "2.8", minFee = "20", showPreDeduct = false)

    private var nextId = 1L

    private fun tx(
        type: TransactionType,
        day: Int,
        price: Double = 0.0,
        shares: Int = 0,
        fee: Double = 0.0,
        tax: Double = 0.0,
        total: Double = 0.0,
        symbol: String = "2880"
    ) = TransactionItem(
        id = nextId++,
        accountId = 1L,
        type = type,
        symbol = symbol,
        name = "測試$symbol",
        price = price,
        shares = shares,
        date = LocalDate(2026, 1, day),
        fee = fee,
        tax = tax,
        note = "",
        dividend = 0.0,
        total = total,
        participatingShares = 0
    )

    private fun buy(shares: Int, price: Double, day: Int, fee: Double = 0.0) =
        tx(TransactionType.BUY, day, price, shares, fee)

    private fun sell(shares: Int, price: Double, day: Int, fee: Double = 0.0, tax: Double = 1.0) =
        tx(TransactionType.SELL, day, price, shares, fee, tax)

    private fun quote(price: Double) = mapOf("2880" to StockQuote(currentPrice = price, change = 0.0, changePercent = 0.0))

    private fun assertClose(expected: Double, actual: Double) = assertEquals(expected, actual, 0.0001)

    // 三筆買入：1000 股 @30、1000 股 @40、500 股零股 @50 (買進手續費 0，方便驗算)
    private val b1 = buy(1000, 30.0, day = 1)
    private val b2 = buy(1000, 40.0, day = 2)
    private val b3 = buy(500, 50.0, day = 3)
    // 賣 1200 股 @45，賣出手續費 0、證交稅 1 元
    private val s1 = sell(1200, 45.0, day = 4)
    private val trades = listOf(b1, b2, b3, s1)
    private val proceeds = 1200 * 45.0 - 1.0

    private fun run(method: CostBasisMethod, price: Double = 44.0) =
        useCase(trades, quote(price), settings, method).positions.getValue("2880")

    // ---------- 已實現損益與剩餘成本跟著沖銷方式變 ----------

    @Test
    fun `先進先出：先扣 1000 股 @30 再扣 200 股 @40`() {
        val p = run(CostBasisMethod.FIFO)

        assertClose(proceeds - (30000.0 + 8000.0), p.realizedProfit)
        assertClose(1300.0, p.shares)
        assertClose(800 * 40.0 + 500 * 50.0, p.totalCost)
        assertEquals(setOf(b2.id, b3.id), p.lotProfits.keys)
        assertClose(800.0, p.lotProfits.getValue(b2.id).remainingShares)
        assertClose(500.0, p.lotProfits.getValue(b3.id).remainingShares)
    }

    @Test
    fun `後進先出：先扣 500 股零股 @50 再扣 700 股 @40`() {
        val p = run(CostBasisMethod.LIFO)

        assertClose(proceeds - (25000.0 + 28000.0), p.realizedProfit)
        assertClose(1300.0, p.shares)
        assertClose(1000 * 30.0 + 300 * 40.0, p.totalCost)
        assertEquals(setOf(b1.id, b2.id), p.lotProfits.keys)
        assertClose(1000.0, p.lotProfits.getValue(b1.id).remainingShares)
        assertClose(300.0, p.lotProfits.getValue(b2.id).remainingShares)
    }

    @Test
    fun `平均成本：已實現用平均成本，每筆按比例剩下`() {
        val p = run(CostBasisMethod.AVERAGE_COST)
        val avg = (30000.0 + 40000.0 + 25000.0) / 2500.0

        assertClose(proceeds - avg * 1200, p.realizedProfit)
        assertClose(avg * 1300, p.totalCost)
        assertEquals(setOf(b1.id, b2.id, b3.id), p.lotProfits.keys)
        assertClose(520.0, p.lotProfits.getValue(b1.id).remainingShares)   // 1000 × 1300/2500
        assertClose(520.0, p.lotProfits.getValue(b2.id).remainingShares)
        assertClose(260.0, p.lotProfits.getValue(b3.id).remainingShares)
        assertClose(520 * 38.0, p.lotProfits.getValue(b1.id).remainingCost)   // 平均成本 38
        // 每筆剩餘成本加起來等於庫存成本
        assertClose(p.totalCost, p.lotProfits.values.sumOf { it.remainingCost })
    }

    @Test
    fun `三種方式剩下的股數一樣，已實現＋未實現的總損益也一樣`() {
        val results = CostBasisMethod.entries.map { run(it) }
        for (p in results) {
            assertClose(1300.0, p.shares)
            assertClose(1300.0, p.lotProfits.values.sumOf { it.remainingShares })
        }
        // 沖銷方式只決定損益算在已實現還是未實現，加起來一樣
        val totals = results.map { it.realizedProfit + it.unrealizedProfit }
        assertClose(totals[0], totals[1])
        assertClose(totals[0], totals[2])
    }

    // ---------- 每筆預估損益 ----------

    @Test
    fun `每筆預估損益扣賣出手續費與證交稅，不看預扣開關`() {
        val p = run(CostBasisMethod.FIFO, price = 44.0)
        val lot = p.lotProfits.getValue(b2.id)       // 800 股 @40

        val gross = 44.0 * 800                        // 35200
        val fee = 20.0                                // 35200 × 0.1425% × 0.28 = 14.04 → 最低 20
        val tax = 105.0                               // 35200 × 0.3% = 105.6 → 105
        assertClose(gross - fee - tax - 32000.0, lot.profit)
        assertClose(lot.profit / 32000.0 * 100, lot.profitPercent)
    }

    @Test
    fun `每筆各自套最低手續費，零股也一樣`() {
        val p = run(CostBasisMethod.FIFO, price = 44.0)
        val odd = p.lotProfits.getValue(b3.id)        // 500 股 @50

        val gross = 44.0 * 500                        // 22000
        assertClose(gross - 20.0 - 66.0 - 25000.0, odd.profit)   // 稅 22000 × 0.3% = 66
        assertTrue(odd.profitPercent < 0)
    }

    @Test
    fun `ETF 用 0_1% 證交稅`() {
        val etfBuy = buy(1000, 7.0, day = 1, fee = 20.0).copy(symbol = "00685L")
        val p = useCase(
            listOf(etfBuy),
            mapOf("00685L" to StockQuote(currentPrice = 6.98, change = 0.0, changePercent = 0.0)),
            settings,
            CostBasisMethod.FIFO
        ).positions.getValue("00685L")
        val lot = p.lotProfits.getValue(etfBuy.id)

        // 6980 − 20 (最低手續費) − 6 (6980 × 0.1% = 6.98 → 6) − 7020
        assertClose(6980.0 - 20.0 - 6.0 - 7020.0, lot.profit)
    }

    @Test
    fun `買進手續費算進成本`() {
        val b = buy(1000, 40.0, day = 1, fee = 20.0)
        val p = useCase(listOf(b), quote(40.0), settings, CostBasisMethod.FIFO).positions.getValue("2880")
        val lot = p.lotProfits.getValue(b.id)

        assertClose(40020.0, lot.remainingCost)
        assertClose(40000.0 - 20.0 - 120.0 - 40020.0, lot.profit)
    }

    @Test
    fun `沒有報價時不算每筆預估損益，但仍有剩餘批次`() {
        val p = useCase(trades, emptyMap(), settings, CostBasisMethod.FIFO).positions.getValue("2880")
        assertTrue(p.lotProfits.isEmpty())
        assertEquals(listOf(b2.id, b3.id), p.openLots.map { it.buyId })
        assertClose(800.0, p.openLots[0].shares)
    }

    @Test
    fun `剩餘批次依沖銷方式不同`() {
        val fifo = run(CostBasisMethod.FIFO).openLots.map { it.buyId to it.shares }
        val lifo = run(CostBasisMethod.LIFO).openLots.map { it.buyId to it.shares }
        val avg = run(CostBasisMethod.AVERAGE_COST).openLots.map { it.buyId to it.shares }

        assertEquals(listOf(b2.id to 800.0, b3.id to 500.0), fifo)
        assertEquals(listOf(b1.id to 1000.0, b2.id to 300.0), lifo)
        assertEquals(listOf(b1.id, b2.id, b3.id), avg.map { it.first })
    }

    @Test
    fun `全部賣光的買入不會出現`() {
        val p = useCase(listOf(b1, sell(1000, 35.0, day = 5)), quote(36.0), settings, CostBasisMethod.LIFO)
            .positions.getValue("2880")
        assertTrue(p.lotProfits.isEmpty())
    }

    @Test
    fun `分割後每筆股數加倍、每股成本減半`() {
        val b = buy(1000, 100.0, day = 1)
        val split = tx(TransactionType.SPLIT, day = 2, shares = 1000)
        for (method in CostBasisMethod.entries) {
            val p = useCase(listOf(b, split), quote(50.0), settings, method).positions.getValue("2880")
            val lot = p.lotProfits.getValue(b.id)
            assertClose(2000.0, lot.remainingShares)
            assertClose(100000.0, lot.remainingCost)
        }
    }

    @Test
    fun `減資退還現金按股數沖減每筆成本`() {
        val first = buy(1000, 100.0, day = 1)
        val second = buy(1000, 50.0, day = 2)
        val reduction = tx(TransactionType.CAPITAL_REDUCTION, day = 3, shares = -1000, total = 20000.0)
        val p = useCase(listOf(first, second, reduction), quote(80.0), settings, CostBasisMethod.FIFO)
            .positions.getValue("2880")

        assertClose(500.0, p.lotProfits.getValue(first.id).remainingShares)
        assertClose(100000.0 - 10000.0, p.lotProfits.getValue(first.id).remainingCost)
        assertClose(50000.0 - 10000.0, p.lotProfits.getValue(second.id).remainingCost)
        assertClose(p.totalCost, p.lotProfits.values.sumOf { it.remainingCost })
    }

    // ---------- 減資退款超過某筆的每股成本 ----------
    // 1000 股 @5 與 1000 股 @50，減資每股退 10 元 (共 20,000)：@5 那筆最多只能沖減 5,000

    private fun reductionTrades(): List<com.example.stock.core.domain.model.TransactionItem> {
        val cheap = buy(1000, 5.0, day = 1)
        val expensive = buy(1000, 50.0, day = 2)
        val reduction = tx(TransactionType.CAPITAL_REDUCTION, day = 3, shares = -1000, total = 20000.0)
        return listOf(cheap, expensive, reduction)
    }

    @Test
    fun `減資退款超過某筆成本時，每筆成本加總仍等於持股成本`() {
        for (method in CostBasisMethod.entries) {
            nextId = 1L
            val p = useCase(reductionTrades(), quote(60.0), settings, method).positions.getValue("2880")
            assertClose(p.totalCost, p.lotProfits.values.sumOf { it.remainingCost })
        }
    }

    @Test
    fun `先進先出減資超出那筆成本的部分算已實現`() {
        nextId = 1L
        val p = useCase(reductionTrades(), quote(60.0), settings, CostBasisMethod.FIFO).positions.getValue("2880")

        assertClose(5000.0, p.realizedProfit)                // @5 那筆退 10,000，成本只有 5,000
        assertClose(40000.0, p.totalCost)                    // 只剩 @50 那筆扣 10,000
        assertClose(0.0, p.lotProfits.getValue(1L).remainingCost)
    }

    @Test
    fun `減資後全部賣出，三種沖銷方式總損益一樣且不留成本`() {
        val results = CostBasisMethod.entries.map { method ->
            nextId = 1L
            val trades = reductionTrades() + sell(1000, 60.0, day = 4)
            useCase(trades, quote(60.0), settings, method).positions.getValue("2880")
        }
        for (p in results) {
            assertClose(0.0, p.shares)
            assertClose(0.0, p.totalCost)
            assertClose(60000.0 - 1.0 + 20000.0 - 55000.0, p.realizedProfit)
        }
    }

    // ---------- 平均成本法的每筆成本 ----------

    @Test
    fun `平均成本法每筆的每股成本都等於平均成本`() {
        val p = run(CostBasisMethod.AVERAGE_COST)
        for (lot in p.lotProfits.values) {
            assertClose(p.avgCost, lot.remainingCost / lot.remainingShares)
        }
        // 現價 44、平均成本 38：@30 那筆剩 520 股，預估損益 = 520 × 44 − 賣出費稅 − 520 × 38
        val lot = p.lotProfits.getValue(b1.id)
        assertTrue(lot.profit < 520 * (44.0 - 38.0))
        assertTrue(lot.profit > 0.0)
    }

    @Test
    fun `先進先出每筆仍用自己的買價`() {
        val p = run(CostBasisMethod.FIFO)
        assertClose(40.0, p.lotProfits.getValue(b2.id).remainingCost / 800.0)
        assertClose(50.0, p.lotProfits.getValue(b3.id).remainingCost / 500.0)
    }
}
