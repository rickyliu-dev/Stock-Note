package com.example.stock.core.data.swing

import androidx.room.Entity

/**
 * swing_settlement_allocation 表（HedgeDatabase v11，卡 41）：某一季提領分配的明細（凍結值），
 * 主鍵 (accountId, year, quarter, sortOrder)。不建外鍵（hedge.db 的慣例），刪除結算時由 SwingSettlementDao 一併刪除。
 */
@Entity(tableName = "swing_settlement_allocation", primaryKeys = ["accountId", "year", "quarter", "sortOrder"])
data class SwingSettlementAllocationEntity(
    val accountId: Long,
    val year: Int,
    val quarter: Int,
    val sortOrder: Int,
    val name: String,
    val ratioBp: Long,
    /** floor(M × ratioBp / 10000) */
    val amount: Long
)
