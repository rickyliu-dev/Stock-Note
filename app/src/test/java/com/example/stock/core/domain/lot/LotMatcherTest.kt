package com.example.stock.core.domain.lot

import com.example.stock.core.domain.model.CostBasisMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class LotMatcherTest {

    private fun lots() = mutableListOf(
        OpenLot(buyId = 1, shares = 1000.0, unitCost = 100.0),
        OpenLot(buyId = 2, shares = 500.0, unitCost = 120.0),
        OpenLot(buyId = 3, shares = 30.0, unitCost = 130.0)    // 零股
    )

    private fun assertClose(expected: Double, actual: Double) = assertEquals(expected, actual, 0.0001)

    @Test
    fun `每種沖銷方式都有對應的實作`() {
        assertSame(AverageCostLotMatcher, LotMatcher.of(CostBasisMethod.AVERAGE_COST))
        assertSame(FifoLotMatcher, LotMatcher.of(CostBasisMethod.FIFO))
        assertSame(LifoLotMatcher, LotMatcher.of(CostBasisMethod.LIFO))
    }

    // ---------- 先進先出 ----------

    @Test
    fun `先進先出部分賣出只扣最早的一筆`() {
        val l = lots()
        val cost = FifoLotMatcher.consume(l, 400.0)

        assertClose(40000.0, cost)
        assertEquals(listOf(1L, 2L, 3L), l.map { it.buyId })
        assertClose(600.0, l[0].shares)
        assertClose(100.0, l[0].unitCost)
    }

    @Test
    fun `先進先出賣出跨兩筆時第一筆整筆移除`() {
        val l = lots()
        val cost = FifoLotMatcher.consume(l, 1200.0)

        assertClose(1000 * 100.0 + 200 * 120.0, cost)
        assertEquals(listOf(2L, 3L), l.map { it.buyId })
        assertClose(300.0, l[0].shares)
    }

    // ---------- 後進先出 ----------

    @Test
    fun `後進先出先扣最近的零股再扣前一筆`() {
        val l = lots()
        val cost = LifoLotMatcher.consume(l, 100.0)

        assertClose(30 * 130.0 + 70 * 120.0, cost)
        assertEquals(listOf(1L, 2L), l.map { it.buyId })
        assertClose(430.0, l[1].shares)
        assertClose(1000.0, l[0].shares)
    }

    @Test
    fun `後進先出全部賣完清空批次`() {
        val l = lots()
        val cost = LifoLotMatcher.consume(l, 1530.0)

        assertClose(100000.0 + 60000.0 + 3900.0, cost)
        assertTrue(l.isEmpty())
    }

    // ---------- 平均成本 ----------

    @Test
    fun `平均成本每筆按比例扣，每股成本不變`() {
        val l = lots()
        val totalCost = l.sumOf { it.cost }
        val cost = AverageCostLotMatcher.consume(l, 765.0)   // 賣一半

        assertClose(totalCost / 2, cost)                     // 等於 平均成本 × 賣出股數
        assertClose(500.0, l[0].shares)
        assertClose(250.0, l[1].shares)
        assertClose(15.0, l[2].shares)
        assertClose(100.0, l[0].unitCost)
        assertClose(120.0, l[1].unitCost)
    }

    @Test
    fun `平均成本全部賣完清空批次`() {
        val l = lots()
        val totalCost = l.sumOf { it.cost }
        val cost = AverageCostLotMatcher.consume(l, 1530.0)

        assertClose(totalCost, cost)
        assertTrue(l.isEmpty())
    }

    @Test
    fun `賣出 0 股或沒有批次時不扣成本`() {
        for (method in CostBasisMethod.entries) {
            val matcher = LotMatcher.of(method)
            val l = lots()
            assertClose(0.0, matcher.consume(l, 0.0))
            assertEquals(lots(), l)
            assertClose(0.0, matcher.consume(mutableListOf(), 100.0))
        }
    }

    // ---------- 先進先出＋現沖 ----------

    @Test
    fun `現沖先扣同一天的買入，剩下的再扣最早的`() {
        val l = lots()
        // 第 2、3 筆是當天買的
        val cost = consumeDayTradeFirst(l, 600.0) { it.buyId != 1L }

        // 當天 530 股 (500 @120 + 30 @130)，再扣最早那筆 70 股 @100
        assertClose(500 * 120.0 + 30 * 130.0 + 70 * 100.0, cost)
        assertEquals(listOf(1L), l.map { it.buyId })
        assertClose(930.0, l[0].shares)
    }

    @Test
    fun `現沖當天的買入夠扣時不動舊庫存，順序不變`() {
        val l = lots()
        val cost = consumeDayTradeFirst(l, 200.0) { it.buyId == 2L }

        assertClose(200 * 120.0, cost)
        assertEquals(listOf(1L, 2L, 3L), l.map { it.buyId })
        assertClose(1000.0, l[0].shares)
        assertClose(300.0, l[1].shares)
    }

    @Test
    fun `沒有當天的買入就跟一般先進先出一樣`() {
        val a = lots()
        val b = lots()
        val dayTradeCost = consumeDayTradeFirst(a, 1200.0) { false }
        val fifoCost = FifoLotMatcher.consume(b, 1200.0)

        assertClose(fifoCost, dayTradeCost)
        assertEquals(b, a)
    }
}
