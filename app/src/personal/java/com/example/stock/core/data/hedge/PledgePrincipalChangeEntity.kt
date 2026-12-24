package com.example.stock.core.data.hedge

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * pledge_principal_change 表（v41，2026-12-24）：質押還款、再借的紀錄，一次一列；現在的借款金額在 debt_record.principal。
 * debtId 對應 debt_record.id（不建外鍵，刪質押時 DebtDao 一起刪）；日期存 ISO 字串 yyyy-MM-dd。
 */
@Entity(tableName = "pledge_principal_change")
data class PledgePrincipalChangeEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val debtId: Long,
    /** 從這天起用新的金額 */
    val date: String,
    /** 改之前的借款金額（元），0 = 之前沒有借款 */
    val before: Long
)
