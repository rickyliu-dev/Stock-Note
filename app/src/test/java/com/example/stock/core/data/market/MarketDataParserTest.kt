package com.example.stock.core.data.market

import com.example.stock.core.domain.market.ExRightType
import com.example.stock.core.domain.market.MarketBoard
import com.example.stock.core.domain.market.MarketDataFormatException
import com.example.stock.core.domain.market.UnsupportedSchemaException
import java.math.BigDecimal
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** 卡 A1：樣本是 2026-11-29 從 GitHub Pages 抓的真實檔案，只留幾檔代號 */
class MarketDataParserTest {

    private fun sample(name: String): String =
        requireNotNull(javaClass.classLoader?.getResource("market/$name")) { "找不到樣本 $name" }
            .readBytes().toString(Charsets.UTF_8)

    private val fields = """["o","h","l","c","ch","v","s"]"""

    private fun closeJson(fields: String, row: String) = """{"date":"2026-11-27","fields":$fields,"q":{"0050":$row}}"""

    @Test
    fun `meta 讀出最新交易日與各資料集日期`() {
        val meta = MarketDataParser.meta(sample("meta.json"))

        assertEquals(LocalDate(2026, 11, 27), meta.lastTradingDay)
        assertEquals(LocalDate(2026, 11, 27), meta.datasets["close"])
    }

    @Test
    fun `schema 是 2 時拒絕 就算其他欄位都不一樣`() {
        assertThrows(UnsupportedSchemaException::class.java) { MarketDataParser.meta("""{"schema":2}""") }
    }

    @Test
    fun `交易日陣列`() {
        assertEquals(
            listOf(LocalDate(2026, 1, 2), LocalDate(2026, 1, 5)),
            MarketDataParser.tradingDays("""["2026-01-02","2026-01-05"]""")
        )
    }

    @Test
    fun `代號一律字串 分得出上市與上櫃`() {
        val symbols = MarketDataParser.symbols(sample("symbols.json"))

        assertEquals(MarketBoard.TSE, symbols.getValue("0050").board)
        assertEquals(MarketBoard.OTC, symbols.getValue("6488").board)
        assertEquals(MarketBoard.OTC, symbols.getValue("00411A").board)
        assertEquals("台積電", symbols.getValue("2330").name)
    }

    @Test
    fun `收盤正常`() {
        val table = MarketDataParser.close(sample("close_2026-11-27.json"))
        val quote = table.quotes.getValue("0050")

        assertEquals(LocalDate(2026, 11, 27), table.date)
        assertEquals(BigDecimal("92.4"), quote.close)
        assertEquals(BigDecimal("-0.45"), quote.change)
        assertEquals(111_385_656L, quote.volume)
        assertFalse(quote.stale)
    }

    @Test
    fun `當天沒成交 s 是 1 開高低是 null 收盤沿用前一天`() {
        val quote = MarketDataParser.close(sample("close_2026-11-27.json")).quotes.getValue("00707R")

        assertTrue(quote.stale)
        assertNull(quote.open)
        assertNull(quote.high)
        assertNull(quote.low)
        assertEquals(BigDecimal("32.25"), quote.close)
    }

    @Test
    fun `收盤是 null 時回傳 null`() {
        val json = closeJson(fields, "[null,null,null,null,null,0,1]")

        assertNull(MarketDataParser.close(json).quotes.getValue("0050").close)
    }

    @Test
    fun `fields 順序調換仍正確`() {
        val json = closeJson("""["s","v","c","ch","l","h","o"]""", "[0,111385656,92.4,-0.45,91.6,93.0,92.8]")

        assertEquals(
            MarketDataParser.close(sample("close_2026-11-27.json")).quotes.getValue("0050"),
            MarketDataParser.close(json).quotes.getValue("0050")
        )
    }

    @Test
    fun `缺少必要欄位 或列的長度不符 丟出例外`() {
        val missing = closeJson("""["o","h","l","ch","v","s"]""", "[1,1,1,0,1,0]")
        val shortRow = closeJson(fields, "[1,1,1]")

        assertThrows(MarketDataFormatException::class.java) { MarketDataParser.close(missing) }
        assertThrows(MarketDataFormatException::class.java) { MarketDataParser.close(shortRow) }
    }

    @Test
    fun `不是 JSON 丟出例外`() {
        assertThrows(MarketDataFormatException::class.java) { MarketDataParser.close("<!DOCTYPE html>") }
    }

    @Test
    fun `價格不經過 Double 位數超過 Double 精度也不變`() {
        val json = closeJson(fields, "[1,1,1,92.12345678901234567890,0,1,0]")

        assertEquals(
            BigDecimal("92.12345678901234567890"),
            MarketDataParser.close(json).quotes.getValue("0050").close
        )
    }

    @Test
    fun `除權息三種類型 金額沒公告時 cash 是 null`() {
        val items = MarketDataParser.exright(sample("exright.json"))

        val cash = items.first { it.symbol == "3033" }
        assertEquals(ExRightType.CASH, cash.type)
        assertEquals(BigDecimal("1.919856"), cash.cash)
        assertNull(items.first { it.type == ExRightType.STOCK }.cash)
        assertTrue(items.any { it.type == ExRightType.BOTH })
        val unannounced = items.first { it.symbol == "00406A" }
        assertEquals(ExRightType.CASH, unannounced.type)
        assertNull(unannounced.cash)
    }
}
