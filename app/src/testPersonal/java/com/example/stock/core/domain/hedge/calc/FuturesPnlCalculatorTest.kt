package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.model.FuturesSide
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 預期值來自 docs/任務卡 卡 3-3 的完成條件 */
class FuturesPnlCalculatorTest {

    private val srfMultiplier = 1_000L

    private fun closed(side: FuturesSide, openTimes100: Long, closeTimes100: Long) = FuturesPosition(
        id = 1L,
        contractCode = "SRF",
        contractMonth = "202612",
        side = side,
        lots = 1L,
        openDate = LocalDate(2026, 11, 2),
        openPriceTimes100 = openTimes100,
        openFeeAndTax = 20L,
        closeDate = LocalDate(2026, 11, 20),
        closePriceTimes100 = closeTimes100,
        closeFeeAndTax = 20L
    )

    @Test
    fun `SRF 空 1 口 進 102_50 出 100_00 手續費稅 20 加 20 已實現 2460`() {
        assertEquals(2_460L, FuturesPnlCalculator.realized(closed(FuturesSide.SHORT, 10_250L, 10_000L), srfMultiplier))
    }

    @Test
    fun `SRF 空 1 口 進 102_50 出 105_00 已實現負 2540`() {
        assertEquals(-2_540L, FuturesPnlCalculator.realized(closed(FuturesSide.SHORT, 10_250L, 10_500L), srfMultiplier))
    }

    @Test
    fun `SRF 多 1 口 進 100_00 出 102_50 手續費稅 20 加 20 已實現 2460`() {
        assertEquals(2_460L, FuturesPnlCalculator.realized(closed(FuturesSide.LONG, 10_000L, 10_250L), srfMultiplier))
    }

    @Test
    fun `未平倉的部位沒有已實現損益`() {
        val open = closed(FuturesSide.SHORT, 10_250L, 10_000L)
            .copy(closeDate = null, closePriceTimes100 = null, closeFeeAndTax = null)

        assertNull(FuturesPnlCalculator.realized(open, srfMultiplier))
    }

    @Test
    fun `空單現價下跌時未實現損益為正 且不扣手續費稅`() {
        val open = closed(FuturesSide.SHORT, 10_250L, 10_000L)
            .copy(lots = 2L, closeDate = null, closePriceTimes100 = null, closeFeeAndTax = null)

        // (102.50 − 100.00) × 1,000 × 2 口
        assertEquals(5_000L, FuturesPnlCalculator.unrealized(open, currentPriceTimes100 = 10_000L, multiplier = srfMultiplier))
    }
}
