package com.example.stock.core.domain.quote

/** 台股即時報價。查不到的代號不在結果裡；網路錯誤或格式不符丟例外 */
interface MisQuoteSource {
    suspend fun fetch(symbols: Collection<String>): Map<String, MisQuote>
}
