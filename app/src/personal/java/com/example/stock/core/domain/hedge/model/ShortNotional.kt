package com.example.stock.core.domain.hedge.model

/**
 * 空單名目的計算結果（元）。
 *
 * @param grossShort 未平倉空單名目合計
 * @param grossLong 未平倉多單名目合計
 * @param net 淨空單名目 = 空單 − 多單，小於 0 時當作 0
 */
data class ShortNotional(
    val grossShort: Long,
    val grossLong: Long,
    val net: Long
)
