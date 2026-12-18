package com.example.stock.core.domain.asset

import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AssetStaleDatesTest {

    private fun tx(id: Long, type: TransactionType, date: String) = TransactionItem(
        id = id, accountId = 1L, type = type, symbol = "0050", name = "0050",
        price = 100.0, shares = 1000, date = LocalDate.parse(date), fee = 0.0, note = "",
        dividend = 0.0, total = 0.0, participatingShares = 0
    )

    @Test
    fun `沒有改動時不用重算`() {
        assertNull(AssetStaleDates.affectedFrom(emptyList(), null))
    }

    @Test
    fun `改日期時新舊日期取比較早的`() {
        val before = tx(1, TransactionType.BUY, "2026-11-20")
        val after = before.copy(date = LocalDate.parse("2026-10-05"))
        assertEquals(LocalDate.parse("2026-10-05"), AssetStaleDates.affectedFrom(listOf(before, after), null))
        assertEquals(LocalDate.parse("2026-10-05"), AssetStaleDates.affectedFrom(listOf(after, before), null))
    }

    @Test
    fun `改到第一次調整時從帳戶第一筆交易重算`() {
        val adjustment = tx(9, TransactionType.ADJUSTMENT, "2026-11-23")
        val all = listOf(tx(1, TransactionType.BUY, "2025-03-01"), adjustment)
        assertEquals(LocalDate.parse("2025-03-01"), AssetStaleDates.affectedFrom(listOf(adjustment), all))
    }

    @Test
    fun `改到後面的調整只從那天重算`() {
        val first = tx(2, TransactionType.ADJUSTMENT, "2026-11-23")
        val later = tx(9, TransactionType.ADJUSTMENT, "2026-12-10")
        val all = listOf(tx(1, TransactionType.BUY, "2025-03-01"), first, later)
        assertEquals(LocalDate.parse("2026-12-10"), AssetStaleDates.affectedFrom(listOf(later), all))
    }
}
