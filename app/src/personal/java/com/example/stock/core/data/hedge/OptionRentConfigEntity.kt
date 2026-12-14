package com.example.stock.core.data.hedge

import androidx.room.Entity
import androidx.room.PrimaryKey

/** option_rent_config 表（v17，卡 57）：選擇權收租參數，固定一列 id = 1；沒有資料列時用預設值 */
@Entity(tableName = "option_rent_config")
data class OptionRentConfigEntity(
    @PrimaryKey
    val id: Long = SINGLE_ROW_ID,
    /** 每點金額（元） */
    val pointValue: Long,
    /** 履約價距離幅度（bp） */
    val strikeDistanceBp: Long,
    /** 虧損佔比上限（bp） */
    val lossShareBp: Long,
    /** 取利倍數 ×100：建議取利 = 最大虧損 × 倍數 */
    val takeProfitMultipleTimes100: Long,
    /** 可用資金裡可花的比例（bp），其餘買回現貨 */
    val spendBp: Long
) {
    companion object {
        const val SINGLE_ROW_ID = 1L
    }
}
