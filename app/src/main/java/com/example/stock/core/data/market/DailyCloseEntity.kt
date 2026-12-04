package com.example.stock.core.data.market

import androidx.room.Entity

/**
 * daily_close 表：某代號在某交易日的實際收盤（沒有還原權息與分割）。價格存 ×100 的整數。
 *
 * [closeTimes100] 是 null 代表「這天查過了，沒有收盤」：代號不在收盤檔裡，或收盤檔的 c 是 null。
 * 留下這一列，下次就不會為了同一個代號重抓整份檔案。
 *
 * @param date ISO 日期（yyyy-MM-dd），和核心的 transactions.date 相同
 * @param volume 成交股數
 * @param stale 當天沒成交，收盤沿用前一交易日
 */
@Entity(tableName = "daily_close", primaryKeys = ["date", "symbol"])
data class DailyCloseEntity(
    val date: String,
    val symbol: String,
    val openTimes100: Long?,
    val highTimes100: Long?,
    val lowTimes100: Long?,
    val closeTimes100: Long?,
    val changeTimes100: Long?,
    val volume: Long,
    val stale: Boolean
)
