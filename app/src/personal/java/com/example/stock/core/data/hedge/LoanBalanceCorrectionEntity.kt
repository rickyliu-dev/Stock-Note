package com.example.stock.core.data.hedge

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * loan_balance_correction 表（v33，2026-12-22）：貸款的剩餘本金校正（銀行顯示的數字），一次一列；2026-12-24 起質押也用，balance 是未付利息。
 * debtId 對應 debt_record.id（不建外鍵，刪貸款時 DebtDao 一起刪）；日期存 ISO 字串 yyyy-MM-dd。
 */
@Entity(tableName = "loan_balance_correction")
data class LoanBalanceCorrectionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val debtId: Long,
    val date: String,
    /** 那天銀行顯示的剩餘本金（元） */
    val balance: Long
)
