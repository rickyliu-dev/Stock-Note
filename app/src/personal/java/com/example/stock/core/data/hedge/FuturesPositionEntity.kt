package com.example.stock.core.data.hedge

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * futures_position 表：期貨部位，一列 = 同一次進場的口數。
 *
 * contractCode 對應 futures_contract_spec.code，但不建外鍵（刪除契約設定前由 Repository 檢查）。
 * 日期沿用核心 Transaction 的儲存方式：ISO 字串 yyyy-MM-dd。
 */
@Entity(tableName = "futures_position")
data class FuturesPositionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val contractCode: String,
    /** yyyyMM */
    val contractMonth: String,
    /** SHORT／LONG */
    val side: String,
    val lots: Long,
    val openDate: String,
    /** 進場價 ×100 */
    val openPriceTimes100: Long,
    /** 進場手續費＋稅（元） */
    val openFeeAndTax: Long,
    /** null = 未平倉 */
    val closeDate: String?,
    val closePriceTimes100: Long?,
    val closeFeeAndTax: Long?,
    val note: String,
    /** 除息調整（元，≥ 0），v19 加；空單是被扣的、多單是拿到的 */
    @ColumnInfo(defaultValue = "0")
    val dividendAdjustment: Long = 0L
)
