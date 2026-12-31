package com.example.stock.core.domain

import com.example.stock.core.data.TaiwanFinancialCalculator
import com.example.stock.core.domain.model.CostBasisMethod
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import com.example.stock.core.domain.repository.SettingsRepository.TwSettings
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** 台股的現金、成本、損益都和紀錄上的總額一致（2026-12-31 使用者回報現金差 1 元）；除了第一個例子，金額都是編的 */
class RecordedAmountTest {

    private val calculator = TaiwanFinancialCalculator()
    private val useCase = GetStockInventoryUseCase(calculator)
    private var nextId = 1L

    private fun tx(
        type: TransactionType, total: Double, symbol: String = "00685L", price: Double = 0.0, shares: Int = 0,
        fee: Double = 0.0, tax: Double = 0.0, day: Int = 1
    ) = TransactionItem(
        id = nextId++, type = type, symbol = symbol, name = symbol, price = price, shares = shares,
        date = LocalDate(2026, 1, day), fee = fee, tax = tax, note = "", dividend = 0.0, total = total, participatingShares = 0
    )

    private fun calculate(items: List<TransactionItem>, method: CostBasisMethod = CostBasisMethod.AVERAGE_COST) =
        useCase(items, settings = TwSettings(showPreDeduct = false), method = method)

    /** 新增紀錄畫面算出來的樣子 */
    private fun entered(type: TransactionType, price: Double, shares: Int, day: Int, symbol: String = "00685L"): TransactionItem {
        val r = CalculateTransactionUseCase(calculator)(
            CalculateTransactionUseCase.Params(type, price, shares.toDouble(), feeRate = 0.1425, discount = 2.8, minFee = 1.0, symbol = symbol)
        )
        return tx(type, r.finalTotal, symbol, price, shares, r.fee, r.tax, day)
    }

    @Test
    fun `買 382 股 7點8 元之後現金是 97001 成本是 2980`() {
        val r = calculate(
            listOf(
                tx(TransactionType.DEPOSIT, 7_605.0, "CASH", day = 1),
                entered(TransactionType.BUY, 7.8, 382, day = 2)
            )
        )

        assertEquals(97_001.0, r.cashBalance(92_376.0), 0.0)
        assertEquals(2_980.0, r.positions.getValue("00685L").totalCost, 0.0)
        assertEquals(7.8, r.positions.getValue("00685L").avgBuyPrice, 1e-9)
    }

    @Test
    fun `買賣很多次 三種沖銷方式的現金和損益都等於紀錄總額加減`() {
        val items = listOf(
            entered(TransactionType.BUY, 7.83, 383, day = 1),
            entered(TransactionType.BUY, 8.17, 1_211, day = 2),
            entered(TransactionType.SELL, 9.31, 777, day = 3),
            entered(TransactionType.BUY, 9.01, 59, day = 4),
            entered(TransactionType.SELL, 9.47, 876, day = 5)
        )
        val expected = items.sumOf { if (it.type == TransactionType.BUY) -it.total else it.total }

        for (method in CostBasisMethod.entries) {
            val r = calculate(items, method)
            assertEquals(0.0, r.positions.getValue("00685L").shares, 1e-9)
            assertEquals("$method", expected, r.totalCashFlow, 0.0)
            assertEquals("$method", expected, r.totalRealizedProfit, 1e-6)
            assertEquals(expected, useCase.calculateBase(items, method).investmentFlows.sumOf { it.amount }, 0.0)
        }
    }

    @Test
    fun `手動改過的總額照改過的算`() {
        val r = calculate(
            listOf(
                tx(TransactionType.BUY, 2_990.0, price = 7.8, shares = 382, fee = 1.0, day = 1),
                tx(TransactionType.SELL, 3_100.0, price = 8.2, shares = 382, fee = 1.0, tax = 3.0, day = 2)
            )
        )

        assertEquals(110.0, r.totalCashFlow, 0.0)
        assertEquals(110.0, r.totalRealizedProfit, 1e-6)
    }

