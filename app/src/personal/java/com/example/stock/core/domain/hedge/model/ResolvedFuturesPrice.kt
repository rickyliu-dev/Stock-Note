package com.example.stock.core.domain.hedge.model

import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate

/**
 * 某筆期貨部位實際採用的現價與來源。
 *
 * @param quoteDate 來源是 AUTO 時的行情日期（畫面顯示「期交所 11/20 結算價」）
 * @param isSettlement 來源是 AUTO 時，價格是不是結算價（false = 盤中／夜盤成交價或最後成交價）
 * @param fetchedAt 來源是 AUTO 時抓到的時間（雜項 24：即時價顯示「HH:mm 更新」）
 */
data class ResolvedFuturesPrice(
    val priceTimes100: Long,
    val source: FuturesPriceSource,
    val quoteDate: LocalDate? = null,
    val isSettlement: Boolean? = null,
    val fetchedAt: Instant? = null
)
