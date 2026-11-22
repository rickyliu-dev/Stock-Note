package com.example.stock.core.domain.hedge.calc

import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 卡 3-6：解析期交所「期貨每日交易行情」。
 * 樣本是 2026-11-21 實際抓到的回應（20261120 的資料），只留下 TX、MTX、TMF、SRF 的列，格式原樣保留（含 BOM、CRLF）。
 */
class TaifexDailyReportParserTest {

    private val sample: String =
        requireNotNull(javaClass.classLoader?.getResource("taifex/daily_market_report_fut.csv")) { "找不到樣本" }
            .readBytes().toString(Charsets.UTF_8)

    private val quotes = TaifexDailyReportParser.parse(sample)

    private fun find(code: String, month: String) = quotes.single { it.quoteCode == code && it.contractMonth == month }

    @Test
    fun `TX 202612 取一般交易時段的結算價 35800`() {
        val tx = find("TX", "202612")

        assertEquals(3_580_000L, tx.priceTimes100)
        assertTrue(tx.isSettlement)
        assertEquals(LocalDate(2026, 11, 20), tx.tradingDate)
    }

    @Test
    fun `SRF 202612 結算價 84_4`() {
        assertEquals(8_440L, find("SRF", "202612").priceTimes100)
    }

    @Test
    fun `盤後交易時段的列不用 每個契約月份只有一筆`() {
        val keys = quotes.map { it.quoteCode to it.contractMonth }

        assertEquals(keys.size, keys.toSet().size)
        // 盤後 TX 202612 的最後成交價是 38107，不應該出現
        assertTrue(quotes.none { it.priceTimes100 == 3_810_700L })
    }

    @Test
    fun `週契約與價差單不用`() {
        assertTrue(quotes.none { it.contractMonth.contains("W") || it.contractMonth.contains("/") })
        assertTrue(quotes.any { it.quoteCode == "MTX" && it.contractMonth == "202612" })
    }

    @Test
    fun `沒有結算價時用最後成交價 並標示不是結算價`() {
        val text = "日期,契約代號,到期月份(週別),最後成交價,結算價,交易時段\n" +
            "20261120,TX,202612,35875,-,一般\n" +
            "20261120,TMF,202612,35883,NULL,一般\n" +
            "20261120,MTX,202612,-,-,一般"

        val result = TaifexDailyReportParser.parse(text)

        assertEquals(listOf("TX", "TMF"), result.map { it.quoteCode })
        assertEquals(3_587_500L, result[0].priceTimes100)
        assertFalse(result[0].isSettlement)
    }

    /** 2026-11-21 晚上同一個網址回的 JSON（同樣是 20261120 的資料，只留 TX、MTX、TMF、SRF） */
    private val jsonQuotes = TaifexDailyReportParser.parse(
        requireNotNull(javaClass.classLoader?.getResource("taifex/daily_market_report_fut.json")) { "找不到 JSON 樣本" }
            .readBytes().toString(Charsets.UTF_8)
    )

    @Test
    fun `JSON 格式 解析結果與 CSV 相同`() {
        val key = { q: com.example.stock.core.domain.hedge.model.TaifexDailyQuote -> q.quoteCode to q.contractMonth }

        assertEquals(quotes.sortedBy { "${it.quoteCode}${it.contractMonth}" }, jsonQuotes.sortedBy { "${it.quoteCode}${it.contractMonth}" })
        assertEquals(8_440L, jsonQuotes.single { key(it) == ("SRF" to "202612") }.priceTimes100)
        assertEquals(3_580_000L, jsonQuotes.single { key(it) == ("TX" to "202612") }.priceTimes100)
    }

    @Test
    fun `JSON 格式 沒有結算價時用最後成交價 盤後與週契約不用`() {
        val text = """[
            {"Date":"20261120","Contract":"TX","ContractMonth(Week)":"202612","Last":"35875","SettlementPrice":"NULL","TradingSession":"一般"},
            {"Date":"20261120","Contract":"TX","ContractMonth(Week)":"202612","Last":"38107","SettlementPrice":"NULL","TradingSession":"盤後"},
            {"Date":"20261120","Contract":"TX","ContractMonth(Week)":"202611W4","Last":"35900","SettlementPrice":"35900","TradingSession":"一般"}
        ]"""

        val result = TaifexDailyReportParser.parse(text)

        assertEquals(1, result.size)
        assertEquals(3_587_500L, result[0].priceTimes100)
        assertFalse(result[0].isSettlement)
    }

    @Test
    fun `JSON 欄位名稱找不到時丟出錯誤`() {
        val error = runCatching { TaifexDailyReportParser.parse("""[{"Date":"20261120","Code":"TX"}]""") }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun `標題欄位找不到時丟出錯誤 不默默回傳空清單`() {
        val error = runCatching { TaifexDailyReportParser.parse("Date,Contract,Last\n20261120,TX,35875") }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
    }
}
