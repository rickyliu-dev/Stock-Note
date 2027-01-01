package com.example.stock.feature.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.example.stock.core.domain.model.TransactionItem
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
    val currentAccountId: Long = 1L,
    // 損益顯示模式，跟 currentAccountId 是同一個帳戶的：true＝累積損益、false＝庫存損益
    val isCumulative: Boolean = true,
    // 算出這份總覽時用的全部交易：寫今天的走勢點時，用來確認點是不是包含最新的改動
    val transactions: List<TransactionItem> = emptyList()
) {
    /** 有過股票交易（賣光也算） */
    val hasStockHistory: Boolean get() = activeTotalCount + closedTotalCount > 0
}
