package com.example.stock.core.data.hedge

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * loan_rate_change 表（v29，2026-12-20）：貸款的利率調整，一次調整一列；2026-12-24 起質押也用。
 * debtId 對應 debt_record.id（不建外鍵，刪貸款時 DebtDao 一起刪）；日期存 ISO 字串 yyyy-MM-dd。
 */
@Entity(tableName = "loan_rate_change")
data class LoanRateChangeEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val debtId: Long,
    val effectiveDate: String,
    /** 新的年利率 ppm（v32 以前是 bp 欄位 annualRateBp） */
    val annualRatePpm: Long,
    /** 調整後銀行的月付金；null = 用剩餘本金和剩下的期數算 */
    val monthlyPayment: Long?
)
