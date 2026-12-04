package com.example.stock.core.data.quote

import com.example.stock.core.domain.market.DailyClose
import com.example.stock.core.domain.market.MarketDataRepository
import com.example.stock.core.domain.quote.MisQuote
import com.example.stock.core.domain.quote.MisQuoteSource
import com.example.stock.core.domain.quote.PriceQuote
import com.example.stock.core.domain.quote.QuoteOrigin
import com.example.stock.core.domain.quote.QuoteSource
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.IOException
import java.math.BigDecimal
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 卡 A4：來源切換。2026-11-30 是星期一，前一交易日是 11-27 */
class TwQuoteRepositoryImplTest {

    private val friday = LocalDate(2026, 11, 27)
    private val monday = LocalDate(2026, 11, 30)

    private var now = Instant.parse("2026-11-30T10:00:00+08:00")
    private val clock = object : Clock {
        override fun now(): Instant = now
    }
    private val mis = mockk<MisQuoteSource>()
    private val marketData = mockk<MarketDataRepository>()
    private val lastTrades = FakeLastTradeStore()
    private val repository = TwQuoteRepositoryImpl(mis, marketData, clock, lastTrades)

    private fun at(time: String) {
        now = Instant.parse("${time}:00+08:00")
    }

    private fun misReturns(date: LocalDate, last: String?, previousClose: String = "90") {
        coEvery { mis.fetch(any()) } returns
            mapOf("0050" to MisQuote("0050", date, last?.let(::BigDecimal), BigDecimal(previousClose)))
    }

    private fun misFails() {
        coEvery { mis.fetch(any()) } throws IOException("斷線")
    }

    private fun closeIs(date: LocalDate, close: String, change: String? = "1") {
        coEvery { marketData.latestCloseDate() } returns date
        coEvery { marketData.closes(date, any()) } returns mapOf(
            "0050" to DailyClose(null, null, null, BigDecimal(close), change?.let(::BigDecimal), 1L, false)
        )
    }

    private suspend fun price(cached: Map<String, PriceQuote> = emptyMap()) =
        repository.fetch(listOf("0050"), cached).quotes["0050"]

    @Test
    fun `盤中用 MIS 漲跌是成交價減昨收 不問後端`() = runTest {
        misReturns(monday, "99")

        assertEquals(PriceQuote(99.0, 9.0, 10.0), price())
        coVerify(exactly = 0) { marketData.latestCloseDate() }
    }

    @Test
    fun `時段邊界 09_00 起用 MIS 13_35 起看收盤`() = runTest {
        closeIs(monday, "95")
        misReturns(monday, "99")

        at("2026-11-30T09:00")
        assertEquals(99.0, price()!!.price, 0.0)
        at("2026-11-30T13:34")
        assertEquals(99.0, price()!!.price, 0.0)
        at("2026-11-30T13:35")
        assertEquals(95.0, price()!!.price, 0.0)
    }

    @Test
    fun `收盤後今天的檔案還沒產生 用 MIS 不倒退成前一交易日`() = runTest {
        at("2026-11-30T15:00")
        closeIs(friday, "90")
        misReturns(monday, "99")

        assertEquals(99.0, price()!!.price, 0.0)
    }

    @Test
    fun `收盤後今天的檔案已產生 用收盤 不打 MIS`() = runTest {
        at("2026-11-30T20:00")
        closeIs(monday, "95")

        assertEquals(95.0, price()!!.price, 0.0)
        coVerify(exactly = 0) { mis.fetch(any()) }
    }

    @Test
    fun `假日用最新交易日的收盤`() = runTest {
        at("2026-11-29T10:00")
        closeIs(friday, "92.4", "-0.45")
        misReturns(friday, "92")

        assertEquals(92.4, price()!!.price, 0.0)
    }

    @Test
    fun `國定假日的盤中時段 MIS 日期不是今天 用收盤並回報日期`() = runTest {
        closeIs(friday, "92.4")
        misReturns(friday, "92")

        val result = repository.fetch(listOf("0050"), emptyMap())

        assertEquals(92.4, result.quotes.getValue("0050").price, 0.0)
        assertEquals(friday, result.misDate)
    }

