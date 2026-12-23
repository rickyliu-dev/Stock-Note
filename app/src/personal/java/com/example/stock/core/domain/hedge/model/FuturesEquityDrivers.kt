package com.example.stock.core.domain.hedge.model

/**
 * 會讓期貨帳戶權益數變動、App 自己算得出來的東西（維持率和估算維持率用，2026-12-17）。
 *
 * @param totalPnl 期貨累計損益（元）：全部期貨部位（未平倉未實現＋已平倉已實現）
 *        加上已平倉收租價差的已實現損益。有未平倉部位算不出損益（找不到契約設定）時 null
 * @param transfers 全部期貨出入金（2026-12-23）：輸入維持率之後才記的，維持率直接加減
 * @param spreads 全部收租價差（2026-12-18）：存紀錄時記下哪些還開著，估算時排除已經算在輸入數字裡的那些
 */
data class FuturesEquityDrivers(
    val totalPnl: Long?,
    val transfers: List<FuturesCashTransfer> = emptyList(),
    val spreads: List<OptionSpread> = emptyList()
)
