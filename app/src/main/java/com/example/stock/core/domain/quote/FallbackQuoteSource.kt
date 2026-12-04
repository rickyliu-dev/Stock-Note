package com.example.stock.core.domain.quote

/** 逐檔抓的報價來源（Yahoo）：美股、加密貨幣，以及台股的備援 */
interface FallbackQuoteSource {
    /** 抓不到回傳 null */
    suspend fun fetch(symbol: String): PriceQuote?
}
