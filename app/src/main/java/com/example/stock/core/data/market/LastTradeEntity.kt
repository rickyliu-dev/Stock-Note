package com.example.stock.core.data.market

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * last_trades 表：每個代號最後一次的成交價（MIS）。價格存 ×100 的整數。
 *
 * @param date 交易日，ISO 日期（yyyy-MM-dd）
 * @param dataTime MIS 的 tlong（epoch 毫秒）
 * @param time 成交的時間（HH:mm:ss）
 * @param source LastTradeSource 的名稱
 */
@Entity(tableName = "last_trades")
data class LastTradeEntity(
    @PrimaryKey val symbol: String,
    val date: String,
    val priceTimes100: Long,
    val dataTime: Long?,
    val time: String?,
    val source: String
)
