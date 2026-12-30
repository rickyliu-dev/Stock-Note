package com.example.stock.core.data.swing

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * swing_debt_repayment 表（HedgeDatabase v15，雜項 28）：季結算以外償還前季欠帳分紅。
 *
 * date 存 ISO 字串；transactionId 對應核心 transactions.id（無法建外鍵，可為 null）；
 * createdCoreWithdrawal = 1 代表那筆出金是 App 記的，刪除償還時一起刪。
 */
@Entity(tableName = "swing_debt_repayment")
data class SwingDebtRepaymentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val date: String,
    val amount: Long,
    val transactionId: Long?,
    val createdCoreWithdrawal: Boolean,
    val note: String,
    /** 哪個帳戶的欠帳（v42），0 = 舊紀錄還沒確認 */
    @ColumnInfo(defaultValue = "0")
    val accountId: Long
)
