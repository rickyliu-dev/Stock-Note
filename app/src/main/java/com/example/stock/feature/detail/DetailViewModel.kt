package com.example.stock.feature.detail

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.model.Account
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.repository.SettingsRepository
import com.example.stock.core.domain.repository.TransactionRepository
import com.example.stock.core.domain.GetStockInventoryUseCase
import com.example.stock.core.domain.HoldingDaysCalculator
import com.example.stock.core.domain.stockmove.MoveTransactionsUseCase
import com.example.stock.core.domain.stockmove.StockMovePreview
import com.example.stock.core.domain.stockmove.StockMoveResult
import com.example.stock.core.domain.model.LotProfit
import com.example.stock.core.domain.model.StockPosition
import com.example.stock.core.ui.component.toCurrencyString
import com.example.stock.core.ui.theme.LossColor
import com.example.stock.core.ui.theme.ProfitColor
import com.example.stock.core.ui.component.item.DashboardMetric
import com.example.stock.feature.detail.component.ProfitDisplay
import com.example.stock.feature.detail.component.StockSummary
import com.example.stock.feature.move.StockMoveTexts
import com.example.stock.navigation.AllScreens
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import javax.inject.Inject

/**
 * 詳情頁 ViewModel (重構後：引用統一損益算法，確保資料一致)
 */