    @Test
    fun `開盤前 MIS 已換成今天的日期時不採用`() = runTest {
        at("2026-11-30T08:50")
        closeIs(friday, "92.4")
        misReturns(monday, "99")

        assertEquals(92.4, price()!!.price, 0.0)
    }

    @Test
    fun `盤中 MIS 失敗時不用收盤資料 交給備援`() = runTest {
        misFails()
        closeIs(friday, "92.4")

        assertTrue(repository.fetch(listOf("0050"), emptyMap()).quotes.isEmpty())
    }

    @Test
    fun `收盤後 MIS 失敗而今天的收盤還沒產生 交給備援`() = runTest {
        at("2026-11-30T15:00")
        misFails()
        closeIs(friday, "92.4")

        assertNull(price())
    }

    @Test
    fun `假日 MIS 失敗照樣用收盤`() = runTest {
        at("2026-11-29T10:00")
        misFails()
        closeIs(friday, "92.4")

        assertEquals(92.4, price()!!.price, 0.0)
    }

    @Test
    fun `後端失敗時假日用 MIS`() = runTest {
        at("2026-11-29T10:00")
        misReturns(friday, "92")
        coEvery { marketData.latestCloseDate() } throws IOException("斷線")

        assertEquals(92.0, price()!!.price, 0.0)
    }

    @Test
    fun `兩個來源都失敗時沒有結果`() = runTest {
        at("2026-11-29T10:00")
        misFails()
        coEvery { marketData.latestCloseDate() } throws IOException("斷線")

        assertNull(price())
    }

    @Test
    fun `沒有成交時沿用同一天上一次的成交價`() = runTest {
        misReturns(monday, "99")
        price()
        misReturns(monday, null)

        assertEquals(99.0, price()!!.price, 0.0)
    }

    @Test
    fun `不同交易日的成交價不沿用 改用昨收`() = runTest {
        misReturns(monday, "99")
        price()
        at("2026-12-01T09:00")
        misReturns(LocalDate(2026, 12, 1), null, previousClose = "98")

        assertEquals(PriceQuote(98.0, 0.0, 0.0), price())
    }

    @Test
    fun `盤中查不到的代號 五分鐘內只讀一次 meta`() = runTest {
        coEvery { mis.fetch(any()) } returns emptyMap()
        closeIs(friday, "92.4")

        repeat(3) { price() }
        coVerify(exactly = 1) { marketData.latestCloseDate() }

        at("2026-11-30T10:05")
        price()
        coVerify(exactly = 2) { marketData.latestCloseDate() }
    }

    @Test
    fun `重開 App 後沒有成交 連續兩次都保留資料庫裡今天的價格`() = runTest {
        misReturns(monday, null)
        val saved = mapOf("0050" to PriceQuote(99.0, 9.0, 10.0))

        repeat(2) { assertEquals(saved["0050"], price(saved)) }
    }

    @Test
    fun `連續兩次沒有成交之後有成交 馬上更新 不會卡在昨收`() = runTest {
        misReturns(monday, null)
        val flat = price()!!
        assertEquals(flat, price(mapOf("0050" to flat)))

        misReturns(monday, "99")
        assertEquals(PriceQuote(99.0, 9.0, 10.0), price(mapOf("0050" to flat)))
    }

    private fun misReturns(quote: MisQuote) {
        coEvery { mis.fetch(any()) } returns mapOf("0050" to quote)
    }

    private fun quoteAt(dataTime: Long?, last: String?, trial: Boolean = false, date: LocalDate = monday) =
        MisQuote("0050", date, last?.let(::BigDecimal), BigDecimal("90"), dataTime = dataTime, isTrial = trial)

    @Test
    fun `tlong 比採用過的舊就丟棄 相同或較新才更新`() = runTest {
        listOf(2000L to "99", 1000L to "95", 2000L to "98", 3000L to "97")
            .zip(listOf(99.0, 99.0, 98.0, 97.0))
            .forEach { (response, expected) ->
                misReturns(quoteAt(response.first, response.second))
                assertEquals(expected, price()!!.price, 0.0)
            }
    }

