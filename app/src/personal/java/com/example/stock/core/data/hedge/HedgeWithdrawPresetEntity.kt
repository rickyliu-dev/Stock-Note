package com.example.stock.core.data.hedge

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * hedge_withdraw_preset 表（v27，2026-12-18）：出金門檻預設組，維持率下限、基準、出金門檻三個百分比一組。
 * 百分比存整數：300 = 300%。選中哪一組記在 hedge_rules.selectedWithdrawPresetId。
 */
@Entity(tableName = "hedge_withdraw_preset")
data class HedgeWithdrawPresetEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val maintenanceFloorPct: Long,
    val maintenanceBasePct: Long,
    val withdrawTriggerPct: Long
)
