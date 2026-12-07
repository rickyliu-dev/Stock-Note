package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.TaifexMisSession
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 雜項 24 第二段：期交所 MIS 回應（2026-12-07 21:26 實測樣本） */
class TaifexMisParserTest {

    private val today = LocalDate(2026, 12, 7)

    private fun sample(name: String): String =
        requireNotNull(javaClass.classLoader?.getResource("taifex/$name")).readBytes().toString(Charsets.UTF_8)

    @Test
    fun `日盤收盤後 月契約取當天結算價 現貨與指數跳過`() {
        val quotes = TaifexMisParser.parse(sample("mis_mt0_TXF_20261207.json"), "TXF", TaifexMisSession.DAY, today)

        val dec = quotes.single { it.contractMonth == "202612" }
        assertEquals(3_891_100L, dec.priceTimes100)
        assertTrue(dec.isSettlement)
        assertEquals(LocalDateTime(2026, 12, 7, 13, 45), dec.quoteTime)
        assertTrue(quotes.any { it.contractMonth == "202701" })
        assertTrue(quotes.all { it.misCode == "TXF" })
    }

    @Test
    fun `夜盤取成交價與時間`() {
        val quotes = TaifexMisParser.parse(sample("mis_mt1_TXF_20261207.json"), "TXF", TaifexMisSession.NIGHT, today)

        val dec = quotes.single { it.contractMonth == "202612" }
        assertEquals(3_872_300L, dec.priceTimes100)
        assertFalse(dec.isSettlement)
        assertEquals(LocalDateTime(2026, 12, 7, 21, 26, 0), dec.quoteTime)
    }

    @Test
    fun `0050 期貨 NYF 也能解析 iNAV 與現貨跳過`() {
        val quotes = TaifexMisParser.parse(sample("mis_mt0_NYF_20261207.json"), "NYF", TaifexMisSession.DAY, today)

        assertEquals(9_160L, quotes.single { it.contractMonth == "202612" }.priceTimes100)
    }

    @Test
    fun `日盤的代號不會被當成夜盤`() {
        assertTrue(TaifexMisParser.parse(sample("mis_mt0_TXF_20261207.json"), "TXF", TaifexMisSession.NIGHT, today).isEmpty())
    }

    @Test
    fun `週契約與別的商品跳過`() {
        // MX2L6 是小台週契約；查 MXF 時不能算進來
        val json = """{"RtCode":"0","RtData":{"QuoteList":[
            {"SymbolID":"MX2L6-F","CLastPrice":"38864.00","SettlementPrice":"","CDate":"20261207","CTime":"134234"},
            {"SymbolID":"MXFL6-F","CLastPrice":"38897.00","SettlementPrice":"","CDate":"20261207","CTime":"134459"}]}}"""

        val quotes = TaifexMisParser.parse(json, "MXF", TaifexMisSession.DAY, today)

        assertEquals(listOf("202612"), quotes.map { it.contractMonth })
        assertEquals(3_889_700L, quotes.single().priceTimes100)
        assertFalse(quotes.single().isSettlement)
    }

    @Test
    fun `夜盤過了午夜 日期加一天`() {
        val json = """{"RtCode":"0","RtData":{"QuoteList":[
            {"SymbolID":"TXFL6-M","CLastPrice":"38700.00","SettlementPrice":"","CDate":"20261207","CTime":"013000"}]}}"""

        val quote = TaifexMisParser.parse(json, "TXF", TaifexMisSession.NIGHT, today).single()

        assertEquals(LocalDateTime(2026, 12, 8, 1, 30, 0), quote.quoteTime)
        assertEquals(LocalDate(2026, 12, 7), quote.tradingDate)
    }

    @Test
    fun `RtCode 不是 0 或格式錯誤時回傳空清單`() {
        assertTrue(TaifexMisParser.parse("""{"RtCode":"2","RtMsg":"","RtData":null}""", "TXF", TaifexMisSession.DAY, today).isEmpty())
        assertTrue(TaifexMisParser.parse("<html>維護中</html>", "TXF", TaifexMisSession.DAY, today).isEmpty())
    }

    @Test
    fun `月份字母與年份個位數換成 yyyyMM`() {
        assertEquals("202612", TaifexMisParser.contractMonth('L', '6', today))
        assertEquals("202701", TaifexMisParser.contractMonth('A', '7', today))
        // 2029 年底看到 0 年份 → 2030
        assertEquals("203001", TaifexMisParser.contractMonth('A', '0', LocalDate(2029, 12, 1)))
    }
}
