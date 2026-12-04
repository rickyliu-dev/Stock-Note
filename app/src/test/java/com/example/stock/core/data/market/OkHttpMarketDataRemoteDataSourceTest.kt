package com.example.stock.core.data.market

import com.example.stock.core.domain.market.MarketDataFormatException
import com.example.stock.core.domain.market.UnsupportedSchemaException
import java.io.IOException
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 卡 A1：用 OkHttp 的攔截器直接回假的回應，不連網路 */
class OkHttpMarketDataRemoteDataSourceTest {

    private val requestedUrls = mutableListOf<String>()
    private val date = LocalDate(2026, 11, 27)

    private fun source(code: Int, body: String): OkHttpMarketDataRemoteDataSource {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            requestedUrls += chain.request().url.toString()
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message("test")
                .body(body.toResponseBody())
                .build()
        }.build()
        return OkHttpMarketDataRemoteDataSource(client, "https://example.test/v1/")
    }

    private suspend fun errorOf(block: suspend () -> Unit): Throwable? = try {
        block()
        null
    } catch (e: Exception) {
        e
    }

    @Test
    fun `404 回傳 null 六個方法都一樣`() = runTest {
        val source = source(404, "<!DOCTYPE html>")

        assertNull(source.meta())
        assertNull(source.tradingDays(2026))
        assertNull(source.symbols())
        assertNull(source.close(date))
        assertNull(source.exright(2026))
        assertNull(source.exrightUpcoming())
    }

    @Test
    fun `網址照後端規格的檔案清單`() = runTest {
        val source = source(404, "")
        source.meta()
        source.tradingDays(2026)
        source.symbols()
        source.close(LocalDate(2026, 1, 5))
        source.exright(2026)
        source.exrightUpcoming()

        assertEquals(
            listOf(
                "meta.json", "trading-days/2026.json", "symbols.json",
                "close/2026/2026-01-05.json", "exright/2026.json", "exright/upcoming.json"
            ).map { "https://example.test/v1/$it" },
            requestedUrls
        )
    }

    @Test
    fun `404 以外的錯誤丟例外 不會當成沒有資料`() = runTest {
        listOf(403, 429, 500, 503).forEach { code ->
            assertTrue("HTTP $code", errorOf { source(code, "").close(date) } is IOException)
        }
    }

    @Test
    fun `成功但內容是 HTML 時丟例外`() = runTest {
        assertTrue(errorOf { source(200, "<!DOCTYPE html>").close(date) } is MarketDataFormatException)
    }

    @Test
    fun `schema 是 2 時拒絕`() = runTest {
        assertTrue(errorOf { source(200, """{"schema":2}""").meta() } is UnsupportedSchemaException)
    }

    @Test
    fun `剛好 5 MB 可以讀 多 1 byte 就中止`() = runTest {
        val limit = 5 * 1024 * 1024
        val json = """["2026-01-02"]"""

        assertEquals(
            listOf(LocalDate(2026, 1, 2)),
            source(200, json.padEnd(limit)).tradingDays(2026)
        )
        assertTrue(errorOf { source(200, json.padEnd(limit + 1)).tradingDays(2026) } is IOException)
    }
}
