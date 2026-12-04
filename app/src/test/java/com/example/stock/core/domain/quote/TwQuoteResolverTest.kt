package com.example.stock.core.domain.quote

import com.example.stock.core.domain.market.DailyClose
import java.math.BigDecimal
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TwQuoteResolverTest {

    private fun mis(last: String?, previousClose: String?) =
        MisQuote("0050", LocalDate(2026, 11, 30), last?.let(::BigDecimal), previousClose?.let(::BigDecimal))

    private fun close(close: String?, change: String?) =
        DailyClose(null, null, null, close?.let(::BigDecimal), change?.let(::BigDecimal), 1L, false)

    @Test
    fun `沒有成交 保留既有的快取 不用昨收蓋掉`() {
        val today = PriceQuote(99.0, 9.0, 10.0)
        val previousDay = PriceQuote(90.0, 2.0, 2.27)

        assertEquals(today, TwQuoteResolver.fromMis(mis(null, "90"), null, today))
        assertEquals(previousDay, TwQuoteResolver.fromMis(mis(null, "90"), null, previousDay))
    }

    @Test
    fun `快取是 0 時當成沒有快取`() {
        assertEquals(PriceQuote(90.0, 0.0, 0.0), TwQuoteResolver.fromMis(mis(null, "90"), null, PriceQuote(0.0, 0.0, 0.0)))
    }

    @Test
    fun `快取是昨收的平盤時 一有成交價就更新`() {
        val flat = PriceQuote(2180.0, 0.0, 0.0)

        assertEquals(2280.0, TwQuoteResolver.fromMis(mis("2280", "2180"), null, flat)!!.price, 0.0)
        assertEquals(100.0, TwQuoteResolver.fromMis(mis(null, "2180"), BigDecimal("2280"), flat)!!.change, 0.0)
    }

    @Test
    fun `沒有成交也沒有快取 用昨收 連昨收都沒有就是 null`() {
        assertEquals(PriceQuote(90.0, 0.0, 0.0), TwQuoteResolver.fromMis(mis(null, "90"), null, null))
        assertNull(TwQuoteResolver.fromMis(mis(null, null), null, null))
    }

    @Test
    fun `沒有昨收時漲跌是 0`() {
        assertEquals(PriceQuote(99.0, 0.0, 0.0), TwQuoteResolver.fromMis(mis("99", null), null, null))
    }

    @Test
    fun `收盤 除權息當天不比價漲跌是 0 沒有收盤是 null`() {
        assertEquals(PriceQuote(99.0, 9.0, 10.0), TwQuoteResolver.fromClose(close("99", "9")))
        assertEquals(PriceQuote(99.0, 0.0, 0.0), TwQuoteResolver.fromClose(close("99", null)))
        assertNull(TwQuoteResolver.fromClose(close(null, null)))
    }

    @Test
    fun `從代號分辨台股`() {
        listOf("0050", "2330", "00411A", "00707R", "020001").forEach { assertTrue(it, TwSymbol.isTw(it)) }
        listOf("AAPL", "BRK.B", "BTC-USD", "CASH", "", "0050.TW").forEach { assertFalse(it, TwSymbol.isTw(it)) }
    }

    private fun book(bid: String?, ask: String?, trial: Boolean = false, last: String? = null) =
        mis(last, "90").copy(bestBid = bid?.let(::BigDecimal), bestAsk = ask?.let(::BigDecimal), isTrial = trial)

    private val saved = PriceQuote(95.0, 5.0, 5.56)

    @Test
    fun `沒有成交 買賣中間價優先於上一次的成交價`() {
        assertEquals(99.0, TwQuoteResolver.fromMis(book("98.5", "99.5"), BigDecimal("97"), saved)!!.price, 0.0)
        assertEquals(9.0, TwQuoteResolver.fromMis(book("98.5", "99.5"), null, null)!!.change, 0.0)
    }

    @Test
    fun `有成交價時不用買賣中間價`() {
        assertEquals(96.0, TwQuoteResolver.fromMis(book("98.5", "99.5", last = "96"), null, saved)!!.price, 0.0)
    }

    @Test
    fun `只有一邊的報價 或買價高於賣價 不算中間價`() {
        listOf(book("98.5", null), book(null, "99.5"), book("99.5", "98.5")).forEach {
            assertEquals(97.0, TwQuoteResolver.fromMis(it, BigDecimal("97"), saved)!!.price, 0.0)
        }
    }

    @Test
    fun `試撮時買賣價不採用 沒有成交就保留原價`() {
        val trial = book("98.5", "99.5", trial = true)

        assertEquals(saved, TwQuoteResolver.fromMis(trial, null, saved))
        assertEquals(PriceQuote(90.0, 0.0, 0.0), TwQuoteResolver.fromMis(trial, null, null))
    }

    @Test
    fun `試撮時有當天最後一筆成交 照樣採用`() {
        assertEquals(99.0, TwQuoteResolver.fromMis(book("98.5", "99.5", trial = true, last = "99"), null, saved)!!.price, 0.0)
    }

    @Test
    fun `價差剛好百分之二 用中間價 超過就不用`() {
        assertEquals(100.0, TwQuoteResolver.fromMis(book("99", "101"), BigDecimal("97"), saved)!!.price, 0.0)
        assertEquals(97.0, TwQuoteResolver.fromMis(book("99", "101.01"), BigDecimal("97"), saved)!!.price, 0.0)
    }

    private val date = LocalDate(2026, 11, 30)

    private fun origin(quote: MisQuote, lastTrade: LastTrade? = null, cached: PriceQuote? = null) =
        TwQuoteResolver.resolveMis(quote.copy(lastPriceTime = "10:00:05"), lastTrade, cached)!!.origin

    @Test
    fun `來源與時間 依實際採用的價格`() {
        val current = mis("99", "90")
        val remembered = LastTrade(date, BigDecimal("97"), null, "09:30:00", LastTradeSource.CURRENT)

        assertEquals(QuoteOrigin(99.0, QuoteSource.TRADE, date, "10:00:05"), origin(current))
        assertEquals(
            QuoteOrigin(99.0, QuoteSource.LAST_TRADE, date, "10:00:05"),
            origin(current.copy(lastPriceSource = LastTradeSource.LAST))
        )
        assertEquals(QuoteOrigin(99.0, QuoteSource.MID, date, "10:00:05"), origin(book("98.5", "99.5"), remembered))
        assertEquals(QuoteOrigin(97.0, QuoteSource.LAST_TRADE, date, "09:30:00"), origin(mis(null, "90"), remembered, saved))
        assertEquals(QuoteOrigin(95.0, QuoteSource.KEPT), origin(mis(null, "90"), cached = saved))
        assertEquals(QuoteOrigin(90.0, QuoteSource.PREVIOUS_CLOSE, date, "10:00:05"), origin(mis(null, "90")))
    }

    @Test
    fun `試撮時來源帶試撮 保留的價格也帶`() {
        val trial = book("98.5", "99.5", trial = true)

        assertEquals(QuoteOrigin(95.0, QuoteSource.KEPT, isTrial = true), origin(trial, cached = saved))
    }

    @Test
    fun `收盤的來源帶收盤的日期`() {
        assertEquals(
            QuoteOrigin(99.0, QuoteSource.CLOSE, date),
            TwQuoteResolver.resolveClose(close("99", "9"), date)!!.origin
        )
    }

    @Test
    fun `快取就是昨收時 每一輪都標昨收`() {
        val first = TwQuoteResolver.resolveMis(mis(null, "90"), null, null)!!

        assertEquals(first, TwQuoteResolver.resolveMis(mis(null, "90"), null, first.quote))
    }

    @Test
    fun `帶 TW 或 TWO 後綴的代號 去掉後綴當台股查`() {
        assertEquals("0050", TwSymbol.code("0050.TW"))
        assertEquals("6488", TwSymbol.code("6488.TWO"))
        assertEquals("009816", TwSymbol.code("009816.TW"))
        assertEquals("0050", TwSymbol.code("0050"))
        listOf("AAPL", "BRK.B", "BTC-USD", "CASH", "", ".TW", "0050.TWX", "0050.tw").forEach { assertNull(it, TwSymbol.code(it)) }
    }
}
