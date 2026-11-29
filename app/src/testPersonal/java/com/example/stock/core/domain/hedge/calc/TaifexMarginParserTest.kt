package com.example.stock.core.domain.hedge.calc

import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 卡 30：解析期交所保證金一覽表。樣本是 2026-11-22 實際抓到的回應（資料日期 20261120），只留會用到的列與幾列不相干的。
 */
class TaifexMarginParserTest {

    private fun sample(name: String): String =
        requireNotNull(javaClass.classLoader?.getResource("taifex/$name")) { "找不到樣本 $name" }
            .readBytes().toString(Charsets.UTF_8)

    @Test
    fun `股票期貨 ETF 表 SRF 原始保證金 8700 NYF 87000`() {
        val margins = TaifexMarginParser.parse(sample("margin_ssf_etf.json")).associateBy { it.contract }

        assertEquals(8_700L, margins.getValue("SRF").initialMargin)
        assertEquals(87_000L, margins.getValue("NYF").initialMargin)
        assertEquals(LocalDate(2026, 11, 20), margins.getValue("SRF").date)
    }

    @Test
    fun `指數期貨表用中文名稱 透過對照表找到 TX MTX TMF`() {
        val margins = TaifexMarginParser.parse(sample("margin_index.json")).associateBy { it.contract }
        fun of(code: String) = margins.getValue(TaifexIndexFuturesNames.nameOf(code)!!).initialMargin

        assertEquals(701_000L, of("TX"))
        assertEquals(175_250L, of("MTX"))
        assertEquals(35_050L, of("TMF"))
        assertNull(TaifexIndexFuturesNames.nameOf("SRF"))
    }

    @Test
    fun `一般個股期貨表只有比例沒有金額 找不到原始保證金欄位時丟出錯誤`() {
        // 2026-11-22 實測：SingleStockFuturesMargining 只有 InitialMarginRate（例如 20.25%），所以不用這張表
        val error = runCatching { TaifexMarginParser.parse(sample("margin_ssf.json")) }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun `CSV 格式也接受 0 或不是數字的保證金略過`() {
        val text = "﻿Contract,InitialMargin,Date\nSRF,8700,20261120\nXXX,0,20261120\nYYY,-,20261120"

        val result = TaifexMarginParser.parse(text)

        assertEquals(1, result.size)
        assertEquals(8_700L, result.single().initialMargin)
    }

    @Test
    fun `找不到必要欄位時丟出錯誤 不默默回傳空清單`() {
        val error = runCatching { TaifexMarginParser.parse("""[{"Code":"SRF","Margin":"8700"}]""") }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
    }
}
