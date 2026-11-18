package com.example.stock.feature.hedge.futures

import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.model.FuturesManualPrice
import com.example.stock.core.domain.hedge.model.FuturesPositionValuation
import kotlinx.datetime.LocalDate

/**
 * 期貨部位頁的狀態。
 *
 * @param manualPrices 已輸入的手動現價（顯示「x 天前輸入」用）
 * @param today 新增／平倉時日期欄位的預設值
 */
data class FuturesPositionsUiState(
    val isLoading: Boolean = true,
    val open: List<FuturesPositionValuation> = emptyList(),
    val closed: List<FuturesPositionValuation> = emptyList(),
    val specs: List<FuturesContractSpec> = emptyList(),
    val manualPrices: List<FuturesManualPrice> = emptyList(),
    val today: LocalDate
)
