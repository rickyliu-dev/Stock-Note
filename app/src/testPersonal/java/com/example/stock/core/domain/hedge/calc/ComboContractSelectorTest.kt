package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.ComboPriceSource
import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.model.FuturesPositionValuation
import com.example.stock.core.domain.hedge.model.FuturesPriceSource
import com.example.stock.core.domain.hedge.model.FuturesQuote
import com.example.stock.core.domain.hedge.model.FuturesSide
import com.example.stock.core.domain.hedge.model.ResolvedFuturesPrice
import java.math.BigDecimal
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 雜項 23：組合建議每個契約的價格來源 */
class ComboContractSelectorTest {

    private val today = LocalDate(2026, 12, 7)
    private val srf = FuturesContractSpec(code = "SRF", displayName = "小型 0050 期貨", multiplier = 1_000L, proxySymbol = "0050", originalMarginPerLot = 8_700L)
    private val tmf = FuturesContractSpec(code = "TMF", displayName = "微台", multiplier = 10L)
    private val mtx = FuturesContractSpec(code = "MTX", displayName = "小台", multiplier = 50L)
    private var nextId = 1L

    private fun valuation(code: String, side: FuturesSide, lots: Long, month: String, priceTimes100: Long) =
        FuturesPositionValuation(
            position = FuturesPosition(
                id = nextId++,
                contractCode = code,
                contractMonth = month,
                side = side,
                lots = lots,
                openDate = LocalDate(2026, 11, 2),
                openPriceTimes100 = priceTimes100
            ),
            spec = null,
            price = ResolvedFuturesPrice(priceTimes100, FuturesPriceSource.MANUAL),
            notional = null,
            profit = null
        )

    private fun quote(code: String, month: String, priceTimes100: Long) = FuturesQuote(
        contractCode = code,
        contractMonth = month,
        priceTimes100 = priceTimes100,
        isSettlement = true,
        tradingDate = LocalDate(2026, 12, 4),
        fetchedAt = Instant.parse("2026-12-05T01:00:00Z")
    )

    @Test
    fun `有空單時用月份最遠那筆空單的現價 口數是全部空單`() {
        val positions = listOf(
            valuation("SRF", FuturesSide.SHORT, 2L, "202612", 9_605L),
            valuation("SRF", FuturesSide.SHORT, 1L, "202701", 9_700L)
        )

        val result = ComboContractSelector.select(positions, listOf(srf), emptyList(), emptyMap(), today).single()

        assertEquals(0, BigDecimal(97_000).compareTo(result.notionalPerLot))
        assertEquals(3L, result.heldShortLots)
        assertEquals(ComboPriceSource.POSITION, result.priceSource)
        assertEquals("202701", result.priceMonth)
        assertEquals(8_700L, result.marginPerLot)
    }

    @Test
    fun `只有多單時用多單的現價 持有空單是 0`() {
        val positions = listOf(valuation("TMF", FuturesSide.LONG, 1L, "202612", 2_200_000L))

        val result = ComboContractSelector.select(positions, listOf(tmf), emptyList(), emptyMap(), today).single()

        assertEquals(0, BigDecimal(220_000).compareTo(result.notionalPerLot))
        assertEquals(0L, result.heldShortLots)
    }

    @Test
    fun `沒有部位時用近月價格 已過結算日的月份不算`() {
        val quotes = listOf(
            quote("MTX", "202611", 2_150_000L), // 11/18 已結算
            quote("MTX", "202701", 2_210_000L),
            quote("MTX", "202612", 2_200_000L)
        )

        val result = ComboContractSelector.select(emptyList(), listOf(mtx), quotes, emptyMap(), today).single()

        assertEquals(0, BigDecimal(1_100_000).compareTo(result.notionalPerLot))
        assertEquals(ComboPriceSource.NEAR_MONTH, result.priceSource)
        assertEquals("202612", result.priceMonth)
    }

    @Test
    fun `沒有部位也沒有近月價格時用 proxy 概估`() {
        val result = ComboContractSelector.select(
            emptyList(), listOf(srf), emptyList(), mapOf("0050" to BigDecimal("96.4")), today
        ).single()

        assertEquals(0, BigDecimal(96_400).compareTo(result.notionalPerLot))
        assertEquals(ComboPriceSource.PROXY, result.priceSource)
        assertNull(result.priceMonth)
    }

    @Test
    fun `完全沒有價格的契約不列入`() {
        assertEquals(emptyList<Any>(), ComboContractSelector.select(emptyList(), listOf(tmf, mtx), emptyList(), emptyMap(), today))
    }
}
