package com.example.stock.core.data.hedge

import com.example.stock.core.domain.hedge.model.TaifexMisProduct
import com.example.stock.core.domain.hedge.model.TaifexMisSession
import com.example.stock.core.domain.hedge.repository.FuturesMisFetcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 期交所 MIS 期貨行情（雜項 24 第二段，2026-12-07 實測）：POST JSON（UTF-8），不需要 key。
 * 非官方 OpenAPI，格式可能改變；解析失敗時呼叫端列為抓不到，照舊用日行情。資料來源：臺灣期貨交易所。
 */
@Singleton
class TaifexFuturesMisFetcher @Inject constructor(
    private val client: OkHttpClient
) : FuturesMisFetcher {

    override suspend fun fetchQuoteList(product: TaifexMisProduct, session: TaifexMisSession): String =
        withContext(Dispatchers.IO) {
            val body = buildJsonObject {
                put("MarketType", session.marketType)
                put("SymbolType", "F")
                put("KindID", product.kindId)
                put("CID", product.cid)
                put("ExpireMonth", "")
                put("RowSize", "全部")
                put("PageNo", "")
                put("SortColumn", "")
                put("AscDesc", "A")
            }.toString()
            val request = Request.Builder()
                .url(URL)
                .post(body.toRequestBody(JSON_UTF8))
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                response.body?.bytes()?.toString(Charsets.UTF_8) ?: throw IOException("沒有回應內容")
            }
        }

    private companion object {
        const val URL = "https://mis.taifex.com.tw/futures/api/getQuoteList"
        val JSON_UTF8 = "application/json; charset=utf-8".toMediaType()
    }
}
