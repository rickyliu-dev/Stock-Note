package com.example.stock.core.domain

import com.example.stock.core.data.TaiwanFinancialCalculator
import com.example.stock.core.domain.model.CostBasisMethod
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 先進先出加上現沖規則：同一天、同一檔的買賣先互相抵銷 (相同數量算現沖)，
 * 剩下的賣出才從最早的庫存開始扣；跟輸入的先後順序無關。零股 (不到一張的部分) 不能現沖
 */
class DayTradeFifoTest {

    private val useCase = GetStockInventoryUseCase(TaiwanFinancialCalculator())

    private var nextId = 1L

    private fun tx(type: TransactionType, day: Int, price: Double, shares: Int, tax: Double = 0.0, symbol: String = "2330") =
        TransactionItem(
            id = nextId++,
            accountId = 1L,
            type = type,
            symbol = symbol,
            name = "測試$symbol",
            price = price,
            shares = shares,
            date = LocalDate(2026, 1, day),
            fee = 0.0,
            tax = tax,
            note = "",
            dividend = 0.0,
            total = 0.0,
            participatingShares = 0
        )

    private fun buy(shares: Int, price: Double, day: Int, symbol: String = "2330") =
        tx(TransactionType.BUY, day, price, shares, symbol = symbol)

    // 證交稅給 1 元 (大於 0 才會用輸入的稅金)，方便驗算
    private fun sell(shares: Int, price: Double, day: Int, symbol: String = "2330") =
        tx(TransactionType.SELL, day, price, shares, tax = 1.0, symbol = symbol)

    private fun base(vararg trades: TransactionItem, method: CostBasisMethod = CostBasisMethod.FIFO) =
        useCase.calculateBase(trades.toList(), method)

    private fun assertClose(expected: Double, actual: Double) = assertEquals(expected, actual, 0.0001)

    @Test
    fun `有庫存時同一天先買後賣，賣出先抵當天的買入`() {
        val old = buy(1000, 30.0, day = 1)
        val today = buy(1000, 40.0, day = 4)
        val r = base(old, today, sell(1000, 45.0, day = 4))

        assertClose(45000.0 - 1.0 - 40000.0, r.inventoryMap.getValue("2330").realizedProfit)
        assertEquals(listOf(old.id), r.openLots.getValue("2330").map { it.buyId })   // 舊庫存還在
        assertClose(30000.0, r.inventoryMap.getValue("2330").totalCost)
    }

    @Test
    fun `有庫存時同一天先賣後買 (先輸入賣出) 也算現沖`() {
        val old = buy(1000, 30.0, day = 1)
        val s = sell(1000, 45.0, day = 4)
        val today = buy(1000, 40.0, day = 4)
        val r = base(old, s, today)

        assertClose(45000.0 - 1.0 - 40000.0, r.inventoryMap.getValue("2330").realizedProfit)
        assertEquals(listOf(old.id), r.openLots.getValue("2330").map { it.buyId })
    }

    @Test
    fun `沒有庫存的先賣後買現沖也算得出損益`() {
        val r = base(sell(1000, 45.0, day = 4), buy(1000, 40.0, day = 4))
        val data = r.inventoryMap.getValue("2330")

        assertClose(45000.0 - 1.0 - 40000.0, data.realizedProfit)
        assertClose(0.0, data.shares)
        assertClose(45000.0 - 1.0 - 40000.0, r.totalCashFlow)
    }

    @Test
    fun `賣得比當天買的多，多的部分才扣最早的庫存`() {
        val old = buy(1000, 30.0, day = 1)
        val today = buy(1000, 40.0, day = 4)
        val r = base(old, today, sell(1500, 45.0, day = 4))

        // 1000 股現沖 @40 + 500 股扣舊庫存 @30
        assertClose(1500 * 45.0 - 1.0 - (40000.0 + 15000.0), r.inventoryMap.getValue("2330").realizedProfit)
        val lots = r.openLots.getValue("2330")
        assertEquals(listOf(old.id), lots.map { it.buyId })
        assertClose(500.0, lots.single().shares)
    }

