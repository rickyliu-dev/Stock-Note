package com.example.stock.core.data.stockmove

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * stock_move 表（HedgeDatabase v43，2026-12-30）：哪一天把哪一檔換到哪個帳戶、當時的市值。
 * 欄位說明見 domain 的 StockMoveLog。兩個 id 欄位對應核心 transactions.id，用逗號分隔，沒有就是空字串
 * （同 margin_record.transferIdsAtRecord 的做法）；核心的交易之後被刪掉時找不到就忽略。
 */
@Entity(tableName = "stock_move")
data class StockMoveLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    /** ISO 日期 */
    val date: String,
    val symbol: String,
    val name: String,
    val sourceAccountId: Long,
    val targetAccountId: Long,
    val valueOut: Long,
    val valueIn: Long,
    val transactionIds: String,
    val cashEntryIds: String
)
