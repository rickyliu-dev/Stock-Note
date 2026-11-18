package com.example.stock.feature.hedge.symbols

import com.example.stock.core.domain.hedge.model.HedgeSymbols

/** 避險標的設定頁的狀態；symbols 為 null 代表還在讀取 */
data class HedgeSymbolsUiState(
    val symbols: HedgeSymbols? = null
)