    @Test
    fun `沒有總額的舊紀錄重算到元 和新增紀錄的算法相同`() {
        val buy = tx(TransactionType.BUY, 0.0, price = 7.8, shares = 382, fee = 1.0, day = 1)
        val sell = tx(TransactionType.SELL, 0.0, price = 8.27, shares = 382, fee = 1.0, day = 2)

        assertEquals(2_980.0, RecordedAmount.paidForBuy(buy), 0.0)
        // 8.27 × 382 = 3,159.14 → 3,159，扣手續費 1、ETF 稅 3（沒記稅金時補算）
        assertEquals(3_155.0, RecordedAmount.receivedFromSell(sell, calculator), 0.0)
        assertEquals(3_154.0, RecordedAmount.receivedFromSell(sell.copy(tax = 4.0), calculator), 0.0)
    }

    @Test
    fun `有總額就不再補算稅金`() {
        val sell = tx(TransactionType.SELL, 3_158.0, price = 8.27, shares = 382, fee = 1.0, tax = 0.0)

        assertEquals(3_158.0, RecordedAmount.receivedFromSell(sell, calculator), 0.0)
    }

    @Test
    fun `以前匯入的總額有小數時去掉小數`() {
        assertEquals(2_980.0, RecordedAmount.paidForBuy(tx(TransactionType.BUY, 2_980.6, price = 7.8, shares = 382, fee = 1.0)), 0.0)
        assertEquals(1_234.0, RecordedAmount.receivedCash(tx(TransactionType.DIVIDEND, 1_234.56)), 0.0)
    }

    @Test
    fun `賣出超過持股時照紀錄的總額入帳 沒有持股時不算`() {
        val r = calculate(
            listOf(
                tx(TransactionType.BUY, 1_001.0, price = 10.0, shares = 100, fee = 1.0, day = 1),
                tx(TransactionType.SELL, 1_648.0, price = 11.0, shares = 150, fee = 1.0, tax = 1.0, day = 2),
                tx(TransactionType.SELL, 548.0, price = 11.0, shares = 50, fee = 1.0, tax = 1.0, day = 3)
            )
        )

        assertEquals(647.0, r.totalCashFlow, 0.0)
        assertEquals(0.0, r.positions.getValue("00685L").shares, 0.0)
        assertEquals(100.0, r.positions.getValue("00685L").sellShares, 0.0)
    }

    @Test
    fun `美股維持小數 不受紀錄總額影響`() {
        val buy = tx(TransactionType.BUY, 1_235.0, "AAPL", price = 123.45, shares = 10, fee = 1.5)
        val sell = tx(TransactionType.SELL, 1_300.0, "AAPL", price = 130.15, shares = 10, fee = 1.5, tax = 0.03)

        assertEquals(1_236.0, RecordedAmount.paidForBuy(buy), 1e-9)
        assertEquals(1_299.97, RecordedAmount.receivedFromSell(sell, calculator), 1e-9)
        assertEquals(12.34, RecordedAmount.receivedCash(tx(TransactionType.DIVIDEND, 12.34, "AAPL")), 0.0)
    }

    @Test
    fun `剛好整數的成交金額不會因為浮點誤差少 1 元`() {
        // 1.14 × 50 在 Double 裡是 56.99999999999999
        assertEquals(57.0, RecordedAmount.toWholeDollar(1.14 * 50), 0.0)
        assertEquals(58.0, entered(TransactionType.BUY, 1.14, 50, day = 1).total, 0.0)
        assertEquals(2_979.0, RecordedAmount.toWholeDollar(2_979.99), 0.0)
    }

    @Test
    fun `上市上櫃後綴的代號也算台股`() {
        assertEquals(2_980.0, RecordedAmount.normalize("0050.TW", 2_980.6), 0.0)
        assertEquals(2_980.0, RecordedAmount.normalize("6488.TWO", 2_980.6), 0.0)
    }
}
