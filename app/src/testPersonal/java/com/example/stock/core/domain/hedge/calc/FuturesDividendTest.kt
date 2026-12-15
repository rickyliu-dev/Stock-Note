package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.model.FuturesSide
import java.math.BigDecimal
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 2026-12-15 期貨除息：小型0050 配 0.6，期交所除息當天從空方權益數扣 0.6 × 1000 = 600，
 * 期貨價格也同時掉 0.6。用價差算的空單損益會多算 600，要扣回才跟對帳單一致。
 */
class FuturesDividendTest {

    private fun srf(side: FuturesSide, lots: Long = 1L, dividend: Long = 0L) = FuturesPosition(
        id = 1L,
        contractCode = "SRF",
        contractMonth = "202601",
        side = side,
        lots = lots,
        openDate = LocalDate(2026, 12, 1),
        openPriceTimes100 = 6_000L,
        openFeeAndTax = 20L,
        closeDate = LocalDate(2027, 1, 21),
        closePriceTimes100 = 5_940L,
        closeFeeAndTax = 20L,
        dividendAdjustment = dividend
    )

    @Test
    fun `每股配息 0_6 乘數 1000 一口 是 600`() {
        assertEquals(600L, FuturesPnlCalculator.dividendAdjustment(BigDecimal("0.6"), 1_000L, 1L))
        assertEquals(1_800L, FuturesPnlCalculator.dividendAdjustment(BigDecimal("0.6"), 1_000L, 3L))
    }

    @Test
    fun `空單 價格只因除息掉 0_6 扣回除息後 只剩手續費稅`() {
        // 價差 60 → 600 元，扣手續費稅 40、扣除息 600
        assertEquals(-40L, FuturesPnlCalculator.realized(srf(FuturesSide.SHORT, dividend = 600L), 1_000L))
    }

    @Test
    fun `多單 除息金額加回`() {
        assertEquals(-40L, FuturesPnlCalculator.realized(srf(FuturesSide.LONG, dividend = 600L), 1_000L))
    }

    @Test
    fun `未實現損益也含除息調整`() {
        val open = srf(FuturesSide.SHORT, dividend = 600L).copy(closeDate = null, closePriceTimes100 = null, closeFeeAndTax = null)
        assertEquals(0L, FuturesPnlCalculator.unrealized(open, currentPriceTimes100 = 5_940L, multiplier = 1_000L))
    }

    @Test
    fun `部分平倉 除息調整照口數分攤`() {
        val open = srf(FuturesSide.SHORT, lots = 3L, dividend = 1_800L)
            .copy(closeDate = null, closePriceTimes100 = null, closeFeeAndTax = null)
        val split = FuturesPositionSplitter.close(open, 1L, LocalDate(2027, 1, 5), 5_900L, 20L)
        assertEquals(600L, split.closed.dividendAdjustment)
        assertEquals(1_200L, split.remaining!!.dividendAdjustment)
        assertEquals(600L, FuturesPositionSplitter.portion(open, 1L).dividendAdjustment)
    }
}
