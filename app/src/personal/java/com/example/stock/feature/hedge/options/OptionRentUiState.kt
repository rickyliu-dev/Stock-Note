package com.example.stock.feature.hedge.options

import com.example.stock.core.domain.hedge.model.OptionRentOverview

/** 選擇權收租頁的狀態（卡 57）；overview 為 null 代表還在讀取 */
data class OptionRentUiState(
    val overview: OptionRentOverview? = null
)
