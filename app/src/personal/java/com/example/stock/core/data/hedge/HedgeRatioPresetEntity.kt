package com.example.stock.core.data.hedge

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * hedge_ratio_preset 表（v24，2026-12-17）：空單比例預設組，三個比例一組。
 * 比例用 bp（0.01%）存成整數：2500 = 25%。選中哪一組記在 hedge_rules.selectedRatioPresetId。
 */
@Entity(tableName = "hedge_ratio_preset")
data class HedgeRatioPresetEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val lowerBandBp: Long,
    val targetBp: Long,
    val upperBandBp: Long
)
