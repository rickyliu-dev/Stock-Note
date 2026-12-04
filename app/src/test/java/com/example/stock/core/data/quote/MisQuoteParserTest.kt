package com.example.stock.core.data.quote

import com.example.stock.core.domain.market.MarketDataFormatException
import com.example.stock.core.domain.quote.LastTradeSource
import java.math.BigDecimal
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** 卡 A4：樣本是 2026-11-29（假日）從 MIS 抓的真實回應，資料日期 2026-11-27 */
class MisQuoteParserTest {

    private val sample = requireNotNull(javaClass.classLoader?.getResource("market/mis_2026-11-27.json"))
        .readBytes().toString(Charsets.UTF_8)

    private fun json(items: String, rtcode: String = "0000") = """{"msgArray":[$items],"rtcode":"$rtcode"}"""

    @Test
    fun `真實回應開頭有換行也能解析 佔位物件被過濾`() {
        assertTrue(sample.first().isWhitespace())

        val quotes = MisQuoteParser.parse(sample).associateBy { it.symbol }

        // 第四個查的是 tse_6488（前綴錯），回的是佔位物件
        assertEquals(setOf("0050", "6488", "00707R"), quotes.keys)
        val quote = quotes.getValue("0050")
        assertEquals(LocalDate(2026, 11, 27), quote.date)
        assertEquals(0, quote.lastPrice!!.compareTo(BigDecimal("92.4")))
        assertEquals(0, quote.previousClose!!.compareTo(BigDecimal("92.85")))
    }

    @Test
    fun `這一刻沒有成交 z 是減號時成交價是 null 昨收照讀`() {
        val quote = MisQuoteParser.parse(sample).first { it.symbol == "00707R" }

        assertNull(quote.lastPrice)
        assertEquals(0, quote.previousClose!!.compareTo(BigDecimal("32.47")))
    }

    @Test
    fun `z 是空白或 0 或沒有這個欄位都當成沒有成交`() {
        listOf(""","z":""""", ""","z":"0.0000"""", "").forEach { z ->
            val quote = MisQuoteParser.parse(json("""{"c":"0050","d":"20261127","y":"92.85"$z}""")).single()
            assertNull(quote.lastPrice)
        }
    }

    @Test
    fun `全部都是佔位物件時回傳空清單`() {
        assertEquals(emptyList<Any>(), MisQuoteParser.parse(json("""{"c":"","z":"-"}""")))
    }

    @Test
    fun `rtcode 不是 0000 或不是 JSON 或日期不對 丟例外`() {
        listOf(
            json("", rtcode = "9999"),
            "<html></html>",
            "",
            """{"rtcode":"0000"}""",
            json("""{"c":"0050","d":"1127","z":"92.4"}""")
        ).forEach { text ->
            assertThrows(text, MarketDataFormatException::class.java) { MisQuoteParser.parse(text) }
        }
    }

    /** 2026-11-30 收盤後 0057 的真實欄位：z 是 "-"，最後一筆成交在 trade */
    private fun withTrade(high: String, low: String, trade: String = "286.7500") = json(
        """{"c":"0057","d":"20261130","z":"-","y":"276.0000","h":"$high","l":"$low","trade":{"t":"13:13:02","v":25,"z":"$trade"}}"""
    )

    private fun lastPrice(text: String) = MisQuoteParser.parse(text).single().lastPrice

    @Test
    fun `z 是減號時用 trade 的成交價`() {
        assertEquals(BigDecimal("286.7500"), lastPrice(withTrade("288.9500", "281.7000")))
    }

    @Test
    fun `trade 不在今天的高低價之間 或今天還沒成交 不採用`() {
        assertNull(lastPrice(withTrade("285.0000", "281.7000")))
        assertNull(lastPrice(withTrade("290.0000", "287.0000")))
        assertNull(lastPrice(withTrade("-", "-")))
        assertNull(lastPrice(withTrade("288.9500", "281.7000", trade = "-")))
    }

    @Test
    fun `z 有值時以 z 為準`() {
        val text = withTrade("288.9500", "281.7000").replace(""""z":"-"""", """"z":"288.0000"""")

        assertEquals(BigDecimal("288.0000"), lastPrice(text))
    }

    /** 2026-12-01 盤中的真實回應（手機取樣），檔名是收到的時間 */
    private fun intraday(time: String, symbol: String) = MisQuoteParser
        .parse(requireNotNull(javaClass.classLoader?.getResource("market/mis_2026-12-01_$time.json")).readText())
        .first { it.symbol == symbol }

    @Test
    fun `盤中樣本 z 是減號時用 trade 的成交價 並讀出買賣第一檔與資料時間`() {
        val quote = intraday("090120", "2330")

        assertEquals(BigDecimal("2280.0000"), quote.lastPrice)
        assertEquals(BigDecimal("2275.0000"), quote.bestBid)
        assertEquals(BigDecimal("2280.0000"), quote.bestAsk)
        assertEquals(1796086850000L, quote.dataTime)
        assertFalse(quote.isTrial)
    }

    @Test
    fun `盤中樣本 只有買賣價 沒有 trade 價差過大 不用中間價`() {
        val quote = intraday("090120", "0057")

        assertNull(quote.lastPrice)
        assertEquals(BigDecimal("272.9500"), quote.bestBid)
        assertEquals(BigDecimal("315.0000"), quote.bestAsk)
        assertNull(quote.midPrice)
    }

    @Test
    fun `盤中樣本 開盤前 ts 是 1 為試撮 沒有成交價也沒有中間價`() {
        val quote = intraday("085607", "2330")

        assertTrue(quote.isTrial)
        assertNull(quote.lastPrice)
        assertNull(quote.midPrice)
    }

    @Test
    fun `盤中樣本 開盤後的試撮 用 trade 的成交價與時間 不用買賣價`() {
        val quote = intraday("090120", "6488")

        assertTrue(quote.isTrial)
        assertEquals(BigDecimal("618.0000"), quote.lastPrice)
        assertEquals("09:00:04", quote.lastPriceTime)
        assertEquals(LastTradeSource.LAST, quote.lastPriceSource)
        assertNull(quote.midPrice)
    }

    @Test
    fun `盤中樣本 z 有值時時間是 t`() {
        val quote = intraday("090012", "2330")

        assertEquals("09:00:10", quote.lastPriceTime)
        assertEquals(LastTradeSource.CURRENT, quote.lastPriceSource)
    }

    @Test
    fun `試撮時的 z 不採用`() {
        val item = """{"c":"0050","d":"20261201","y":"96.9","z":"99.0","ts":"1"}"""

        assertNull(MisQuoteParser.parse(json(item)).single().lastPrice)
    }

    @Test
    fun `盤中樣本 賣方沒有掛單 a 是減號`() {
        val quote = intraday("085607", "6488")

        assertNull(quote.bestAsk)
        assertEquals(BigDecimal("618.0000"), quote.bestBid)
    }

    @Test
    fun `盤中樣本 晚到的回應 tlong 比較小`() {
        val newer = intraday("090012", "2330")
        val late = intraday("090023", "2330")

        assertTrue(late.isOlderThan(newer))
        assertFalse(newer.isOlderThan(late))
        assertFalse(newer.isOlderThan(newer))
    }
}
