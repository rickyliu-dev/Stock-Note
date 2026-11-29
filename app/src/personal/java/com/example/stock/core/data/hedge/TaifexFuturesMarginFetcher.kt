package com.example.stock.core.data.hedge

import com.example.stock.core.domain.hedge.model.TaifexMarginTable
import com.example.stock.core.domain.hedge.repository.FuturesMarginFetcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 用專案既有的 OkHttpClient 抓期交所 OpenAPI 的保證金一覽表（卡 30）。不需要 API key。資料來源：臺灣期貨交易所。
 */
@Singleton
class TaifexFuturesMarginFetcher @Inject constructor(
    private val client: OkHttpClient
) : FuturesMarginFetcher {

    override suspend fun fetch(table: TaifexMarginTable): String = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(BASE_URL + table.path).get().build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            // 明確用 UTF-8 讀，不靠伺服器的 Content-Type（實測是 application/octet-stream）
            response.body?.bytes()?.toString(Charsets.UTF_8) ?: throw IOException("沒有回應內容")
        }
    }

    private companion object {
        const val BASE_URL = "https://openapi.taifex.com.tw/v1/"
    }
}
