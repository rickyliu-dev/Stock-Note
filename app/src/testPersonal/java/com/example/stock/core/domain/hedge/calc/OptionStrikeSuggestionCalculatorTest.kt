package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.OptionSpreadType
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 建議 SC／SP 點位：指數 × (1 ± 1%)，Call 往上、Put 往下取到 50 點 */
class OptionStrikeSuggestionCalculatorTest {

    private val index = BigDecimal("27936.5")

    @Test
    fun `Call 指數加 1% 往上取到 50 點`() {
        val s = OptionStrikeSuggestionCalculator.suggest(OptionSpreadType.CALL, index, 100L)!!
        assertEquals(BigDecimal("28215.865"), s.targetPrice.stripTrailingZeros())
        assertEquals(28_250L, s.sellStrike)
        assertNull(s.buyStrike)
        assertEquals(50L, s.strikeInterval)
    }

    @Test
    fun `Put 指數減 1% 往下取到 50 點`() {
        val s = OptionStrikeSuggestionCalculator.suggest(OptionSpreadType.PUT, index, 100L)!!
        assertEquals(27_650L, s.sellStrike)
    }

    @Test
    fun `有寬度時 BC 是 SC 加寬度 BP 是 SP 減寬度`() {
        assertEquals(28_300L, OptionStrikeSuggestionCalculator.suggest(OptionSpreadType.CALL, index, 100L, 50L)!!.buyStrike)
        assertEquals(27_550L, OptionStrikeSuggestionCalculator.suggest(OptionSpreadType.PUT, index, 100L, 100L)!!.buyStrike)
    }

    @Test
    fun `剛好是整數倍時不再多跳一格`() {
        val s = OptionStrikeSuggestionCalculator.suggest(OptionSpreadType.CALL, BigDecimal("25000"), 100L)!!
        assertEquals(25_250L, s.sellStrike)
        val p = OptionStrikeSuggestionCalculator.suggest(OptionSpreadType.PUT, BigDecimal("25000"), 100L)!!
        assertEquals(24_750L, p.sellStrike)
    }

    @Test
    fun `間距可以換成 100 點`() {
        val s = OptionStrikeSuggestionCalculator.suggest(OptionSpreadType.CALL, index, 100L, interval = 100L)!!
        assertEquals(28_300L, s.sellStrike)
    }

    @Test
    fun `沒有指數或間距不合理時不建議`() {
        assertNull(OptionStrikeSuggestionCalculator.suggest(OptionSpreadType.CALL, BigDecimal.ZERO, 100L))
        assertNull(OptionStrikeSuggestionCalculator.suggest(OptionSpreadType.CALL, index, 100L, interval = 0L))
    }
}
