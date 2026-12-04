package com.example.stock.core.domain.quote

/** 報價快取（stock_prices） */
interface QuoteStore {
    suspend fun load(): Map<String, PriceQuote>

    /** 只更新傳入的代號，其他代號不動 */
    suspend fun save(quotes: Map<String, PriceQuote>)
}
