package com.example.stock.core.domain.market

import kotlinx.datetime.LocalDate

/** 某一交易日的全市場收盤，鍵是代號 */
data class DailyCloseTable(
    val date: LocalDate,
    val quotes: Map<String, DailyClose>
)
