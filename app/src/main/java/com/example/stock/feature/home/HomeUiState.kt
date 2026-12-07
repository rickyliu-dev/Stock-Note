package com.example.stock.feature.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.example.stock.feature.home.component.PortfolioSummary
import com.example.stock.feature.home.component.StockDisplayItem
import kotlinx.coroutines.flow.*

data class HomeUiState(
    val summary: PortfolioSummary = PortfolioSummary(),
    val activeList: List<StockDisplayItem> = emptyList(),
    val closedList: List<StockDisplayItem> = emptyList(),
    val activeTotalCount: Int = 0,
    val closedTotalCount: Int = 0,
    val heldSymbols: List<String> = emptyList(),
    val isLoading: Boolean = true,
    val currentAccountId: Long = 1L
)
