package com.example.stock.core.domain.hedge.model

/** 某筆期貨部位實際採用的現價與來源 */
data class ResolvedFuturesPrice(
    val priceTimes100: Long,
    val source: FuturesPriceSource
)
