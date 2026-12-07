package com.example.stock.feature.home.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 雜項 17：走勢圖觸控位置 → 第幾個點 */
class ChartPointLocatorTest {

    @Test
    fun `取最接近的點 中間以四捨五入決定`() {
        // 5 個點、寬 400：點在 0、100、200、300、400
        assertEquals(0, ChartPointLocator.nearestIndex(49f, 400f, 5))
        assertEquals(1, ChartPointLocator.nearestIndex(51f, 400f, 5))
        assertEquals(3, ChartPointLocator.nearestIndex(310f, 400f, 5))
    }

    @Test
    fun `超出左右邊界時取第一個或最後一個`() {
        assertEquals(0, ChartPointLocator.nearestIndex(-30f, 400f, 5))
        assertEquals(4, ChartPointLocator.nearestIndex(450f, 400f, 5))
    }

    @Test
    fun `只有一個點或寬度是 0 時取第一個 沒有點時 null`() {
        assertEquals(0, ChartPointLocator.nearestIndex(200f, 400f, 1))
        assertEquals(0, ChartPointLocator.nearestIndex(10f, 0f, 5))
        assertNull(ChartPointLocator.nearestIndex(10f, 400f, 0))
    }
}
