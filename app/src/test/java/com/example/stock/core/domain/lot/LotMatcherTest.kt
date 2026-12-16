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
    fun `現沖先扣同一天整張的買入，剩下的再扣最早的`() {
        val l = mutableListOf(
            OpenLot(buyId = 1, shares = 1000.0, unitCost = 100.0),   // 舊庫存
            OpenLot(buyId = 2, shares = 2000.0, unitCost = 120.0)    // 當天買
        )
        val capacity = mutableMapOf(2L to 2000.0)
        val cost = consumeDayTradeFirst(l, 2500.0, dayTradeLimit = 2000.0, dayTradeCapacity = capacity)

        // 2000 股現沖 @120，零股 500 股照先進先出扣舊庫存 @100
        assertClose(2000 * 120.0 + 500 * 100.0, cost)
        assertEquals(listOf(1L), l.map { it.buyId })
        assertClose(500.0, l[0].shares)
        assertClose(0.0, capacity.getValue(2L))
    }

    @Test
    fun `當天的零股買入不能現沖`() {
        val l = mutableListOf(
            OpenLot(buyId = 1, shares = 1000.0, unitCost = 100.0),
            OpenLot(buyId = 2, shares = 1500.0, unitCost = 120.0)    // 當天買 1 張又 500 股
        )
        val capacity = mutableMapOf(2L to 1000.0)
        val cost = consumeDayTradeFirst(l, 2000.0, dayTradeLimit = 2000.0, dayTradeCapacity = capacity)

        // 只有 1000 股能現沖 @120，另外 1000 股扣最早的 @100
        assertClose(1000 * 120.0 + 1000 * 100.0, cost)
        assertEquals(listOf(2L), l.map { it.buyId })
        assertClose(500.0, l[0].shares)
    }

    @Test
    fun `沒有當天的買入就跟一般先進先出一樣`() {
        val a = lots()
        val b = lots()
        val dayTradeCost = consumeDayTradeFirst(a, 1200.0, dayTradeLimit = 1000.0, dayTradeCapacity = mutableMapOf())
        val fifoCost = FifoLotMatcher.consume(b, 1200.0)

        assertClose(fifoCost, dayTradeCost)
        assertEquals(b, a)
    }

    @Test
    fun `整張股數只算整張的部分`() {
        assertClose(0.0, boardLotShares(999.0))
        assertClose(1000.0, boardLotShares(1500.0))
        assertClose(3000.0, boardLotShares(3000.0))
    }
}
