package com.example.stock.core.data.quote

import com.example.stock.core.domain.market.MarketBoard
import com.example.stock.core.domain.quote.MisQuote
import com.example.stock.core.domain.quote.MisQuoteSource
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/** 用專案既有的 OkHttpClient 抓 MIS，多檔合成一個請求。不需要 API key。資料來源：臺灣證券交易所 */
@Singleton
class MisRemoteDataSource @Inject constructor(
    private val client: OkHttpClient,
    private val boardCache: MarketBoardCache,
    private val clock: Clock
) : MisQuoteSource {

    override suspend fun fetch(symbols: Collection<String>): Map<String, MisQuote> {
        val wanted = symbols.filter { SYMBOL.matches(it) }.distinct()
        if (wanted.isEmpty()) return emptyMap()

        val boards = boardCache.boards()
        val found = request(wanted.map { it to (boards[it] ?: MarketBoard.TSE) })
        // 不知道市場別的代號先當上市查，沒有才用上櫃再查一次
        val retry = wanted.filter { it !in boards && it !in found }
        return if (retry.isEmpty()) found else found + request(retry.map { it to MarketBoard.OTC })
    }

    private suspend fun request(channels: List<Pair<String, MarketBoard>>): Map<String, MisQuote> =
        channels.chunked(MAX_PER_REQUEST)
            .flatMap { MisQuoteParser.parse(get(it)) }
            .associateBy { it.symbol }

    private suspend fun get(channels: List<Pair<String, MarketBoard>>): String = withContext(Dispatchers.IO) {
        val url = URL.toHttpUrl().newBuilder()
            .addQueryParameter("ex_ch", channels.joinToString("|") { (symbol, board) -> "${board.code}_$symbol.tw" })
            .addQueryParameter("json", "1")
            .addQueryParameter("delay", "0")
            // 避免中途的快取回舊資料
            .addQueryParameter("_", clock.now().toEpochMilliseconds().toString())
            .build()
        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("MIS 讀取失敗：HTTP ${response.code}")
            val source = response.body?.source() ?: throw IOException("MIS 沒有內容")
            if (source.request(MAX_BYTES + 1)) throw IOException("MIS 回應超過 5 MB")
            source.readUtf8()
        }
    }

    private companion object {
        const val URL = "https://mis.twse.com.tw/stock/api/getStockInfo.jsp"
        const val MAX_PER_REQUEST = 50
        const val MAX_BYTES = 5L * 1024 * 1024

        /** 台股代號只有大寫英數字；其他字元不放進網址 */
        val SYMBOL = Regex("[0-9A-Z]+")
    }
}
