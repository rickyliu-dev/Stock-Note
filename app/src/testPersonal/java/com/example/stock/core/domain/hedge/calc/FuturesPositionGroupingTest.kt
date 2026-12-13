package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.model.FuturesPositionValuation
import com.example.stock.core.domain.hedge.model.FuturesSide
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 期貨部位頁「彙總」（雜項 28） */
class FuturesPositionGroupingTest {

    private fun valuation(
        id: Long,
        code: String = "SRF",
        month: String = "202612",
        side: FuturesSide = FuturesSide.SHORT,
        lots: Long = 1L,
        open: Long,
        close: Long? = null,
        profit: Long? = 0L
    ) = FuturesPositionValuation(
        position = FuturesPosition(
            id = id,
            contractCode = code,
            contractMonth = month,
            side = side,
            lots = lots,
            openDate = LocalDate(2026, 12, 1),
            openPriceTimes100 = open,
            closeDate = close?.let { LocalDate(2026, 12, 10) },
            closePriceTimes100 = close
        ),
        spec = null,
        price = null,
        notional = null,
        profit = profit
    )

    @Test
    fun `同契約月份多空合成一列 價格依口數加權平均`() {
        // 96.25 和 95.60 各 1 口 → 2 口 @ 95.93（95.925 四捨五入）
        val groups = FuturesPositionGrouping.group(
            listOf(
                valuation(1, open = 9625, profit = 1000),
                valuation(2, open = 9560, profit = -500)
            )
        )
        assertEquals(1, groups.size)
        val group = groups.single()
        assertEquals(2L, group.lots)
        assertEquals(9593L, group.avgOpenPriceTimes100)
        assertEquals(500L, group.profit)
        assertNull(group.avgClosePriceTimes100)
        assertEquals(listOf(1L, 2L), group.members.map { it.position.id })
    }

    @Test
    fun `口數不同時照口數加權`() {
        // (100.00 × 3 + 104.00 × 1) / 4 = 101.00
        val group = FuturesPositionGrouping.group(
            listOf(
                valuation(1, lots = 3, open = 10000),
                valuation(2, lots = 1, open = 10400)
            )
        ).single()
        assertEquals(4L, group.lots)
        assertEquals(10100L, group.avgOpenPriceTimes100)
    }

    @Test
    fun `不同月份或不同多空分開 順序照第一次出現`() {
        val groups = FuturesPositionGrouping.group(
            listOf(
                valuation(1, month = "202612", open = 9600),
                valuation(2, month = "202701", open = 9700),
                valuation(3, month = "202612", side = FuturesSide.LONG, open = 9650),
                valuation(4, month = "202612", open = 9500)
            )
        )
        assertEquals(3, groups.size)
        assertEquals(listOf("202612", "202701", "202612"), groups.map { it.contractMonth })
        assertEquals(listOf(FuturesSide.SHORT, FuturesSide.SHORT, FuturesSide.LONG), groups.map { it.side })
        assertEquals(listOf(1L, 4L), groups[0].members.map { it.position.id })
    }

    @Test
    fun `已平倉的出場價也加權平均`() {
        val group = FuturesPositionGrouping.group(
            listOf(
                valuation(1, open = 9625, close = 9500),
                valuation(2, open = 9560, close = 9401)
            )
        ).single()
        // (95.00 + 94.01) / 2 = 94.505 → 94.51
        assertEquals(9451L, group.avgClosePriceTimes100)
    }

    @Test
    fun `有一筆算不出損益 這組損益就是 null 合計跳過它`() {
        val list = listOf(
            valuation(1, open = 9625, profit = 1000),
            valuation(2, open = 9560, profit = null),
            valuation(3, code = "TXF", open = 2300000, profit = -200)
        )
        val groups = FuturesPositionGrouping.group(list)
        assertNull(groups.first { it.contractCode == "SRF" }.profit)
        assertEquals(-200L, groups.first { it.contractCode == "TXF" }.profit)
        assertEquals(800L, FuturesPositionGrouping.totalProfit(list))
        assertTrue(FuturesPositionGrouping.hasUncomputable(list))
        assertFalse(FuturesPositionGrouping.hasUncomputable(list.filter { it.profit != null }))
    }
}
