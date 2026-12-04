package com.example.stock.core.domain.market

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class MarketPriceConverterTest {

    private fun times100(text: String) = MarketPriceConverter.toTimes100(BigDecimal(text))

    @Test
    fun `轉成 Times100 四捨五入用 HALF_UP`() {
        assertEquals(9240L, times100("92.4"))
        assertEquals(101L, times100("1.005"))
        assertEquals(100L, times100("1.0049"))
        assertEquals(-45L, times100("-0.45"))
        assertEquals(-101L, times100("-1.005"))
    }

    @Test
    fun `轉成 Double 給核心使用`() {
        assertEquals(92.4, MarketPriceConverter.toDouble(BigDecimal("92.4")), 0.0)
    }
}
