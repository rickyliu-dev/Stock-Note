package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.HedgeBandStatus
import com.example.stock.core.domain.hedge.model.HedgeRules
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 預期值來自 docs/避險功能架構.md 10.2 */
class HedgeRatioEvaluatorTest {

    private val rules = HedgeRules.DEFAULT

    /** 內部值：比例的百分比，取到小數三位（無條件捨去）方便和表上的 19.158…% 對照 */
    private fun truncatedPercent(ratio: BigDecimal?): BigDecimal =
        ratio!!.movePointRight(2).setScale(3, java.math.RoundingMode.DOWN)

    @Test
    fun `基礎 1070000 空單 205000 比例 19_158 低於區間 顯示 19_2`() {
        val result = HedgeRatioEvaluator.evaluate(205_000L, 1_070_000L, rules)

        assertEquals(HedgeBandStatus.BELOW, result.status)
        assertEquals(BigDecimal("19.158"), truncatedPercent(result.ratio))
        assertEquals(BigDecimal("19.2"), HedgeDisplayRounding.ratioToPercent(result.ratio!!))
    }

    @Test
    fun `基礎 1070000 空單 307500 比例 28_738 區間內 顯示 28_7`() {
        val result = HedgeRatioEvaluator.evaluate(307_500L, 1_070_000L, rules)

        assertEquals(HedgeBandStatus.IN_BAND, result.status)
        assertEquals(BigDecimal("28.738"), truncatedPercent(result.ratio))
        assertEquals(BigDecimal("28.7"), HedgeDisplayRounding.ratioToPercent(result.ratio!!))
    }

    @Test
    fun `基礎 1070000 空單 410000 比例 38_317 高於區間`() {
        val result = HedgeRatioEvaluator.evaluate(410_000L, 1_070_000L, rules)

        assertEquals(HedgeBandStatus.ABOVE, result.status)
        assertEquals(BigDecimal("38.317"), truncatedPercent(result.ratio))
    }

    @Test
    fun `比例剛好 25 趴時算區間內`() {
        assertEquals(HedgeBandStatus.IN_BAND, HedgeRatioEvaluator.evaluate(250_000L, 1_000_000L, rules).status)
    }

    @Test
    fun `比例剛好 35 趴時算區間內`() {
        assertEquals(HedgeBandStatus.IN_BAND, HedgeRatioEvaluator.evaluate(350_000L, 1_000_000L, rules).status)
    }

    @Test
    fun `比例只比 25 趴少 1 元就算低於區間`() {
        assertEquals(HedgeBandStatus.BELOW, HedgeRatioEvaluator.evaluate(249_999L, 1_000_000L, rules).status)
    }

    @Test
    fun `比例只比 35 趴多 1 元就算高於區間`() {
        assertEquals(HedgeBandStatus.ABOVE, HedgeRatioEvaluator.evaluate(350_001L, 1_000_000L, rules).status)
    }

    @Test
    fun `舊案例 基礎 907951 空單 104950 比例 11_558 低於區間 顯示 11_6`() {
        val result = HedgeRatioEvaluator.evaluate(104_950L, 907_951L, rules)

        assertEquals(HedgeBandStatus.BELOW, result.status)
        assertEquals(BigDecimal("11.558"), truncatedPercent(result.ratio))
        assertEquals(BigDecimal("11.6"), HedgeDisplayRounding.ratioToPercent(result.ratio!!))
    }

    @Test
    fun `避險基礎為 0 時狀態為 NO_BASE 且沒有比例`() {
        val result = HedgeRatioEvaluator.evaluate(205_000L, 0L, rules)

        assertEquals(HedgeBandStatus.NO_BASE, result.status)
        assertNull(result.ratio)
    }

    @Test
    fun `淨空單名目為 0 時狀態為 NO_SHORT 比例為 0`() {
        val result = HedgeRatioEvaluator.evaluate(0L, 1_070_000L, rules)

        assertEquals(HedgeBandStatus.NO_SHORT, result.status)
        assertTrue(result.ratio!!.signum() == 0)
    }

    @Test
    fun `區間參數改成 20 到 30 趴後同一組數字的狀態跟著變`() {
        val narrow = rules.copy(lowerBandBp = 2000L, targetBp = 2500L, upperBandBp = 3000L)

        // 33%：預設區間（25–35）內，新區間（20–30）高於
        assertEquals(HedgeBandStatus.IN_BAND, HedgeRatioEvaluator.evaluate(330_000L, 1_000_000L, rules).status)
        assertEquals(HedgeBandStatus.ABOVE, HedgeRatioEvaluator.evaluate(330_000L, 1_000_000L, narrow).status)
    }
}
