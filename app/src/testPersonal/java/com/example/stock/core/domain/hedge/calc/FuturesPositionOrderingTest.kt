package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.model.FuturesPositionValuation
import com.example.stock.core.domain.hedge.model.FuturesPriceSource
import com.example.stock.core.domain.hedge.model.FuturesSide
import com.example.stock.core.domain.hedge.model.ResolvedFuturesPrice
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** 2026-12-15 Ricky：期貨部位照合約價值小到大：小型0050、微台、小台、大台 */
class FuturesPositionOrderingTest {

    private val specs = FuturesContractSpec.DEFAULTS.associateBy { it.code }

    private fun valuation(id: Long, code: String, priceTimes100: Long) = FuturesPositionValuation(
        position = FuturesPosition(
            id = id,
            contractCode = code,
            contractMonth = "202612",
            side = FuturesSide.SHORT,
            lots = 1L,
            openDate = LocalDate(2026, 12, 1),
            openPriceTimes100 = priceTimes100
        ),
        spec = specs[code],
        price = ResolvedFuturesPrice(priceTimes100, FuturesPriceSource.AUTO),
        notional = null,
        profit = null
    )

    @Test
    fun `小型0050 微台 小台 大台`() {
        val sorted = FuturesPositionOrdering.byContractValue(
            listOf(
                valuation(1L, "TX", 2_800_000L),
                valuation(2L, "MTX", 2_800_000L),
                valuation(3L, "SRF", 6_000L),
                valuation(4L, "TMF", 2_800_000L)
            )
        )
        assertEquals(listOf("SRF", "TMF", "MTX", "TX"), sorted.map { it.position.contractCode })
    }

    @Test
    fun `找不到契約設定的排最後`() {
        val unknown = valuation(9L, "XYZ", 1L).copy(spec = null)
        val sorted = FuturesPositionOrdering.byContractValue(listOf(unknown, valuation(1L, "TX", 2_800_000L)))
        assertEquals(listOf("TX", "XYZ"), sorted.map { it.position.contractCode })
    }
}
