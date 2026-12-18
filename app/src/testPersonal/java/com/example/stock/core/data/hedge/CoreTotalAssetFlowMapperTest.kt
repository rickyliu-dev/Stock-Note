package com.example.stock.core.data.hedge

import com.example.stock.core.data.TaiwanFinancialCalculator
import com.example.stock.core.domain.GetStockInventoryUseCase
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import com.example.stock.core.domain.totalasset.TotalAssetFlowKind
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** 從核心交易整理各帳戶的入出金（2026-12-18） */
class CoreTotalAssetFlowMapperTest {

    private val useCase = GetStockInventoryUseCase(TaiwanFinancialCalculator())
    private var nextId = 1L

    private fun tx(type: TransactionType, day: Int, total: Double = 0.0, price: Double = 0.0, shares: Int = 0) =
        TransactionItem(
            id = nextId++, accountId = 7L, type = type, symbol = if (shares > 0) "0050" else "",
            name = "", price = price, shares = shares, date = LocalDate(2026, 12, day), fee = 0.0,
            note = "", dividend = 0.0, total = total, participatingShares = 0
        )

    private fun flows(cashManaged: Boolean, initial: Double, vararg trades: TransactionItem) =
        CoreTotalAssetFlowMapper.flows(7L, cashManaged, initial, trades.toList()) { useCase.calculateBase(it) }

    @Test
    fun `有現金管理：入金加、出金減，買股不算`() {
        val result = flows(
            true, 0.0,
            tx(TransactionType.DEPOSIT, 1, total = 50_000.0),
            tx(TransactionType.BUY, 2, price = 100.0, shares = 100),
            tx(TransactionType.WITHDRAW, 3, total = 8_000.0)
        )
        assertEquals(listOf(50_000L, -8_000L), result.map { it.amount })
        assertEquals(setOf(TotalAssetFlowKind.CASH), result.map { it.kind }.toSet())
        assertEquals(setOf(7L), result.map { it.accountId }.toSet())
    }

    @Test
    fun `調整算改掉的差額`() {
        // 初始 10,000，入金 5,000，買股 10,000 → 調整前 5,000；調整成 30,000 → 差額 +25,000
        val result = flows(
            true, 10_000.0,
            tx(TransactionType.DEPOSIT, 1, total = 5_000.0),
            tx(TransactionType.BUY, 2, price = 100.0, shares = 100),
            tx(TransactionType.ADJUSTMENT, 3, total = 30_000.0),
            tx(TransactionType.ADJUSTMENT, 4, total = 30_000.0) // 沒變，不列
        )
        assertEquals(listOf(5_000L, 25_000L), result.map { it.amount })
        assertEquals(TotalAssetFlowKind.ADJUSTMENT, result[1].kind)
    }

    @Test
    fun `沒開現金管理：買股的錢從外面來，賣出拿出去`() {
        val result = flows(
            false, 0.0,
            tx(TransactionType.DEPOSIT, 1, total = 99_999.0), // 沒開現金管理，入金不算
            tx(TransactionType.BUY, 2, price = 100.0, shares = 100),
            tx(TransactionType.SELL, 3, price = 120.0, shares = 50)
        )
        assertEquals(TotalAssetFlowKind.NO_CASH_TRADE, result.first().kind)
        assertEquals(10_000L, result[0].amount)
        // 賣出實收 = 6,000 − 稅（ETF 0.1% = 6）
        assertEquals(-5_994L, result[1].amount)
    }
}
