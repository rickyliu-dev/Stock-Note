package com.example.stock.core.domain.hedge.repository

/**
 * 向期交所抓「期貨每日交易行情」（卡 3-6）。實作在 data 層（OkHttp），測試時換成固定的回應文字。
 */
interface FuturesQuoteFetcher {

    /**
     * @return 原始回應文字（CSV）
     * @throws Exception 網路錯誤或伺服器回應不是 200
     */
    suspend fun fetchDailyReport(): String
}
