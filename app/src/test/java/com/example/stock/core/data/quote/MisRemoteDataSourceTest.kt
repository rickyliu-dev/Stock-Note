package com.example.stock.core.data.quote

import com.example.stock.core.domain.market.MarketBoard
import com.example.stock.core.domain.market.MarketDataRemoteDataSource
import com.example.stock.core.domain.market.MarketSymbol
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.IOException
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 卡 A4：用 OkHttp 的攔截器模擬 MIS，不連網路 */
class MisRemoteDataSourceTest {

    private var now = Instant.parse("2026-11-30T02:00:00Z")
    private val clock = object : Clock {
        override fun now(): Instant = now
    }
    private val marketData = mockk<MarketDataRemoteDataSource>()
    private val requests = mutableListOf<List<String>>()
    private val timestamps = mutableListOf<String?>()

    /** MIS 認得的頻道；其他的回佔位物件 */
    private var listed = setOf<String>()
    private var status = 200

    private val client = OkHttpClient.Builder().addInterceptor { chain ->
        val channels = chain.request().url.queryParameter("ex_ch").orEmpty().split("|")
        requests += channels
        timestamps += chain.request().url.queryParameter("_")
        val items = channels.joinToString(",") { channel ->
            val symbol = channel.substringAfter('_').removeSuffix(".tw")
            if (channel in listed) """{"c":"$symbol","d":"20261130","z":"10.0","y":"9.0"}""" else """{"c":"","z":"-"}"""
        }
        Response.Builder()
            .request(chain.request()).protocol(Protocol.HTTP_1_1).code(status).message("test")
            .body("\n\n{\"msgArray\":[$items],\"rtcode\":\"0000\"}".toResponseBody())
            .build()
    }.build()

    private val source = MisRemoteDataSource(client, MarketBoardCache(marketData, clock), clock)

    private fun boards(vararg items: Pair<String, MarketBoard>) {
        coEvery { marketData.symbols() } returns items.associate { (symbol, board) -> symbol to MarketSymbol(symbol, board) }
    }

    private suspend fun errorOf(block: suspend () -> Unit): Throwable? = try {
        block()
        null
    } catch (e: Exception) {
        e
    }

    @Test
    fun `上市與上櫃用各自的前綴 合成一個請求`() = runTest {
        boards("0050" to MarketBoard.TSE, "6488" to MarketBoard.OTC)
        listed = setOf("tse_0050.tw", "otc_6488.tw")

        val quotes = source.fetch(listOf("0050", "6488", "0050"))

        assertEquals(setOf("0050", "6488"), quotes.keys)
        assertEquals(listOf(listOf("tse_0050.tw", "otc_6488.tw")), requests)
    }

    @Test
    fun `不知道市場別時先查上市 沒有才查上櫃一次`() = runTest {
        boards("0050" to MarketBoard.TSE)
        listed = setOf("tse_0050.tw", "otc_7777.tw")

        val quotes = source.fetch(listOf("0050", "7777", "8888"))

        assertEquals(setOf("0050", "7777"), quotes.keys)
        assertEquals(
            listOf(listOf("tse_0050.tw", "tse_7777.tw", "tse_8888.tw"), listOf("otc_7777.tw", "otc_8888.tw")),
            requests
        )
    }

    @Test
    fun `已知市場別的代號查不到時不重試`() = runTest {
        boards("0050" to MarketBoard.TSE)

        assertTrue(source.fetch(listOf("0050")).isEmpty())
        assertEquals(1, requests.size)
    }

    @Test
    fun `超過 50 檔時拆成多個請求`() = runTest {
        val symbols = (1001..1101).map { it.toString() }
        boards(*symbols.map { it to MarketBoard.TSE }.toTypedArray())
        listed = symbols.map { "tse_$it.tw" }.toSet()

        assertEquals(101, source.fetch(symbols).size)
        assertEquals(listOf(50, 50, 1), requests.map { it.size })
    }

    @Test
    fun `不合格的代號不送出`() = runTest {
        boards()

        assertTrue(source.fetch(listOf("", "BTC-USD", "0050|tse_2330", "^TWII")).isEmpty())
        assertTrue(requests.isEmpty())
    }

    @Test
    fun `HTTP 錯誤丟例外`() = runTest {
        boards("0050" to MarketBoard.TSE)
        status = 503

        assertTrue(errorOf { source.fetch(listOf("0050")) } is IOException)
    }

    @Test
    fun `市場別快取一天`() = runTest {
        boards("0050" to MarketBoard.TSE)

        source.fetch(listOf("0050"))
        now += 23.hours
        source.fetch(listOf("0050"))
        coVerify(exactly = 1) { marketData.symbols() }

        now += 1.hours
        source.fetch(listOf("0050"))
        coVerify(exactly = 2) { marketData.symbols() }
    }

    @Test
    fun `市場別抓不到時照樣查 MIS 五分鐘後才重抓`() = runTest {
        coEvery { marketData.symbols() } throws IOException("斷線")
        listed = setOf("otc_6488.tw")

        assertEquals(setOf("6488"), source.fetch(listOf("6488")).keys)
        now += 4.minutes
        source.fetch(listOf("6488"))
        coVerify(exactly = 1) { marketData.symbols() }

        now += 1.minutes
        boards("6488" to MarketBoard.OTC)
        requests.clear()
        source.fetch(listOf("6488"))
        assertEquals(listOf(listOf("otc_6488.tw")), requests)
    }

    @Test
    fun `網址帶目前時間的毫秒 每次不同`() = runTest {
        boards("0050" to MarketBoard.TSE)
        val first = now
        source.fetch(listOf("0050"))
        now += 5.minutes
        source.fetch(listOf("0050"))

        assertEquals(listOf(first, now).map { it.toEpochMilliseconds().toString() }, timestamps)
    }
}
