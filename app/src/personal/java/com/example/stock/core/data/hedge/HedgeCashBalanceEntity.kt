package com.example.stock.core.data.hedge

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * hedge_cash_balance 表（v4，輔助 A）：資金試算用的手動輸入金額，固定只有一列（id = 1），每次覆蓋只存最新值。
 * 沒有資料列時視為 0，畫面提示「尚未輸入」。
 */
@Entity(tableName = "hedge_cash_balance")
data class HedgeCashBalanceEntity(
    @PrimaryKey
    val id: Long = SINGLE_ROW_ID,
    /** 活存（元） */
    val demandDeposit: Long,
    /** 空單取利未買餘額（元） */
    val shortProfitUnspent: Long,
    /** 輸入時間（epoch 毫秒） */
    val updatedAt: Long
) {
    companion object {
        const val SINGLE_ROW_ID = 1L
    }
}
