package com.example.stock.core.domain.quote

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RefreshQuotesUseCaseTest {

    private val tw = mockk<TwQuoteRepository>()
    private val fallback = mockk<FallbackQuoteSource>()
    private val saved = mutableMapOf<String, PriceQuote>()
    private val writes = mutableListOf<Set<String>>()
    private val store = object : QuoteStore {
        override suspend fun load() = saved.toMap()
        override suspend fun save(quotes: Map<String, PriceQuote>) {
            writes += quotes.keys
            saved += quotes
        }
    }
    private val origins = mutableMapOf<String, QuoteOrigin>()
    private val originStore = object : QuoteOriginStore {
        override val origins: Flow<Map<String, QuoteOrigin>> = emptyFlow()
        override fun put(origins: Map<String, QuoteOrigin>) {
            this@RefreshQuotesUseCaseTest.origins += origins
        }
    }
    private val refresh = RefreshQuotesUseCase(tw, fallback, store, originStore)
    private val date = LocalDate(2026, 11, 30)

    private fun quote(price: Double) = PriceQuote(price, 1.0, 1.0)

    private fun batch(vararg quotes: Pair<String, PriceQuote>) {
        coEvery { tw.fetch(any(), any()) } returns TwQuotes(mapOf(*quotes), date)
    }

    @Test
    fun `台股一次批次抓完 不逐檔 不等待`() = runTest {
        batch("0050" to quote(92.0), "2330" to quote(2180.0))

        val result = refresh(listOf("0050", "2330", "0050"))

        assertEquals(setOf("0050", "2330"), result.quotes.keys)
        assertEquals(date, result.misDate)
        assertEquals(0L, currentTime)
        coVerify(exactly = 1) { tw.fetch(listOf("0050", "2330"), any()) }
        coVerify(exactly = 0) { fallback.fetch(any()) }
    }

    @Test
    fun `美股與加密貨幣照舊逐檔走備援 不送去台股`() = runTest {
        coEvery { fallback.fetch(any()) } returns quote(100.0)

        refresh(listOf("AAPL", "BTC-USD"))

        coVerify(exactly = 0) { tw.fetch(any(), any()) }
        assertEquals(setOf("AAPL", "BTC-USD"), saved.keys)
        assertEquals(500L, currentTime)
    }

    @Test
    fun `批次失敗時台股全部走備援`() = runTest {
        coEvery { tw.fetch(any(), any()) } throws IOException("斷線")
        coEvery { fallback.fetch("0050") } returns quote(92.0)

        assertEquals(setOf("0050"), refresh(listOf("0050")).quotes.keys)
    }

    @Test
    fun `沒抓到的代號不覆蓋 也不寫成 0`() = runTest {
        saved["2330"] = quote(2180.0)
        saved["AAPL"] = quote(300.0)
        saved["OTHER"] = quote(1.0)
        batch("2330" to quote(0.0))
        coEvery { fallback.fetch("2330") } returns quote(0.0)
        coEvery { fallback.fetch("AAPL") } throws IOException("斷線")

        val result = refresh(listOf("2330", "AAPL"))

        assertEquals(setOf("2330", "AAPL"), result.failed)
        assertEquals(emptyList<Set<String>>(), writes)
        assertEquals(2180.0, saved.getValue("2330").price, 0.0)
    }

    @Test
    fun `只寫有變動的代號`() = runTest {
        saved["0050"] = quote(92.0)
        batch("0050" to quote(92.0), "2330" to quote(2180.0))

        refresh(listOf("0050", "2330"))

        assertEquals(listOf(setOf("2330")), writes)
    }

    @Test
    fun `輪詢不走備援`() = runTest {
        batch("0050" to quote(92.0))

        val result = refresh(listOf("0050", "2330", "AAPL"), useFallback = false)

        assertEquals(setOf("2330", "AAPL"), result.failed)
        coVerify(exactly = 0) { fallback.fetch(any()) }
    }

    @Test
    fun `中途取消時已抓到的都寫回了`() = runTest {
        batch("0050" to quote(92.0))
        coEvery { fallback.fetch(any()) } returns quote(100.0)

        val job = launch { refresh(listOf("0050", "AAPL", "MSFT")) }
        advanceTimeBy(100)
        job.cancel()
        advanceUntilIdle()

        assertEquals(setOf("0050", "AAPL"), saved.keys)
    }

    @Test
    fun `記下批次與備援的來源 抓不到的代號不動`() = runTest {
        val trade = QuoteOrigin(92.0, QuoteSource.TRADE, date, "10:00:00")
        coEvery { tw.fetch(any(), any()) } returns TwQuotes(mapOf("0050" to quote(92.0)), date, mapOf("0050" to trade))
        coEvery { fallback.fetch("2330") } returns null
        coEvery { fallback.fetch("AAPL") } returns quote(300.0)

        refresh(listOf("0050", "2330", "AAPL"))

        assertEquals(mapOf("0050" to trade, "AAPL" to QuoteOrigin(300.0, QuoteSource.FALLBACK)), origins)
    }

    @Test
    fun `帶後綴的代號用台股代號批次查 結果照原代號寫回 不走備援`() = runTest {
        saved["0050.TW"] = quote(90.0)
        val origin = QuoteOrigin(97.3, QuoteSource.CLOSE, date)
        coEvery { tw.fetch(any(), any()) } returns
            TwQuotes(mapOf("0050" to quote(97.3), "6488" to quote(600.0)), date, mapOf("0050" to origin))

        val result = refresh(listOf("0050.TW", "0050", "6488.TWO"))

        coVerify(exactly = 1) { tw.fetch(listOf("0050", "6488"), mapOf("0050" to quote(90.0))) }
        coVerify(exactly = 0) { fallback.fetch(any()) }
        assertEquals(setOf("0050.TW", "0050", "6488.TWO"), result.quotes.keys)
        assertEquals(97.3, saved.getValue("0050.TW").price, 0.0)
        assertEquals(origin, origins["0050.TW"])
    }
}
