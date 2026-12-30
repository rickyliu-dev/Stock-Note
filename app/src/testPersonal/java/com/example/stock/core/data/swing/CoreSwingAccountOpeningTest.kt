package com.example.stock.core.data.swing

import com.example.stock.core.data.TaiwanFinancialCalculator
import com.example.stock.core.domain.GetStockInventoryUseCase
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import com.example.stock.core.domain.swing.model.SwingAccountOpening
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 帳戶從哪天、用多少錢開始（2026-12-30）；開戶的錢不管記在哪裡都只算一次。數字都是編的 */
class CoreSwingAccountOpeningTest {

    private val inventory = GetStockInventoryUseCase(TaiwanFinancialCalculator())
    private val firstDay = LocalDate(2027, 1, 4)

    private fun tx(id: Long, date: LocalDate, type: TransactionType, total: Double, shares: Int = 0, price: Double = 0.0) = TransactionItem(
        id = id, accountId = 9L, type = type, symbol = if (shares > 0) "0000" else "", name = "", price = price, shares = shares,
        date = date, fee = 0.0, tax = 0.0, note = "", dividend = 0.0, total = total, participatingShares = 0
    )

    private fun opening(initialBalance: Double, vararg items: TransactionItem) =
        CoreSwingAccountOpening.of(initialBalance, items.toList()) { inventory.calculateBase(it) }

    @Test
    fun `用入金開戶 起點是 0 入金算在新投入資金`() {
        assertEquals(SwingAccountOpening(firstDay, 0L), opening(0.0, tx(1, firstDay, TransactionType.DEPOSIT, 100_000.0)))
    }

    @Test
    fun `用初始餘額開戶 第一筆是買進`() {
        assertEquals(
            SwingAccountOpening(LocalDate(2027, 1, 6), 100_000L),
            opening(100_000.0, tx(1, LocalDate(2027, 1, 6), TransactionType.BUY, 30_000.0, shares = 1_000, price = 30.0))
        )
    }

    @Test
    fun `用調整直接設成開戶的錢 也當成起點`() {
        assertEquals(SwingAccountOpening(firstDay, 100_000L), opening(0.0, tx(1, firstDay, TransactionType.ADJUSTMENT, 100_000.0)))
    }

    @Test
    fun `先記買進再把餘額調整成實際數字 加回買進的錢`() {
        assertEquals(
            SwingAccountOpening(firstDay, 100_000L),
            opening(
                0.0,
                tx(1, firstDay, TransactionType.BUY, 30_000.0, shares = 1_000, price = 30.0),
                tx(2, LocalDate(2027, 1, 8), TransactionType.ADJUSTMENT, 70_000.0)
            )
        )
    }

    @Test
    fun `入金以後或之後的季才調整 不算開戶的錢`() {
        val later = LocalDate(2027, 5, 3)
        assertEquals(
            SwingAccountOpening(firstDay, 0L),
            opening(0.0, tx(1, firstDay, TransactionType.DEPOSIT, 100_000.0), tx(2, LocalDate(2027, 2, 1), TransactionType.ADJUSTMENT, 99_000.0))
        )
        assertEquals(
            SwingAccountOpening(firstDay, 0L),
            opening(
                0.0,
                tx(1, firstDay, TransactionType.BUY, 30_000.0, shares = 1_000, price = 30.0),
                tx(2, later, TransactionType.ADJUSTMENT, 70_000.0)
            )
        )
    }

    @Test
    fun `還沒有交易時是 null`() {
        assertNull(opening(100_000.0))
    }
}
