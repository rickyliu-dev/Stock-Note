package com.example.stock.core.domain.quote

import kotlinx.datetime.LocalDate

/**
 * @param misDate MIS 報價的交易日；沒有查 MIS 或查詢失敗是 null。不是今天代表今天還沒開盤或休市
 * @param origins 各報價的來源與時間
 */
data class TwQuotes(
    val quotes: Map<String, PriceQuote>,
    val misDate: LocalDate?,
    val origins: Map<String, QuoteOrigin> = emptyMap()
)
