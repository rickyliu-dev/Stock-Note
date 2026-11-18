package com.example.stock.core.data.hedge

import androidx.room.Entity

/**
 * futures_manual_price 表：手動輸入的期貨現價，以「契約＋月份」為單位，主鍵 (contractCode, contractMonth)。
 */
@Entity(
    tableName = "futures_manual_price",
    primaryKeys = ["contractCode", "contractMonth"]
)
data class FuturesManualPriceEntity(
    val contractCode: String,
    /** yyyyMM，例如 202612 */
    val contractMonth: String,
    /** 價格 ×100（102.50 → 10250） */
    val priceTimes100: Long,
    /** 輸入時間（epoch 毫秒） */
    val updatedAt: Long
)
