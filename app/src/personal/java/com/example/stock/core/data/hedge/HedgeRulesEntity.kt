package com.example.stock.core.data.hedge

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * hedge_rules 表：避險規則參數，固定只有一列（id = 1）。
 * 沒有資料列時 Repository 回傳 HedgeRules 的預設值，第一次修改才寫入。
 *
 * 比例類用 bp（0.01%）存成整數：2500 = 25%。
 */
@Entity(tableName = "hedge_rules")
data class HedgeRulesEntity(
    @PrimaryKey
    val id: Long = SINGLE_ROW_ID,
    @ColumnInfo(defaultValue = "2500")
    val lowerBandBp: Long = 2500L,
    @ColumnInfo(defaultValue = "3500")
    val upperBandBp: Long = 3500L,
    @ColumnInfo(defaultValue = "3000")
    val targetBp: Long = 3000L,
    @ColumnInfo(defaultValue = "1000")
    val rebalanceTriggerBp: Long = 1000L,
    @ColumnInfo(defaultValue = "200")
    val maintenanceFloorPct: Long = 200L,
    @ColumnInfo(defaultValue = "300")
    val maintenanceBasePct: Long = 300L,
    @ColumnInfo(defaultValue = "SRF")
    val defaultContractCode: String = "SRF"
) {
    companion object {
        const val SINGLE_ROW_ID = 1L
    }
}
