package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import org.junit.Assert.assertEquals
import org.junit.Test

/** 卡 31：期貨手續費與期交稅的預設值 */
class FuturesFeeCalculatorTest {

    private val srf = FuturesContractSpec(code = "SRF", displayName = "小型 0050 期貨", multiplier = 1_000L, feePerLot = 25L)

    @Test
    fun `SRF 3 口 84_40 期交稅 5_064 四捨五入成 5 元`() {
        assertEquals(5L, FuturesFeeCalculator.tax(8_440L, 3L, srf))
    }

    @Test
    fun `手續費 等於 每口手續費 乘 口數`() {
        assertEquals(75L, FuturesFeeCalculator.fee(3L, srf))
    }

    @Test
    fun `預設稅率是十萬分之二 改了稅率跟著變`() {
        assertEquals(20L, srf.taxRatePpm)
        // 84.40 × 1,000 × 3 × 0.0001 = 25.32
        assertEquals(25L, FuturesFeeCalculator.tax(8_440L, 3L, srf.copy(taxRatePpm = 100L)))
    }

    @Test
    fun `每口手續費沒設定時帶入 0`() {
        assertEquals(0L, FuturesFeeCalculator.fee(3L, srf.copy(feePerLot = 0L)))
    }

    @Test
    fun `大台 1 口 35800 點 期交稅 143 元`() {
        // 35,800 × 200 × 0.00002 = 143.2
        val tx = FuturesContractSpec(code = "TX", displayName = "大台", multiplier = 200L)
        assertEquals(143L, FuturesFeeCalculator.tax(3_580_000L, 1L, tx))
    }
}
