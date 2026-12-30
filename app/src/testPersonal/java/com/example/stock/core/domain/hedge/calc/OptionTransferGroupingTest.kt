package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.OptionIncomeTransfer
import com.example.stock.core.domain.hedge.model.OptionIncomeTransferKind
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** 可花紀錄照月份分組（2026-12-23）。 */
class OptionTransferGroupingTest {

    private fun transfer(id: Long, date: String, amount: Long) =
        OptionIncomeTransfer(id = id, date = LocalDate.parse(date), kind = OptionIncomeTransferKind.SPEND, amount = amount)

    @Test
    fun `照月份分組 新的在前 各月合計`() {
        val groups = OptionTransferGrouping.group(
            listOf(
                transfer(3, "2026-12-20", 1_000L),
                transfer(2, "2026-12-02", 500L),
                transfer(1, "2026-09-30", 2_000L)
            )
        )
        assertEquals(listOf("202612", "202609"), groups.map { it.month })
        assertEquals(listOf(3L, 2L), groups[0].transfers.map { it.id })
        assertEquals(listOf(1_500L, 2_000L), groups.map { it.spend })
    }

    @Test
    fun `沒有紀錄是空的`() {
        assertEquals(emptyList<OptionTransferMonthGroup>(), OptionTransferGrouping.group(emptyList()))
    }
}
