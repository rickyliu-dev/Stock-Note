package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.model.OptionSpreadRow
import com.example.stock.core.domain.hedge.model.OptionSpreadType
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** 已平倉彙總（2026-12-16）：照結算月份分組，合計組數與已實現損益，月份新的在前。 */
class OptionClosedGroupingTest {

    private fun closed(
        id: Long,
        expiry: LocalDate?,
        close: LocalDate,
        sets: Long,
        pnl: Long?
    ): OptionSpreadRow {
        val spread = OptionSpread(
            id = id,
            openDate = LocalDate(2026, 11, 1),
            type = OptionSpreadType.CALL,
            sellStrike = 37_800L,
            buyStrike = 37_850L,
            sets = sets,
            premiumTimes100 = 1_200L,
            closeDate = close,
            realizedPnl = pnl,
            expiryDate = expiry
        )
        return OptionSpreadRow(spread, OptionSpreadCalculator.figures(spread, 50L))
    }

    @Test
    fun `結算月份用結算日 沒有結算日改用出場日`() {
        assertEquals("202612", OptionClosedGrouping.settlementMonth(closed(1, LocalDate(2026, 12, 16), LocalDate(2026, 11, 30), 1, 0).spread))
        assertEquals("202611", OptionClosedGrouping.settlementMonth(closed(2, null, LocalDate(2026, 11, 30), 1, 0).spread))
    }

    @Test
    fun `同月份合計組數和損益 月份新的在前`() {
        val rows = listOf(
            closed(1, LocalDate(2026, 11, 18), LocalDate(2026, 11, 18), 1, 600L),
            closed(2, LocalDate(2026, 12, 16), LocalDate(2026, 12, 16), 1, 557L),
            closed(3, LocalDate(2026, 11, 25), LocalDate(2026, 11, 20), 2, -1_900L)
        )
        val groups = OptionClosedGrouping.group(rows)
        assertEquals(listOf("202612", "202611"), groups.map { it.month })
        assertEquals(1L, groups[0].sets)
        assertEquals(557L, groups[0].realizedPnl)
        assertEquals(listOf(1L, 3L), groups[1].rows.map { it.spread.id })
        assertEquals(3L, groups[1].sets)
        assertEquals(-1_300L, groups[1].realizedPnl)
    }

    @Test
    fun `還沒填損益的算 0`() {
        val rows = listOf(
            closed(1, LocalDate(2026, 12, 16), LocalDate(2026, 12, 16), 1, null),
            closed(2, LocalDate(2026, 12, 16), LocalDate(2026, 12, 16), 1, 557L)
        )
        assertEquals(557L, OptionClosedGrouping.totalPnl(rows))
        assertEquals(557L, OptionClosedGrouping.group(rows).single().realizedPnl)
    }
}
