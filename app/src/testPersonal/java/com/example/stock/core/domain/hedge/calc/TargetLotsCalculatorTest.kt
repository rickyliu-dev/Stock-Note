package com.example.stock.core.domain.hedge.calc

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 預期值來自 docs/避險功能架構.md 10.3 */
class TargetLotsCalculatorTest {

    private val targetBp = 3000L

    /** 調整後比例的顯示值：百分比、小數兩位、四捨五入 */
    private fun percent2(ratio: BigDecimal): BigDecimal = HedgeDisplayRounding.ratioToPercent(ratio, decimals = 2)

    @Test
    fun `基礎 1070000 每口 102500 目前 2 口 建議 3 口 調整後 28_74`() {
        val result = TargetLotsCalculator.calculate(1_070_000L, BigDecimal(102_500), currentLots = 2L, targetBp = targetBp)!!

        assertEquals(3L, result.targetLots)
        assertEquals(1L, result.lotsDiff)
        assertEquals(BigDecimal("28.74"), percent2(result.ratioAfter))
    }

    @Test
    fun `基礎 907951 每口 104950 目前 1 口 建議 3 口 調整後 34_68`() {
        val result = TargetLotsCalculator.calculate(907_951L, BigDecimal(104_950), currentLots = 1L, targetBp = targetBp)!!

        assertEquals(3L, result.targetLots)
        assertEquals(2L, result.lotsDiff)
        assertEquals(BigDecimal("34.68"), percent2(result.ratioAfter))
    }

    @Test
    fun `1 口 20 趴與 2 口 40 趴一樣接近時取口數少的`() {
        val result = TargetLotsCalculator.calculate(500_000L, BigDecimal(100_000), currentLots = 0L, targetBp = targetBp)!!

        assertEquals(1L, result.targetLots)
    }

    @Test
    fun `基礎 800000 每口 102500 目前 3 口 建議減為 2 口 調整後 25_63`() {
        val result = TargetLotsCalculator.calculate(800_000L, BigDecimal(102_500), currentLots = 3L, targetBp = targetBp)!!

        assertEquals(2L, result.targetLots)
        assertEquals(-1L, result.lotsDiff)
        assertEquals(BigDecimal("25.63"), percent2(result.ratioAfter))
    }

    @Test
    fun `規模很小時建議 0 口而不是負數`() {
        // 一口就佔基礎 100%，目標 30% 比較接近 0 口
        val result = TargetLotsCalculator.calculate(100_000L, BigDecimal(100_000), currentLots = 1L, targetBp = targetBp)!!

        assertEquals(0L, result.targetLots)
        assertEquals(-1L, result.lotsDiff)
    }

    @Test
    fun `避險基礎為 0 時無法計算`() {
        assertNull(TargetLotsCalculator.calculate(0L, BigDecimal(102_500), currentLots = 0L, targetBp = targetBp))
    }

    @Test
    fun `每口名目為 0 時無法計算`() {
        assertNull(TargetLotsCalculator.calculate(1_070_000L, BigDecimal.ZERO, currentLots = 0L, targetBp = targetBp))
    }
}