    @Test
    fun `先比交易日 前一天晚到的回應丟棄`() = runTest {
        misReturns(quoteAt(1000, "99"))
        price()
        misReturns(quoteAt(9000, "95", date = friday))

        val result = repository.fetch(listOf("0050"), emptyMap())

        assertEquals(99.0, result.quotes.getValue("0050").price, 0.0)
        assertEquals(monday, result.misDate)
    }

    @Test
    fun `試撮的買賣價不記成上一次的成交價`() = runTest {
        misReturns(quoteAt(1000, null, trial = true).copy(bestBid = BigDecimal("98.5"), bestAsk = BigDecimal("99.5")))
        price()
        misReturns(quoteAt(2000, null))

        assertEquals(PriceQuote(90.0, 0.0, 0.0), price())
    }

    @Test
    fun `真實樣本 成交之後收到開盤前的舊回應 價格不退回既有快取`() = runTest {
        at("2026-12-01T09:00")
        listOf("090012", "090023").forEach { time ->
            val text = requireNotNull(javaClass.classLoader?.getResource("market/mis_2026-12-01_$time.json")).readText()
            misReturns(MisQuoteParser.parse(text).first { it.symbol == "2330" }.copy(symbol = "0050"))
            assertEquals(2280.0, price(mapOf("0050" to PriceQuote(1.0, 0.0, 0.0)))!!.price, 0.0)
        }
    }

    /** 重開 App：記憶體清空，持久化的還在 */
    private fun reopened() = TwQuoteRepositoryImpl(mis, marketData, clock, lastTrades)

    private suspend fun TwQuoteRepositoryImpl.price() = fetch(listOf("0050"), emptyMap()).quotes["0050"]

    @Test
    fun `重開 App 後沒有成交 用持久化的同一天成交價`() = runTest {
        misReturns(quoteAt(1000, "99"))
        price()
        misReturns(quoteAt(2000, null))

        assertEquals(PriceQuote(99.0, 9.0, 10.0), reopened().price())
    }

    @Test
    fun `重開 App 後隔天沒有成交 不用前一天的成交價`() = runTest {
        misReturns(quoteAt(1000, "99"))
        price()
        at("2026-12-01T09:00")
        misReturns(quoteAt(2000, null, date = LocalDate(2026, 12, 1)))

        assertEquals(PriceQuote(90.0, 0.0, 0.0), reopened().price())
    }

    @Test
    fun `重開 App 後收到比持久化還舊的回應 價格不倒退 也不寫回`() = runTest {
        misReturns(quoteAt(2000, "99"))
        price()
        misReturns(quoteAt(1000, "95").copy(bestBid = BigDecimal("94.5"), bestAsk = BigDecimal("95.5")))

        assertEquals(99.0, reopened().price()!!.price, 0.0)
        assertEquals(BigDecimal("99"), lastTrades.saved.getValue("0050").price)
    }

    @Test
    fun `成交價沒變不重複寫入 買賣中間價不寫入`() = runTest {
        misReturns(quoteAt(1000, "99"))
        repeat(3) { price() }
        assertEquals(1, lastTrades.saveCount)

        misReturns(quoteAt(2000, null).copy(bestBid = BigDecimal("97.5"), bestAsk = BigDecimal("98.5")))
        assertEquals(98.0, price()!!.price, 0.0)
        assertEquals(1, lastTrades.saveCount)
    }

    @Test
    fun `持久化讀寫失敗時報價照常`() = runTest {
        lastTrades.isBroken = true
        misReturns(quoteAt(1000, "99"))

        assertEquals(99.0, price()!!.price, 0.0)
    }

    @Test
    fun `結果帶來源 盤中是成交 盤後是收盤`() = runTest {
        misReturns(quoteAt(1000, "99").copy(lastPriceTime = "10:00:00"))
        closeIs(monday, "95")

        val open = repository.fetch(listOf("0050"), emptyMap()).origins["0050"]
        at("2026-11-30T20:00")
        val closed = repository.fetch(listOf("0050"), emptyMap()).origins["0050"]

        assertEquals(QuoteOrigin(99.0, QuoteSource.TRADE, monday, "10:00:00"), open)
        assertEquals(QuoteOrigin(95.0, QuoteSource.CLOSE, monday), closed)
    }
}
