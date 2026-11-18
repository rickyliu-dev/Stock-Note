package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.FuturesExposure
import com.example.stock.core.domain.hedge.model.FuturesSide
import com.example.stock.core.domain.hedge.model.HedgeBandStatus
import com.example.stock.core.domain.hedge.model.HedgeRules
import org.junit.Assert.assertEquals
import org.junit.Test

/** 預期值來自 docs/避險功能架構.md 10.2 */
class ShortNotionalCalculatorTest {

    private fun srf(side: FuturesSide, lots: Long, priceTimes100: Long = 10_250L) =
        FuturesExposure(side = side, lots = lots, priceTimes100 = priceTimes100, multiplier = 1_000L)

    @Test
    fun `空 2 口 SRF 現價 102_50 名目為 205000`() {
        val result = ShortNotionalCalculator.calculate(listOf(srf(FuturesSide.SHORT, 2L)))

        assertEquals(205_000L, result.net)
    }

    @Test
    fun `空 1 口微台現價 44700 名目為 447000`() {
        val tmf = FuturesExposure(FuturesSide.SHORT, lots = 1L, priceTimes100 = 4_470_000L, multiplier = 10L)

        assertEquals(447_000L, ShortNotionalCalculator.calculate(listOf(tmf)).net)
    }

    @Test
    fun `空 3 口多 1 口時用淨額 205000`() {
        val result = ShortNotionalCalculator.calculate(
            listOf(srf(FuturesSide.SHORT, 3L), srf(FuturesSide.LONG, 1L))
        )

        assertEquals(307_500L, result.grossShort)
        assertEquals(102_500L, result.grossLong)
        assertEquals(205_000L, result.net)
    }

    @Test
    fun `多單大於空單時淨額當作 0 且狀態為 NO_SHORT`() {
        val result = ShortNotionalCalculator.calculate(
            listOf(srf(FuturesSide.SHORT, 1L), srf(FuturesSide.LONG, 2L))
        )

        assertEquals(0L, result.net)
        assertEquals(
            HedgeBandStatus.NO_SHORT,
            HedgeRatioEvaluator.evaluate(result.net, baseValue = 1_070_000L, rules = HedgeRules.DEFAULT).status
        )
    }

    @Test
    fun `沒有任何部位時名目為 0`() {
        val result = ShortNotionalCalculator.calculate(emptyList())

        assertEquals(0L, result.grossShort)
        assertEquals(0L, result.grossLong)
        assertEquals(0L, result.net)
    }
}
