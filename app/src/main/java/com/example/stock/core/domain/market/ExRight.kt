package com.example.stock.core.domain.market

import java.math.BigDecimal
import kotlinx.datetime.LocalDate

/** 一筆除權息。cash 的小數可能超過兩位，不要轉成 Times100；金額還沒公告時是 null */
data class ExRight(
    val date: LocalDate,
    val symbol: String,
    val board: MarketBoard,
    val type: ExRightType,
    val cash: BigDecimal?,
    val stockPer1000: BigDecimal?,
    val prevClose: BigDecimal?,
    val refPrice: BigDecimal?
)
