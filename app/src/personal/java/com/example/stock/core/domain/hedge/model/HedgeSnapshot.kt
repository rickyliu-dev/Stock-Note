package com.example.stock.core.domain.hedge.model

import kotlinx.datetime.LocalDate

/**
 * 避險週快照（避險功能架構 5.8）。以日期為鍵，同一天再存就覆蓋。
 *
 * @param maintenancePct 維持率（%，無條件捨去到整數）；沒有維持率紀錄時為 null
 */
data class HedgeSnapshot(
    val date: LocalDate,
    val weightedBaseValue: Long,
    val shortNotional: Long,
    val ratioBp: Long,
    val shortLots: Long,
    val maintenancePct: Long?
)
