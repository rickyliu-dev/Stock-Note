package com.example.stock.core.domain

import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class HoldingDaysCalculatorTest {

    private val today = LocalDate(2026, 11, 20)
    private var nextId = 1L

    private fun tx(type: TransactionType, date: LocalDate, shares: Int) = TransactionItem(
        id = nextId++,
        accountId = 1L,
        type = type,
        symbol = "2880",
        name = "華南金",
        price = 30.0,
        shares = shares,
        date = date,
        fee = 0.0,
        tax = 0.0,
        note = "",
        dividend = 0.0,
        total = 0.0,
        participatingShares = 0
    )

    private fun days(vararg trades: TransactionItem) =
        HoldingDaysCalculator.holdingDays(trades.toList(), today)

    @Test
    fun `從第一筆買進算到今天`() {
        assertEquals(
            10,
            days(tx(TransactionType.BUY, LocalDate(2026, 11, 10), 1000))
        )
    }

    @Test
    fun `之後加碼不影響起算日`() {
        assertEquals(
            1005,
            days(
                tx(TransactionType.BUY, LocalDate(2024, 2, 19), 1),
                tx(TransactionType.BUY, LocalDate(2026, 8, 13), 1000)
            )
        )
    }

    @Test
    fun `部分賣出不影響起算日`() {
        assertEquals(
            19,
            days(
                tx(TransactionType.BUY, LocalDate(2026, 11, 1), 1000),
                tx(TransactionType.SELL, LocalDate(2026, 11, 5), 400)
            )
        )
    }

    @Test
    fun `全部賣光後再買從新的買進日重新起算`() {
        assertEquals(
            5,
            days(
                tx(TransactionType.BUY, LocalDate(2026, 1, 1), 1000),
                tx(TransactionType.SELL, LocalDate(2026, 6, 1), 1000),
                tx(TransactionType.BUY, LocalDate(2026, 11, 15), 500)
            )
        )
    }

    @Test
    fun `目前沒有持股時為 0`() {
        assertEquals(
            0,
            days(
                tx(TransactionType.BUY, LocalDate(2026, 1, 1), 1000),
                tx(TransactionType.SELL, LocalDate(2026, 6, 1), 1000)
            )
        )
    }

    @Test
    fun `交易順序打亂時依日期計算`() {
        assertEquals(
            5,
            days(
                tx(TransactionType.BUY, LocalDate(2026, 11, 15), 500),
                tx(TransactionType.SELL, LocalDate(2026, 6, 1), 1000),
                tx(TransactionType.BUY, LocalDate(2026, 1, 1), 1000)
            )
        )
    }

    @Test
    fun `股票股利與股息不會重新起算`() {
        assertEquals(
            19,
            days(
                tx(TransactionType.BUY, LocalDate(2026, 11, 1), 1000),
                tx(TransactionType.DIVIDEND, LocalDate(2026, 11, 8), 0),
                tx(TransactionType.STOCK_DIVIDEND, LocalDate(2026, 11, 10), 50)
            )
        )
    }
}
