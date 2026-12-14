package com.example.stock.feature.hedge.options

import com.example.stock.core.domain.hedge.model.HedgeSymbolRow
import com.example.stock.core.domain.hedge.model.OptionRentOverview

/**
 * 選擇權收租頁的狀態（卡 57）；overview 為 null 代表還在讀取。
 *
 * @param buyBackCandidates 記錄買回時可選的標的：新台幣帳戶裡有持股或有勾選計入避險的標的
 * @param accountNames 帳戶 id → 名稱
 */
data class OptionRentUiState(
    val overview: OptionRentOverview? = null,
    val buyBackCandidates: List<HedgeSymbolRow> = emptyList(),
    val accountNames: Map<Long, String> = emptyMap()
)
