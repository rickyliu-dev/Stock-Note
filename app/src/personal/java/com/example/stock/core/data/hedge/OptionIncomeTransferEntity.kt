package com.example.stock.core.data.hedge

import androidx.room.Entity
import androidx.room.PrimaryKey

/** option_income_transfer 表（v17，卡 57）：收租資金的取利實收／提領／回補紀錄，只記錄，不寫核心帳戶 */
@Entity(tableName = "option_income_transfer")
data class OptionIncomeTransferEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    /** ISO 日期 */
    val date: String,
    /** TAKE_PROFIT（取利實收）／WITHDRAW（提領）／REPLENISH（回補） */
    val kind: String,
    /** 元，> 0 */
    val amount: Long,
    val note: String
)
