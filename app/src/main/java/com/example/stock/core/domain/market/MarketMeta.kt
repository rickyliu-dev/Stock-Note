package com.example.stock.core.domain.market

import kotlinx.datetime.LocalDate

/** meta.json：最新交易日，以及各資料集最新到哪一天 */
data class MarketMeta(
    val schema: Int,
    val lastTradingDay: LocalDate,
    val datasets: Map<String, LocalDate>
)
