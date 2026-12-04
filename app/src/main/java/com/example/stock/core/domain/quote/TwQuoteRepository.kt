package com.example.stock.core.domain.quote

/** 台股批次報價：盤中 MIS，盤後收盤資料。抓不到的代號不在結果裡，由呼叫端改用備援 */
interface TwQuoteRepository {
    /** @param cached 目前的報價快取，用來判斷沒有成交時要不要保留舊價格 */
    suspend fun fetch(symbols: Collection<String>, cached: Map<String, PriceQuote>): TwQuotes
}
