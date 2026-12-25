package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.model.FuturesPositionValuation
import com.example.stock.core.domain.hedge.model.FuturesSide
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** 期貨部位已平倉照平倉日期換頁（2026-12-25）：彙總一頁一年，明細一頁一個月。 */
class FuturesClosedPagingTest {

    private fun closed(id: Long, contractMonth: String, closeDate: String?, lots: Long, open: Long, close: Long, profit: Long) =
        FuturesPositionValuation(
            position = FuturesPosition(
                id = id,
                contractCode = "SRF",
                contractMonth = contractMonth,
                side = FuturesSide.SHORT,
                lots = lots,
                openDate = LocalDate(2026, 11, 2),
                openPriceTimes100 = open,
                closeDate = closeDate?.let { LocalDate.parse(it) },
                closePriceTimes100 = close
            ),
            spec = null,
            price = null,
            notional = null,
            profit = profit
        )

    /** 和畫面一樣，最近平倉的在前；202701 契約跨年平倉 */
    private val rows = listOf(
        closed(4, "202701", "2027-01-05", lots = 1, open = 10_000, close = 9_000, profit = 1_000),
        closed(3, "202701", "2026-12-28", lots = 1, open = 9_800, close = 9_600, profit = 200),
        closed(2, "202701", "2026-12-21", lots = 3, open = 9_400, close = 9_200, profit = 600),
        closed(1, "202612", "2026-11-30", lots = 2, open = 9_500, close = 9_700, profit = -400)
    )
    private val months = FuturesClosedPaging.months(rows)

    private fun page(current: String, byYear: Boolean) =
        FuturesClosedPaging.rowsOf(rows, HedgeMonthPaging.page(months, current, byYear))

    @Test
    fun `月份用平倉日期 不是契約月份 還沒平倉的不算`() {
        assertEquals(listOf("202701", "202612", "202611"), months)
        assertEquals(emptyList<String>(), FuturesClosedPaging.months(listOf(closed(9, "202701", null, 1, 1, 1, 0))))
    }

    @Test
    fun `月份順序不受傳進來的順序影響`() {
        assertEquals(months, FuturesClosedPaging.months(rows.reversed()))
    }

    @Test
    fun `明細只列那個月平倉的 保持原本順序`() {
        assertEquals(listOf(3L, 2L), page("202612", byYear = false).map { it.position.id })
        assertEquals(listOf(1L), page("202611", byYear = false).map { it.position.id })
    }

    @Test
    fun `同一個契約月份跨年平倉 口數 均價 損益各年分開算`() {
        val year2026 = FuturesPositionGrouping.group(page("202612", byYear = true))
        assertEquals(listOf("202701", "202612"), year2026.map { it.contractMonth })
        val january = year2026.first()
        assertEquals(4L, january.lots)
        // (98.00 × 1 + 94.00 × 3) / 4 = 95.00；(96.00 × 1 + 92.00 × 3) / 4 = 93.00
        assertEquals(9_500L, january.avgOpenPriceTimes100)
        assertEquals(9_300L, january.avgClosePriceTimes100)
        assertEquals(800L, january.profit)

        val year2027 = FuturesPositionGrouping.group(page("202701", byYear = true)).single()
        assertEquals(1L, year2027.lots)
        assertEquals(1_000L, year2027.profit)
    }

    @Test
    fun `各年合計加起來等於全部合計`() {
        assertEquals(400L, FuturesPositionGrouping.totalProfit(page("202611", byYear = true)))
        assertEquals(1_000L, FuturesPositionGrouping.totalProfit(page("202701", byYear = true)))
        assertEquals(1_400L, FuturesPositionGrouping.totalProfit(rows))
    }
}
