package com.example.stock.core.domain.swing.model

/**
 * 首頁到期詢問用（2026-12-30）。
 * @param quarters 已結束還沒結算的季，由舊到新
 * @param needsLegacyOwner 舊紀錄還沒確認是哪個帳戶的：先確認才能結算，這時 [quarters] 是空的
 */
data class SwingDueStatus(
    val quarters: List<SwingQuarter> = emptyList(),
    val needsLegacyOwner: Boolean = false
)
