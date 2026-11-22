package com.example.stock.core.data.hedge

import com.example.stock.core.domain.hedge.repository.FuturesQuoteFetcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 用專案既有的 OkHttpClient 抓期交所 OpenAPI 的「期貨每日交易行情」（卡 3-6）。
 * 不需要 API key；回應是 UTF-8 的 JSON 或 CSV（實測兩種都會出現，由 TaifexDailyReportParser 判斷）。資料來源：臺灣期貨交易所。
 */
@Singleton
class TaifexFuturesQuoteFetcher @Inject constructor(
    private val client: OkHttpClient
) : FuturesQuoteFetcher {

    override suspend fun fetchDailyReport(): String = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(URL).get().build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            // 明確用 UTF-8 讀，不靠伺服器的 Content-Type（實測是 application/octet-stream）
            response.body?.bytes()?.toString(Charsets.UTF_8) ?: throw IOException("沒有回應內容")
        }
    }

    private companion object {
        const val URL = "https://openapi.taifex.com.tw/v1/DailyMarketReportFut"
    }
}
