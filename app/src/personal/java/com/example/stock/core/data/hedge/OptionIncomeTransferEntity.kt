package com.example.stock.core.data.hedge

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * option_income_transfer 表（v17，卡 57；v18 加 coreTransactionId）：收租錢的可花／買回現貨／捐款紀錄。
 * 可花、捐款只記錄；買回和核心的現貨買進成對記錄，不建外鍵。
 */
@Entity(tableName = "option_income_transfer")
data class OptionIncomeTransferEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    /** ISO 日期 */
    val date: String,
    /** SPEND（可花）／BUY_BACK（買回現貨）／DONATE（捐款） */
    val kind: String,
    /** 元，> 0 */
    val amount: Long,
    val note: String,
    /** 核心那筆現貨買進的 id（只有買回有）；核心那筆被刪掉時保留原值 */
    val coreTransactionId: Long? = null
)
