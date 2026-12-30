package com.example.stock.core.data.hedge

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** option_rent_config 表（v17，卡 57；v20 加 strikeIntervalPoints；v21 加 donationStartYear；v44 加三種每口手續費）：選擇權收租參數，固定一列 id = 1；沒有資料列時用預設值 */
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
    /** 取利可用和退回的預留金裡可花的比例（bp），其餘買回現貨；只給之後記錄的用 */
    val takeProfitSpendBp: Long,
    /** 租金裡留存（下次虧損準備）的比例（bp） */
    val rentKeepBp: Long,
    /** 租金裡買回現貨的比例（bp），可花拿剩下的 */
    val rentBuyBackBp: Long,
    /** 每年捐款目標（元） */
    val donationYearlyTarget: Long,
    /** 履約價間距（點），建議 SC／SP 取整用；v20 加，舊資料預設 50 */
    @ColumnInfo(defaultValue = "50")
    val strikeIntervalPoints: Long = 50L,
    /** 捐款從哪一年開始算，null = 今年；v21 加 */
    val donationStartYear: Int? = null,
    /** 週三選每口手續費（元）；v44 加，舊資料預設 18 */
    @ColumnInfo(defaultValue = "18")
    val feeWednesday: Long = 18L,
    /** 週五選每口手續費（元）；v44 加，舊資料預設 12 */
    @ColumnInfo(defaultValue = "12")
    val feeFriday: Long = 12L,
    /** 月選每口手續費（元）；v44 加，舊資料預設 12 */
    @ColumnInfo(defaultValue = "12")
    val feeMonthly: Long = 12L
) {
    companion object {
        const val SINGLE_ROW_ID = 1L
    }
}
