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
    val note: String,
    /** 輸入時 App 算的期貨累計損益（元）；v23 加的，舊紀錄是 null */
    val futuresPnlAtRecord: Long? = null,
    /** 輸入時的期貨淨入金（入金 − 出金，元）；v23 加的，舊紀錄是 null */
    val netTransfersAtRecord: Long? = null
)
