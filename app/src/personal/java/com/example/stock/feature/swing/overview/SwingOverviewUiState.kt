package com.example.stock.feature.swing.overview

import com.example.stock.core.domain.swing.model.SwingOverview
import com.example.stock.core.domain.swing.model.SwingQuarter

/**
 * 季結算總覽頁的狀態（卡 41）；overview 為 null 代表還在讀取。
 * @param firstQuarter 還沒有任何結算紀錄時，要補登的季（預設上一季，可以往前後調）
 */
data class SwingOverviewUiState(
    val overview: SwingOverview? = null,
    val firstQuarter: SwingQuarter? = null
)
