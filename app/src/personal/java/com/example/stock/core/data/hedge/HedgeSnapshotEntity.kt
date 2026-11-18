package com.example.stock.core.data.hedge

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * hedge_snapshot 表：避險週快照，主鍵 date（同一天再存就覆蓋）。
 */
@Entity(tableName = "hedge_snapshot")
data class HedgeSnapshotEntity(
    /** ISO 字串 yyyy-MM-dd */
    @PrimaryKey
    val date: String,
    /** 避險基礎（元） */
    val weightedBaseValue: Long,
    /** 淨空單名目（元） */
    val shortNotional: Long,
    /** 避險比例（bp） */
    val ratioBp: Long,
    /** 淨空單口數 */
    val shortLots: Long,
    /** 維持率（%，無條件捨去到整數）；沒有維持率紀錄時為 null */
    val maintenancePct: Long?
)