@HiltViewModel
class DetailViewModel @Inject constructor(
    private val repository: TransactionRepository,
    private val settingsRepository: SettingsRepository,
    private val getStockInventoryUseCase: GetStockInventoryUseCase,
    private val moveTransactions: MoveTransactionsUseCase,
    savedStateHandle: SavedStateHandle
) : ViewModel() {
    val symbol: String = savedStateHandle[AllScreens.Companion.ARG_SYMBOL] ?: ""

    // 1. 取得目前選中的帳戶 ID
    val currentAccountId: StateFlow<Long> = settingsRepository.currentAccountIdFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1L)

    val compactTransactionCard: StateFlow<Boolean> = settingsRepository.compactTransactionCardFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    // 累積／庫存損益模式跟隨首頁目前帳戶的切換 (每個帳戶各記一份，存在設定裡)
    val isCumulativeFlow: StateFlow<Boolean> = settingsRepository.cumulativeProfitModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    var isSelectionMode by mutableStateOf(false)
        private set

    var selectedIds by mutableStateOf(emptySet<Long>())
        private set

    // 帳戶 ID 與該帳戶的交易一起傳遞，確保計算時兩者一定屬於同一個帳戶
    @OptIn(ExperimentalCoroutinesApi::class)
    private val accountTransactions: StateFlow<Pair<Long, List<TransactionItem>>?> =
        settingsRepository.currentAccountIdFlow
            .flatMapLatest { accountId ->
                // 直接由資料庫篩選帳戶與股票代號
                val transactions = if (symbol == "CASH") {
                    repository.transactionsByAccount(accountId)
                } else {
                    repository.transactionsBySymbol(accountId, symbol)
                }
                transactions.map { accountId to it }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // 所有的相關交易 (用於列表顯示)
    val relatedTransactions: StateFlow<List<TransactionItem>> = accountTransactions
        .map { it?.second ?: emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // 核心數據流：調用統一的 UseCase
    private val positionState: StateFlow<StockPosition?> = combine(
        accountTransactions.filterNotNull(),
        repository.stockPricesFlow,
        settingsRepository.twSettingsFlow,
        settingsRepository.costBasisMethodFlow,
        repository.allAccounts
    ) { (accId, transactions), quotes, settings, method, accounts ->
        if (symbol == "CASH") {
            // 現金帳戶特殊處理
            val calcResult = getStockInventoryUseCase(transactions, quotes, settings, method)
            val currentAccount = accounts.find { it.id == accId }
            val balance = calcResult.cashBalance(currentAccount?.initialBalance ?: 0.0)
            
            StockPosition(
                symbol = "CASH",
                name = "現金帳戶",
                currentPrice = balance,
                netMarketValue = balance,
                yesterdayNetValue = balance
            )
        } else {
            val calcResult = getStockInventoryUseCase(transactions, quotes, settings, method)
            calcResult.positions[symbol]
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // 每筆買入的預估損益 (key 為買入交易 id)；設定關閉時為空，卡片就不顯示
    val lotProfits: StateFlow<Map<Long, LotProfit>> = combine(
        positionState,
        settingsRepository.showLotProfitFlow
    ) { pos, show ->
        if (show && symbol != "CASH") pos?.lotProfits.orEmpty() else emptyMap()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // 交易清單：累積模式列全部紀錄，庫存模式只列還在手上的買入 (像券商庫存明細)
    val transactionRows: StateFlow<List<TransactionRow>> = combine(
        relatedTransactions,
        positionState,
        isCumulativeFlow
    ) { transactions, pos, isCum ->
        TransactionRowsBuilder.build(
            transactions = transactions,
            openLots = pos?.openLots.orEmpty(),
            inventoryMode = !isCum && symbol != "CASH"
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // 為了相容現有的 UI Component，將 StockPosition 映射回 StockSummary
    val baseSummary: StateFlow<StockSummary> = positionState.map { pos ->
        pos?.let {
            StockSummary(
                remainingShares = it.shares,
                avgCost = it.avgCost,
                totalBuyAmount = it.totalBuyAmount,
                totalSellAmount = it.totalSellAmount,
                dividendAmount = it.dividendAmount,
                currentPrice = it.currentPrice,
                yesterdayPrice = it.yesterdayPrice,
                netMarketValue = it.netMarketValue,
                yesterdayNetValue = it.yesterdayNetValue,
                buyShares = it.buyShares,
                sellShares = it.sellShares,
                avgBuyAmount = it.avgBuyPrice
            )
        } ?: StockSummary()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StockSummary())

    val cumulativeProfit: StateFlow<ProfitDisplay> = combine(
        positionState,
        settingsRepository.includeDividendsFlow,
        isCumulativeFlow
    ) { pos, includeDiv, isCum ->
        if (pos == null) return@combine ProfitDisplay("0", "0.00%", Color.Black, 0.0)
        
        if (symbol == "CASH") {
            return@combine ProfitDisplay(
                amountText = pos.netMarketValue.toCurrencyString(0),
                percentageText = "帳戶餘額",
                color = Color.Black,
                rawValue = pos.netMarketValue
            )
        }

        // 根據新邏輯計算：(未實現 + [若累積模式則加已實現]) + [若含息則加股息]
        val base = pos.unrealizedProfit + (if (isCum) pos.realizedProfit else 0.0)
        val profit = if (includeDiv) base + pos.dividendAmount else base

        // 修正分母邏輯：累積模式下使用總投入金額 (totalBuyAmount) 作為分母
        val denominator = if (isCum) {
            pos.totalBuyAmount
        } else {
            if (pos.shares > 0.0001) pos.totalCost else pos.totalBuyAmount
        }
        val profitPercent = if (denominator > 0.01) (profit / denominator) * 100 else 0.0

        val color = when {
            profit > 0.01 -> ProfitColor
            profit < -0.01 -> LossColor
            else -> Color.Black
        }

        val prefix = if (profit > 0.01) "+" else ""
        ProfitDisplay(
            amountText = "$prefix${profit.toCurrencyString(0)}",
            percentageText = "$prefix${profitPercent.toCurrencyString(2)}%",
            color = color,
            rawValue = profit
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ProfitDisplay("0", "0.00%", Color.Black, 0.0))

    // 持有天數：從這一輪持有的開始日算到今天
    private val holdingDays: Flow<Int> = relatedTransactions.map { transactions ->
        HoldingDaysCalculator.holdingDays(
            transactions,
            Clock.System.todayIn(TimeZone.currentSystemDefault())
        )
    }

    // 資訊看板內容 (版面由 SettingsRepository 提供，已補齊新項目；與設定頁預覽共用同一套轉換)
    val dashboardDisplayItems: StateFlow<List<DashboardMetric>> = combine(
        positionState,
        settingsRepository.dashboardSettingsFlow,
        settingsRepository.includeDividendsFlow,
        isCumulativeFlow,
        holdingDays
    ) { pos, layout, includeDiv, isCum, days ->
        if (symbol == "CASH" || pos == null) return@combine emptyList()
        DashboardMetricsBuilder.build(layout, pos, includeDiv, isCum, days)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val stockName = relatedTransactions.map { 
        if (symbol == "CASH") "現金帳戶"
        else it.firstOrNull()?.name ?: symbol 
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), if (symbol == "CASH") "現金帳戶" else symbol)

    fun deleteTransaction(t: TransactionItem) = viewModelScope.launch { repository.deleteTransactionById(t.id) }
    
    fun toggleSelection(id: Long) {
        selectedIds = if (selectedIds.contains(id)) selectedIds - id else selectedIds + id
        if (selectedIds.isEmpty()) isSelectionMode = false
    }

    fun enterSelectionMode(initialSelectedId: Long) {
        isSelectionMode = true
        selectedIds = setOf(initialSelectedId)
    }

    fun exitSelectionMode() {
        isSelectionMode = false
        selectedIds = emptySet()
    }

    fun deleteSelectedTransactions() {
        viewModelScope.launch {
            repository.deleteTransactionsByIds(selectedIds.toList())
            exitSelectionMode()
        }
    }

    /** 確認移動的視窗要顯示的內容，還沒寫入 */
    suspend fun previewMove(targetAccountId: Long): StockMovePreview? {
        val ids = selectedIds
        return moveTransactions.preview(settingsRepository.currentAccountIdFlow.first(), targetAccountId) { it.id in ids }
    }

    /** 要告訴使用者的話（移動後的紀錄沒存好） */
    val message = MutableSharedFlow<String>()

    /** 選的買賣紀錄換帳戶，兩邊的現金維持不變；選到的入金、出金、調整照樣連錢一起搬過去（2026-12-30） */
    fun moveSelectedTransactions(targetAccountId: Long) {
        viewModelScope.launch {
            val ids = selectedIds
            val result = moveTransactions(settingsRepository.currentAccountIdFlow.first(), targetAccountId) { it.id in ids }
            exitSelectionMode()
            if (result == StockMoveResult.MOVED_WITHOUT_RECORD) message.emit(StockMoveTexts.RECORD_FAILED)
        }
    }

    val allAccounts: StateFlow<List<Account>> = repository.allAccounts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}
