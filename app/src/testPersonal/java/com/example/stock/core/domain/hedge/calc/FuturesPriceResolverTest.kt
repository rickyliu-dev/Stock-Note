package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.model.FuturesPriceSource
import com.example.stock.core.domain.hedge.model.FuturesSide
import com.example.stock.core.domain.hedge.model.ResolvedFuturesPrice
import java.math.BigDecimal
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** 預期值來自 docs/避險功能架構.md 10.2「現價取用」 */
class FuturesPriceResolverTest {

    @Test
    fun `有手動現價時優先用手動現價`() {
        val result = FuturesPriceResolver.resolve(
            manualPriceTimes100 = 10_180L,
            proxyPrice = BigDecimal("103.00"),
            openPriceTimes100 = 10_250L
        )

        assertEquals(ResolvedFuturesPrice(10_180L, FuturesPriceSource.MANUAL), result)
    }

    @Test
    fun `沒有手動現價但 0050 報價 103_00 時用 103_00`() {
        val result = FuturesPriceResolver.resolve(
            manualPriceTimes100 = null,
            proxyPrice = BigDecimal("103.00"),
            openPriceTimes100 = 10_250L
        )

        assertEquals(ResolvedFuturesPrice(10_300L, FuturesPriceSource.PROXY), result)
    }

    @Test
    fun `沒有手動現價也沒有報價時用進場價 102_50 且未實現損益為 0`() {
        val result = FuturesPriceResolver.resolve(
            manualPriceTimes100 = null,
            proxyPrice = null,
            openPriceTimes100 = 10_250L
        )

        assertEquals(ResolvedFuturesPrice(10_250L, FuturesPriceSource.OPEN_PRICE), result)

        val position = FuturesPosition(
            contractCode = "SRF",
            contractMonth = "202612",
            side = FuturesSide.SHORT,
            lots = 2L,
            openDate = LocalDate(2026, 11, 2),
            openPriceTimes100 = 10_250L,
            openFeeAndTax = 40L
        )
        assertEquals(0L, FuturesPnlCalculator.unrealized(position, result.priceTimes100, multiplier = 1_000L))
    }

    @Test
    fun `手動現價是 0 時視為沒有輸入`() {
        val result = FuturesPriceResolver.resolve(
            manualPriceTimes100 = 0L,
            proxyPrice = BigDecimal("103.00"),
            openPriceTimes100 = 10_250L
        )

        assertEquals(FuturesPriceSource.PROXY, result.source)
    }
}
