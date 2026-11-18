package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.model.FuturesSide
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 預期值來自 docs/任務卡 卡 3-3 的完成條件 */
class FuturesPositionSplitterTest {

    private val closeDate = LocalDate(2026, 11, 20)

    private val threeLots = FuturesPosition(
        id = 7L,
        contractCode = "SRF",
        contractMonth = "202612",
        side = FuturesSide.SHORT,
        lots = 3L,
        openDate = LocalDate(2026, 11, 2),
        openPriceTimes100 = 10_250L,
        openFeeAndTax = 50L,
        note = "第一次再平衡"
    )

    @Test
    fun `3 口進場手續費稅 50 平 1 口 已平倉列 1 口 17 元 剩下列 2 口 33 元`() {
        val split = FuturesPositionSplitter.close(threeLots, closeLots = 1L, closeDate, closePriceTimes100 = 10_000L, closeFeeAndTax = 20L)

        assertEquals(1L, split.closed.lots)
        assertEquals(17L, split.closed.openFeeAndTax)
        assertEquals(closeDate, split.closed.closeDate)
        assertEquals(10_000L, split.closed.closePriceTimes100)
        assertEquals(20L, split.closed.closeFeeAndTax)

        val remaining = split.remaining!!
        assertEquals(2L, remaining.lots)
        assertEquals(33L, remaining.openFeeAndTax)
        assertTrue(remaining.isOpen)
    }

    @Test
    fun `部分平倉時已平倉列沿用原本的 id 剩下列是新的一列 進場資料相同`() {
        val split = FuturesPositionSplitter.close(threeLots, 1L, closeDate, 10_000L, 20L)
        val remaining = split.remaining!!

        assertEquals(7L, split.closed.id)
        assertEquals(0L, remaining.id)
        assertEquals(threeLots.openDate, remaining.openDate)
        assertEquals(threeLots.openPriceTimes100, remaining.openPriceTimes100)
        assertEquals(threeLots.contractMonth, remaining.contractMonth)
        assertEquals(threeLots.note, remaining.note)
    }

    @Test
    fun `全部平倉時不拆列`() {
        val split = FuturesPositionSplitter.close(threeLots, closeLots = 3L, closeDate, 10_000L, 60L)

        assertNull(split.remaining)
        assertEquals(7L, split.closed.id)
        assertEquals(3L, split.closed.lots)
        assertEquals(50L, split.closed.openFeeAndTax)
        assertEquals(60L, split.closed.closeFeeAndTax)
    }

    @Test
    fun `拆列後兩列的進場手續費稅加起來等於原本的金額`() {
        val split = FuturesPositionSplitter.close(threeLots, closeLots = 2L, closeDate, 10_000L, 40L)

        // 50 × 2 ÷ 3 = 33.33 → 33，餘數 17 留在剩下那列
        assertEquals(33L, split.closed.openFeeAndTax)
        assertEquals(17L, split.remaining!!.openFeeAndTax)
    }
}
