package com.example.stock.feature.hedge.common

import com.example.stock.core.domain.hedge.model.HedgeInputException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** 卡 57（2026-12-18）：平倉時賣方、買方兩腳損益分開填，加總成淨已實現損益 */
class LegPnlParserTest {

    @Test
    fun `兩腳相加 可以一正一負 也接受千分位與全形負號`() {
        assertEquals(1_350L, HedgeInputParser.legPnlSum("3,950", "-2,600"))
        assertEquals(-1_200L, HedgeInputParser.legPnlSum("−3,000", "1800"))
    }

    @Test
    fun `其中一格空白當 0 舊紀錄只有淨額放賣方欄也能存`() {
        assertEquals(1_950L, HedgeInputParser.legPnlSum("1950", ""))
        assertEquals(-500L, HedgeInputParser.legPnlSum("  ", "-500"))
    }

    @Test
    fun `兩格都空白或格式不對要擋 預覽回 null`() {
        assertThrows(HedgeInputException::class.java) { HedgeInputParser.legPnlSum("", " ") }
        val error = assertThrows(HedgeInputException::class.java) { HedgeInputParser.legPnlSum("12.5", "100") }
        assertEquals("賣方損益要是整數，虧損填負數", error.message)
        assertNull(HedgeInputParser.legPnlSumOrNull("", ""))
        assertNull(HedgeInputParser.legPnlSumOrNull("100", "-"))
        assertEquals(400L, HedgeInputParser.legPnlSumOrNull("500", "-100"))
    }

    @Test
    fun `正負切換`() {
        assertEquals("-2600", HedgeInputParser.flipSign("2600"))
        assertEquals("2600", HedgeInputParser.flipSign("-2600"))
        assertEquals("2600", HedgeInputParser.flipSign("−2600"))
        assertEquals("-2600", HedgeInputParser.flipSign("+2600"))
        assertEquals("-", HedgeInputParser.flipSign(""))
    }
}
