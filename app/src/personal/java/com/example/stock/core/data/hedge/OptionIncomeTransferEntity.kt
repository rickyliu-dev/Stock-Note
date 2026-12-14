package com.example.stock.core.data.hedge

import androidx.room.Entity
import androidx.room.PrimaryKey

/** option_income_transfer 表（v17，卡 57）：收租可用資金的可花／買回現貨／捐款紀錄，只記錄，不寫核心帳戶 */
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
    val note: String
)
