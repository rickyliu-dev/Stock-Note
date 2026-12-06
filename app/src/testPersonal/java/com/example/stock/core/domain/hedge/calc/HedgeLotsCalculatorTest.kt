package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.ContractLots
import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.model.FuturesPositionValuation
import com.example.stock.core.domain.hedge.model.FuturesSide
import java.math.BigDecimal
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** 雜項 20：口數只在同一個契約內相減，別的契約的多單另外列出 */
class HedgeLotsCalculatorTest {

    private var nextId = 1L

    private fun valuation(
        code: String,
        side: FuturesSide,
        lots: Long,
        notional: Long,
        month: String = "202612"
    ) = FuturesPositionValuation(
        position = FuturesPosition(
            id = nextId++,
            contractCode = code,
            contractMonth = month,
            side = side,
            lots = lots,
            openDate = LocalDate(2026, 11, 2),
            openPriceTimes100 = 10_250L
        ),
        spec = FuturesContractSpec(code = code, displayName = code, multiplier = 1L),
        price = null,
        notional = notional,
        profit = null
    )

    @Test
    fun `同一個契約的多單會相減`() {
        val positions = listOf(
            valuation("SRF", FuturesSide.SHORT, 3L, 307_500L),
            valuation("SRF", FuturesSide.LONG, 1L, 102_500L)
        )

        assertEquals(2L, HedgeLotsCalculator.netShortLots(positions))
        assertEquals(emptyList<ContractLots>(), HedgeLotsCalculator.unmatchedLongs(positions))
    }

    @Test
    fun `同契約不同月份的多單也相減`() {
        val positions = listOf(
            valuation("SRF", FuturesSide.SHORT, 3L, 307_500L, month = "202612"),
            valuation("SRF", FuturesSide.LONG, 1L, 103_000L, month = "202703")
        )

        assertEquals(2L, HedgeLotsCalculator.netShortLots(positions))
    }

    @Test
    fun `別的契約的多單不減口數 另外列出`() {
        val positions = listOf(
            valuation("MTX", FuturesSide.SHORT, 2L, 2_200_000L),
            valuation("SRF", FuturesSide.LONG, 3L, 307_500L)
        )

        assertEquals(2L, HedgeLotsCalculator.netShortLots(positions))
        assertEquals(listOf(ContractLots("SRF", 3L, 307_500L)), HedgeLotsCalculator.unmatchedLongs(positions))
    }

    @Test
    fun `同契約多單比空單多時 多出來的口數列出且口數是 0`() {
        val positions = listOf(
            valuation("SRF", FuturesSide.SHORT, 1L, 102_500L),
            valuation("SRF", FuturesSide.LONG, 3L, 307_500L)
        )

        assertEquals(0L, HedgeLotsCalculator.netShortLots(positions))
        assertEquals(listOf(ContractLots("SRF", 2L, 205_000L)), HedgeLotsCalculator.unmatchedLongs(positions))
    }

    @Test
    fun `其他淨名目 = 空減多 − 口數 × 每口名目`() {
        // 空小台 2 口 2,200,000、多 SRF 307,500；小台每口 1,100,000
        assertEquals(
            BigDecimal(-307_500),
            HedgeLotsCalculator.otherNetNotional(2_200_000L, 307_500L, 2L, BigDecimal(1_100_000))
        )
    }

    @Test
    fun `只有同一個契約且同價時其他淨名目是 0`() {
        assertEquals(
            0,
            HedgeLotsCalculator.otherNetNotional(307_500L, 102_500L, 2L, BigDecimal(102_500)).signum()
        )
    }
}
