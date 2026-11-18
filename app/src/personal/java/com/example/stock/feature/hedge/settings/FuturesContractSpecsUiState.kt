package com.example.stock.feature.hedge.settings

import com.example.stock.core.domain.hedge.model.FuturesContractSpec

/** 契約設定頁的狀態 */
data class FuturesContractSpecsUiState(
    val isLoading: Boolean = true,
    val specs: List<FuturesContractSpec> = emptyList()
)
