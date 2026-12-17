package com.example.stock.core.domain.hedge.model

/**
 * 會讓期貨帳戶權益數變動、App 自己算得出來的兩個數字（估算維持率用，2026-12-17）。
 *
 * @param totalPnl 期貨累計損益（元）：全部期貨部位（未平倉未實現＋已平倉已實現）
 *        加上已平倉收租價差的已實現損益。有未平倉部位算不出損益（找不到契約設定）時 null
 * @param netTransfers 期貨淨入金（元）：入金合計 − 出金合計
 */
data class FuturesEquityDrivers(
    val totalPnl: Long?,
    val netTransfers: Long
)