    @Test
    fun `當天買得比賣的多，當天的買入之間照先進先出`() {
        val old = buy(1000, 30.0, day = 1)
        val first = buy(1000, 40.0, day = 4)
        val second = buy(1000, 42.0, day = 4)
        val r = base(old, first, second, sell(1000, 45.0, day = 4))

        assertClose(45000.0 - 1.0 - 40000.0, r.inventoryMap.getValue("2330").realizedProfit)
        assertEquals(listOf(old.id, second.id), r.openLots.getValue("2330").map { it.buyId })
    }

    @Test
    fun `隔天賣出不算現沖，照先進先出扣最早的`() {
        val old = buy(1000, 30.0, day = 1)
        val r = base(old, buy(1000, 40.0, day = 4), sell(1000, 45.0, day = 5))

        assertClose(45000.0 - 1.0 - 30000.0, r.inventoryMap.getValue("2330").realizedProfit)
    }

    @Test
    fun `同一天買別檔股票不會拿來抵`() {
        val old = buy(1000, 30.0, day = 1)
        val other = buy(1000, 40.0, day = 4, symbol = "2317")
        val r = base(old, other, sell(1000, 45.0, day = 4))

        assertClose(45000.0 - 1.0 - 30000.0, r.inventoryMap.getValue("2330").realizedProfit)
        assertEquals(listOf(other.id), r.openLots.getValue("2317").map { it.buyId })
    }

    @Test
    fun `現沖不影響現金流合計`() {
        val trades = arrayOf(
            buy(1000, 30.0, day = 1),
            sell(1000, 45.0, day = 4),
            buy(1000, 40.0, day = 4)
        )
        val r = base(*trades)
        assertClose(-30000.0 + (45000.0 - 1.0) - 40000.0, r.totalCashFlow)
    }

    @Test
    fun `平均成本法不受影響`() {
        val r = base(
            buy(1000, 30.0, day = 1),
            buy(1000, 40.0, day = 4),
            sell(1000, 45.0, day = 4),
            method = CostBasisMethod.AVERAGE_COST
        )
        assertClose(45000.0 - 1.0 - 35000.0, r.inventoryMap.getValue("2330").realizedProfit)
    }

    // ---------- 零股不能現沖 ----------

    @Test
    fun `當天買賣零股不抵銷，賣出照先進先出扣舊庫存`() {
        val old = buy(1000, 30.0, day = 1)
        val today = buy(500, 40.0, day = 4)
        val r = base(old, today, sell(500, 45.0, day = 4))

        assertClose(500 * 45.0 - 1.0 - 500 * 30.0, r.inventoryMap.getValue("2330").realizedProfit)
        val lots = r.openLots.getValue("2330")
        assertEquals(listOf(old.id, today.id), lots.map { it.buyId })
        assertClose(500.0, lots[0].shares)
    }

    @Test
    fun `一張又 500 股：整張現沖，零股照先進先出`() {
        val old = buy(1000, 30.0, day = 1)
        val today = buy(1500, 40.0, day = 4)
        val r = base(old, today, sell(1500, 45.0, day = 4))

        // 1000 股現沖 @40，500 股零股扣舊庫存 @30
        assertClose(1500 * 45.0 - 1.0 - (40000.0 + 15000.0), r.inventoryMap.getValue("2330").realizedProfit)
        val lots = r.openLots.getValue("2330")
        assertEquals(listOf(old.id, today.id), lots.map { it.buyId })
        assertClose(500.0, lots[0].shares)
        assertClose(500.0, lots[1].shares)
    }

    @Test
    fun `當天買一張、分兩次賣零股，不算現沖`() {
        val old = buy(1000, 30.0, day = 1)
        val today = buy(1000, 40.0, day = 4)
        val r = base(old, today, sell(500, 45.0, day = 4), sell(500, 45.0, day = 4))

        assertClose(1000 * 45.0 - 2.0 - 30000.0, r.inventoryMap.getValue("2330").realizedProfit)
        assertEquals(listOf(today.id), r.openLots.getValue("2330").map { it.buyId })
    }

    @Test
    fun `隔天不能再用前一天的現沖額度`() {
        val first = buy(1000, 30.0, day = 4)
        val second = buy(1000, 40.0, day = 5)
        // 第 5 天賣，只能抵第 5 天的買入
        val r = base(first, second, sell(1000, 45.0, day = 5))

        assertClose(45000.0 - 1.0 - 40000.0, r.inventoryMap.getValue("2330").realizedProfit)
        assertEquals(listOf(first.id), r.openLots.getValue("2330").map { it.buyId })
    }
}
