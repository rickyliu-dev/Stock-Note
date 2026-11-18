package com.example.stock.core.data.hedge

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * margin_record 表：期貨帳戶的維持率紀錄。維持率不存，用算的（權益數 ÷ 原始保證金合計）。
 * 日期沿用核心 Transaction 的儲存方式：ISO 字串 yyyy-MM-dd。
 */
@Entity(tableName = "margin_record")
data class MarginRecordEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val date: String,
    /** 權益數（元） */
    val equity: Long,
    /** 原始保證金合計（元） */
    val originalMarginTotal: Long,
    val note: String
)
