package com.example.stock.core.data.hedge

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * hedge_decision_log 表（v29，2026-12-19）：切換空單比例或出金門檻預設組時記一筆，原因選填。
 * 日期存 ISO 字串；createdAtEpochMs 是切換時刻（排序、顯示時間用）；kind 存 HedgeDecisionKind 的名稱。
 * 預設組的名稱和數字抄一份存起來，fromPresetId／toPresetId 不建外鍵（那一組刪掉後紀錄照留）。
 */
@Entity(tableName = "hedge_decision_log")
data class HedgeDecisionLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val date: String,
    val createdAtEpochMs: Long,
    val kind: String,
    val fromPresetId: Long?,
    val fromName: String?,
    val fromSummary: String,
    val toPresetId: Long,
    val toName: String,
    val toSummary: String,
    val reason: String,
    val maintenancePctTimes100: Long?,
    val hedgeRatioBp: Long?
)
