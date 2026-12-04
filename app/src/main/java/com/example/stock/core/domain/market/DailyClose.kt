package com.example.stock.core.domain.market

import java.math.BigDecimal

/**
 * 某代號當天的實際價格（沒有還原權息與分割）。
 *
 * @param close null 代表沒有收盤可用（新上市而且還沒成交過）
 * @param change 除權息當天不比價時為 null
 * @param volume 成交股數
 * @param stale 當天沒成交，close 沿用前一交易日
 */
data class DailyClose(
    val open: BigDecimal?,
    val high: BigDecimal?,
    val low: BigDecimal?,
    val close: BigDecimal?,
    val change: BigDecimal?,
    val volume: Long,
    val stale: Boolean
)
