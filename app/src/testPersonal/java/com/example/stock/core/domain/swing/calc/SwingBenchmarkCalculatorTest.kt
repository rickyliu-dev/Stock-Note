package com.example.stock.core.domain.swing.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SwingBenchmarkCalculatorTest {

    @Test
    fun `2026 Q3 的 0050 從 109_35 到 112_40 報酬率 279 bp`() {
        assertEquals(279L, SwingBenchmarkCalculator.returnBp(10_935L, 11_240L))
    }

    @Test
    fun `下跌時是負數`() {
        assertEquals(-1_000L, SwingBenchmarkCalculator.returnBp(10_000L, 9_000L))
    }

    @Test
    fun `缺價格或季初價格不是正數時沒有報酬率`() {
        assertNull(SwingBenchmarkCalculator.returnBp(null, 11_240L))
        assertNull(SwingBenchmarkCalculator.returnBp(10_935L, null))
        assertNull(SwingBenchmarkCalculator.returnBp(0L, 11_240L))
    }
}
