package com.example.stock.core.domain.quote

import java.math.BigDecimal
import kotlinx.datetime.LocalDate

/**
 * 某代號最後一次的成交價，重開 App 後還在。只有同一個交易日才可以沿用。
 *
 * @param dataTime 見 [MisQuote.dataTime]
 * @param time 成交的時間（HH:mm:ss，給畫面顯示）
 */
data class LastTrade(
    val date: LocalDate,
    val price: BigDecimal,
    val dataTime: Long?,
    val time: String?,
    val source: LastTradeSource
)
