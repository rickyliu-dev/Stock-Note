package com.example.stock.core.data.market

import com.example.stock.core.domain.market.DailyCloseTable
import com.example.stock.core.domain.market.ExRight
import com.example.stock.core.domain.market.MarketDataRemoteDataSource
import com.example.stock.core.domain.market.MarketMeta
import com.example.stock.core.domain.market.MarketSymbol
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * 用專案既有的 OkHttpClient 讀後端的靜態 JSON。
 *
 * @param baseUrl 以 / 結尾
 */
class OkHttpMarketDataRemoteDataSource(
    private val client: OkHttpClient,
    private val baseUrl: String
) : MarketDataRemoteDataSource {

    override suspend fun meta(): MarketMeta? = get("meta.json", MarketDataParser::meta)

    override suspend fun tradingDays(year: Int): List<LocalDate>? =
        get("trading-days/$year.json", MarketDataParser::tradingDays)

    override suspend fun symbols(): Map<String, MarketSymbol>? = get("symbols.json", MarketDataParser::symbols)

    override suspend fun close(date: LocalDate): DailyCloseTable? =
        get("close/${date.year}/$date.json", MarketDataParser::close)

    override suspend fun exright(year: Int): List<ExRight>? = get("exright/$year.json", MarketDataParser::exright)

    override suspend fun exrightUpcoming(): List<ExRight>? = get("exright/upcoming.json", MarketDataParser::exright)

    private suspend fun <T> get(path: String, parse: (String) -> T): T? = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(baseUrl + path).build()
        client.newCall(request).execute().use { response ->
            // 404 = 這一天沒有檔案，不是錯誤；其他狀態碼才是壞掉
            if (response.code == HTTP_NOT_FOUND) return@withContext null
            if (!response.isSuccessful) throw IOException("市場資料 $path 讀取失敗：HTTP ${response.code}")
            val body = response.body ?: throw IOException("市場資料 $path 沒有內容")
            // 看實際讀到的（解壓縮後）大小，不看 Content-Length：壓縮時沒有這個值，也可能不實
            val source = body.source()
            if (source.request(MAX_BYTES + 1)) throw IOException("市場資料 $path 超過 5 MB")
            parse(source.readUtf8())
        }
    }

    private companion object {
        const val HTTP_NOT_FOUND = 404
        const val MAX_BYTES = 5L * 1024 * 1024
    }
}
