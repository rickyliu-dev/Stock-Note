package com.example.stock.core.data.swing

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * swing_withdrawal_mark 表（HedgeDatabase v11，卡 41）：把核心的某筆「出金」標記成哪一季的分紅提領。
 *
 * transactionId 對應核心 transactions.id（無法建外鍵）；被標記的出金不算進當季新投入資金 C。
 * 核心那筆出金被刪除時這裡不會自動刪，查詢時找不到交易就忽略，結算頁顯示警告。
 */
@Entity(
    tableName = "swing_withdrawal_mark",
    indices = [Index(value = ["year", "quarter"])]
)
data class SwingWithdrawalMarkEntity(
    @PrimaryKey
    val transactionId: Long,
    val year: Int,
    val quarter: Int,
    /** 哪個帳戶的結算（v42），0 = 舊紀錄還沒確認 */
    @ColumnInfo(defaultValue = "0")
    val accountId: Long
)
