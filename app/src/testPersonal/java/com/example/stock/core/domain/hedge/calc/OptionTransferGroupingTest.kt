package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.OptionIncomeTransfer
import com.example.stock.core.domain.hedge.model.OptionIncomeTransferKind
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** 可花／買回紀錄照月份分組（2026-12-23）。 */
class OptionTransferGroupingTest {

    private fun transfer(id: Long, date: String, kind: OptionIncomeTransferKind, amount: Long) =
        OptionIncomeTransfer(id = id, date = LocalDate.parse(date), kind = kind, amount = amount)

    @Test
    fun `照月份分組 新的在前 可花和買回分開合計`() {
        val groups = OptionTransferGrouping.group(
            listOf(
                transfer(4, "2026-12-23", OptionIncomeTransferKind.BUY_BACK, 5_362L),
                transfer(3, "2026-12-20", OptionIncomeTransferKind.SPEND, 1_000L),
                transfer(2, "2026-12-02", OptionIncomeTransferKind.SPEND, 500L),
                transfer(1, "2026-09-30", OptionIncomeTransferKind.BUY_BACK, 2_000L)
            )
        )
        assertEquals(listOf("202612", "202609"), groups.map { it.month })
        assertEquals(listOf(4L, 3L, 2L), groups[0].transfers.map { it.id })
        assertEquals(1_500L, groups[0].spend)
        assertEquals(5_362L, groups[0].buyBack)
        assertEquals(0L, groups[1].spend)
        assertEquals(2_000L, groups[1].buyBack)
    }

    @Test
    fun `沒有紀錄是空的`() {
        assertEquals(emptyList<OptionTransferMonthGroup>(), OptionTransferGrouping.group(emptyList()))
    }
}
