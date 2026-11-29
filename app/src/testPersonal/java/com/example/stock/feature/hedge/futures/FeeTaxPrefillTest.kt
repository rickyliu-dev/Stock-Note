package com.example.stock.feature.hedge.futures

import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeInputParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 卡 31：對話框自動帶入手續費與期交稅，使用者改過的欄位不再被覆蓋 */
class FeeTaxPrefillTest {

    private val srf = FuturesContractSpec(code = "SRF", displayName = "小型 0050 期貨", multiplier = 1_000L, feePerLot = 25L)

    @Test
    fun `輸入口數與價格後算出手續費與稅`() {
        val suggestion = FeeTaxSuggestion.of(srf, "3", "84.4")

        assertEquals(75L, suggestion.fee)
        assertEquals(5L, suggestion.tax)
        assertEquals(80L, suggestion.total)
    }

    @Test
    fun `還沒輸入價格時只帶手續費 口數不合法或沒有契約時都不帶`() {
        assertEquals(75L, FeeTaxSuggestion.of(srf, "3", "").fee)
        assertNull(FeeTaxSuggestion.of(srf, "3", "").tax)
        assertNull(FeeTaxSuggestion.of(srf, "", "84.4").fee)
        assertNull(FeeTaxSuggestion.of(null, "3", "84.4").fee)
    }

    @Test
    fun `沒改過的欄位跟著建議值變 改過之後不再覆蓋`() {
        var tax = FeeTaxField().suggest(5L)
        assertEquals("5", tax.text)

        tax = tax.suggest(6L)
        assertEquals("6", tax.text)

        tax = tax.typed("4")
        tax = tax.suggest(7L)
        assertEquals("4", tax.text)
        assertTrue(tax.edited)
    }

    @Test
    fun `算不出建議值時保留目前的文字`() {
        assertEquals("5", FeeTaxField("5").suggest(null).text)
    }

    @Test
    fun `稅率輸入 0_002 存成百萬分之 20 顯示回 0_002`() {
        assertEquals(20L, HedgeInputParser.percentToPpm("0.002", "期交稅率"))
        assertEquals("0.002", HedgeFormat.ppmAsPercent(20L))
        assertTrue(runCatching { HedgeInputParser.percentToPpm("0.00001", "期交稅率") }.isFailure)
    }
}
