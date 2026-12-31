package com.example.stock.core.data.hedge

import com.example.stock.core.data.TaiwanFinancialCalculator
import com.example.stock.core.domain.hedge.model.SpotTradeType
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import java.math.BigDecimal
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 卡 55：核心交易轉成期間買賣的金額（和核心算現金用同一個金額；使用者 2026-12-31 改成直接用紀錄的總額） */
class CoreSpotTradeMapperTest {

    private val calculator = TaiwanFinancialCalculator()

    private fun item(type: TransactionType, price: Double = 0.0, shares: Int = 0, fee: Double = 0.0, tax: Double = 0.0, total: Double = 0.0) =
        TransactionItem(
            id = 1L, accountId = 1L, type = type, symbol = "2330", name = "台積電", price = price, shares = shares,
            date = LocalDate(2026, 12, 5), fee = fee, tax = tax, note = "", dividend = 0.0, total = total, participatingShares = 0
        )

    @Test
    fun `買進直接用紀錄的總額`() {
        val trade = CoreSpotTradeMapper.toSpotTrade(item(TransactionType.BUY, price = 7.8, shares = 382, fee = 1.0, total = 2_980.0), "TWD", calculator)!!

        assertEquals(SpotTradeType.BUY, trade.type)
        assertEquals(0, BigDecimal(2_980).compareTo(trade.amount))
    }

    @Test
    fun `買進沒有總額時用成交金額加手續費`() {
        val trade = CoreSpotTradeMapper.toSpotTrade(item(TransactionType.BUY, price = 100.0, shares = 1_000, fee = 142.0), "TWD", calculator)!!

        assertEquals(0, BigDecimal(100_142).compareTo(trade.amount))
    }

    @Test
    fun `賣出 成交金額扣手續費與稅`() {
        val trade = CoreSpotTradeMapper.toSpotTrade(item(TransactionType.SELL, price = 100.0, shares = 1_000, fee = 142.0, tax = 300.0), "TWD", calculator)!!

        assertEquals(0, BigDecimal(99_558).compareTo(trade.amount))
    }

    @Test
    fun `賣出舊資料稅是 0 時用目前公式補算`() {
        // 一般股票證交稅 0.3%：100,000 × 0.3% = 300
        val trade = CoreSpotTradeMapper.toSpotTrade(item(TransactionType.SELL, price = 100.0, shares = 1_000, fee = 142.0), "TWD", calculator)!!

        assertEquals(0, BigDecimal(99_558).compareTo(trade.amount))
    }

    @Test
    fun `減資用 total 算賣出`() {
        val trade = CoreSpotTradeMapper.toSpotTrade(item(TransactionType.CAPITAL_REDUCTION, total = 5_000.0), "TWD", calculator)!!

        assertEquals(SpotTradeType.CAPITAL_REDUCTION, trade.type)
        assertEquals(0, BigDecimal(5_000).compareTo(trade.amount))
    }

    @Test
    fun `現金股息 股票股利 分割 入金 出金不算買賣`() {
        listOf(
            TransactionType.DIVIDEND, TransactionType.STOCK_DIVIDEND, TransactionType.SPLIT,
            TransactionType.DEPOSIT, TransactionType.WITHDRAW, TransactionType.ADJUSTMENT
        ).forEach { type ->
            assertNull(CoreSpotTradeMapper.toSpotTrade(item(type, total = 3_000.0), "TWD", calculator))
        }
    }
}
