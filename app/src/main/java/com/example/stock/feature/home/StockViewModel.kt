package com.example.stock.feature.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.quote.StockQuote
import com.example.stock.core.domain.model.Account
import com.example.stock.core.domain.model.AssetHistoryRange
import com.example.stock.core.domain.repository.AssetHistoryRepository
import com.example.stock.core.domain.model.HomeSort
import com.example.stock.core.domain.model.HomeSortOrder
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.repository.SettingsRepository
import com.example.stock.core.domain.repository.TransactionRepository
import com.example.stock.core.domain.GetStockInventoryUseCase
import com.example.stock.core.domain.QuoteRefreshHook
import com.example.stock.core.domain.TwMarketHours
import com.example.stock.core.domain.asset.AssetChartMode
import com.example.stock.core.domain.asset.AssetHistoryPoint
import com.example.stock.core.domain.asset.AssetSnapshotValues
import com.example.stock.core.domain.asset.RecordTodayAssetSnapshotUseCase
import com.example.stock.core.domain.quote.QuoteOriginStore
import com.example.stock.core.domain.quote.QuotePolling
import com.example.stock.core.domain.quote.RefreshQuotesUseCase
import com.example.stock.core.domain.quote.TwSymbol
import com.example.stock.core.domain.quote.TwTradingSession
import com.example.stock.core.domain.stockmove.MoveTransactionsUseCase
import com.example.stock.core.domain.stockmove.StockMovePreview
import com.example.stock.core.domain.stockmove.StockMoveResult
import com.example.stock.feature.home.component.PortfolioSummary
import com.example.stock.feature.home.component.StockDisplayItem
import com.example.stock.feature.move.StockMoveTexts
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn
import java.time.Instant
import java.time.ZonedDateTime
import javax.inject.Inject

@HiltViewModel
class StockViewModel @Inject constructor(
    private val repository: TransactionRepository,
    private val settingsRepository: SettingsRepository,
    private val refreshQuotes: RefreshQuotesUseCase,
    quoteOriginStore: QuoteOriginStore,
    private val clock: Clock,
    private val getStockInventoryUseCase: GetStockInventoryUseCase,
    private val assetHistoryRepository: AssetHistoryRepository,
    private val recordTodayAssetSnapshot: RecordTodayAssetSnapshotUseCase,
    private val quoteRefreshHooks: Set<@JvmSuppressWildcards QuoteRefreshHook>,
    private val moveTransactions: MoveTransactionsUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    val allAccounts: StateFlow<List<Account>> = repository.allAccounts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
        
    val portfolioSummary: StateFlow<PortfolioSummary> = uiState.map { it.summary }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PortfolioSummary())
        
    // 搜尋框直接綁定輸入值，不等背景計算完成，避免打字掉字或游標跳動
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val currentAccountId: StateFlow<Long> = uiState.map { it.currentAccountId }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1L)
        
    val includeDividends: StateFlow<Boolean> = settingsRepository.includeDividendsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    // 顯示設定（雜項 14）：最後更新時間、報價來源標籤
    val showLastUpdateTime: StateFlow<Boolean> = settingsRepository.showLastUpdateTimeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val showQuoteLabel: StateFlow<Boolean> = settingsRepository.showQuoteLabelFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)
    
    val assetDistribution = MutableStateFlow<Map<String, Double>>(emptyMap())

    // 資產走勢圖：目前帳戶在選定範圍內的每日總資產
    private val _assetRange = MutableStateFlow(AssetHistoryRange.MONTH)
    val assetRange: StateFlow<AssetHistoryRange> = _assetRange.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val assetHistory: StateFlow<List<AssetHistoryPoint>> = combine(
        settingsRepository.currentAccountIdFlow.flatMapLatest { assetHistoryRepository.snapshots(it) },
        _assetRange
    ) { snapshots, range ->
        range.filter(snapshots, today()).map {
            AssetHistoryPoint(date = it.date, totalAssets = it.totalAssets, investedCapital = it.investedCapital)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectAssetRange(range: AssetHistoryRange) {
        _assetRange.value = range
    }

    // 資產走勢圖顯示總資產或累積損益（雜項 12），預設總資產
    private val _assetChartMode = MutableStateFlow(AssetChartMode.TOTAL_ASSETS)
    val assetChartMode: StateFlow<AssetChartMode> = _assetChartMode.asStateFlow()

    fun selectAssetChartMode(mode: AssetChartMode) {
        _assetChartMode.value = mode
    }
    val isUpdating = MutableStateFlow(false)
    
    val activeStockList: StateFlow<List<StockDisplayItem>> = uiState.map { it.activeList }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
        
    val closedStockList: StateFlow<List<StockDisplayItem>> = uiState.map { it.closedList }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // 分頁標籤用的總數 (不受搜尋篩選影響)
    val activeTotalCount: StateFlow<Int> = uiState.map { it.activeTotalCount }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val closedTotalCount: StateFlow<Int> = uiState.map { it.closedTotalCount }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
        
    // 第一次計算完成前為 true，避免清單還沒算好就閃出空白提示
    val isLoading: StateFlow<Boolean> = uiState.map { it.isLoading }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val isCashManagementEnabled = MutableStateFlow(false)
    val lastUpdateTimestamp = MutableStateFlow(0L)

    // 上一次完整更新（含美股與備援）；輪詢不算，不然 5 分鐘一次的完整更新永遠不會觸發
    @Volatile
    private var lastFullUpdate = 0L

    val toastMessage = MutableSharedFlow<String>()

    // 累積／庫存損益模式：每個帳戶各記一份，存在設定裡；詳情頁跟著同一個設定，重開 App 也會保留。
    // 跟帳戶、金額一起從 uiState 取，切換帳戶時不會先閃出上一個帳戶的模式
    val isCumulative: StateFlow<Boolean> = uiState.map { it.isCumulative }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    /** 切換畫面上這個帳戶的模式，其他帳戶不變 */
    fun toggleProfitMode() {
        val shown = _uiState.value
        if (shown.isLoading) return // 還不知道目前是哪個帳戶
        viewModelScope.launch {
            settingsRepository.setCumulativeProfitMode(shown.currentAccountId, !shown.isCumulative)
        }
    }

    var isSelectionMode by mutableStateOf(false)
    private val _selectedSymbols = mutableStateOf(setOf<String>())
    val selectedSymbols: Set<String> get() = _selectedSymbols.value

    private val _stockQuotes = MutableStateFlow<Map<String, StockQuote>>(emptyMap())

    /** 代號 → 價格旁的來源與時間 */
    val quoteLabels: StateFlow<Map<String, String>> =
        combine(_stockQuotes, quoteOriginStore.origins) { quotes, origins ->
            val today = taipeiNow().date
            quotes.mapNotNull { (symbol, quote) ->
                QuoteLabelFormatter.format(quote.currentPrice, origins[symbol], today)?.let { symbol to it }
            }.toMap()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    init {
        setupDataStreams()
        loadInitialData()
        startAutoUpdateCycle()
        startAssetSnapshotRecorder()
    }

    private fun today(): LocalDate = Clock.System.todayIn(TimeZone.currentSystemDefault())

    /**
     * 記錄今天的總資產：總覽變動後等 3 秒沒有再變才寫入，避免更新股價時逐檔寫入
     * 同一天會覆蓋為最後一次的數值。
     * 交易有改動時，就算總覽數字剛好一樣也重寫一次，走勢的重算提醒才知道當天的改動已經寫進去（2027-01-01）。
     * 有過股票交易的帳戶即使賣光（總資產 0）也記錄，走勢圖畫 0（2026-12-04 使用者決定）；完全沒交易的空帳戶不記錄
     */
    @OptIn(FlowPreview::class)
    private fun startAssetSnapshotRecorder() {
        _uiState
            .filter { !it.isLoading }
            .distinctUntilChanged { old, new ->
                old.currentAccountId == new.currentAccountId && old.summary == new.summary &&
                    old.hasStockHistory == new.hasStockHistory && old.transactions == new.transactions
            }
            .debounce(3000)
            .onEach { state ->
                val summary = state.summary
                if (state.hasStockHistory || summary.totalAssets != 0.0) {
                    recordTodayAssetSnapshot(
                        accountId = state.currentAccountId,
                        values = AssetSnapshotValues(
                            totalAssets = summary.totalAssets,
                            cashBalance = summary.cashBalance,
                            // 投入本金＝總資產 − 累積損益（雜項 12），含不含股息跟著首頁「含息」開關
                            investedCapital = summary.totalAssets - summary.cumulativeProfit
                        ),
                        transactions = state.transactions
                    )
                }
            }
            .launchIn(viewModelScope)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun setupDataStreams() {
        // 第一層：交易紀錄 → 庫存 (最耗時，只在交易、帳戶或成本計算方式改變時重算)
        // 只向資料庫查詢目前帳戶的交易；切換帳戶時取消舊查詢
        val baseInventoryFlow = settingsRepository.currentAccountIdFlow
            .flatMapLatest { accId ->
                combine(
                    repository.transactionsByAccount(accId),
                    settingsRepository.costBasisMethodFlow
                ) { accountTx, method ->
                    Triple(
                        accId,
                        accountTx,
                        getStockInventoryUseCase.calculateBase(
                            allTransactions = accountTx,
                            method = method
                        )
                    )
                }
            }

        // 第二層：套用股價與手續費設定 (股價更新時只重算這層)
        val calcResultFlow = combine(
            baseInventoryFlow,
            _stockQuotes,
            settingsRepository.twSettingsFlow
        ) { (accId, accountTx, base), quotes, settings ->
            Triple(accId, accountTx, getStockInventoryUseCase.evaluate(base, quotes, settings))
        }

        // 搜尋與排序合併成一個來源 (combine 最多只能直接帶 5 個 Flow)
        val queryAndSortFlow = combine(_searchQuery, settingsRepository.homeSortFlow, ::Pair)

        // 第三層：顯示用的清單與總覽 (切換模式、搜尋、排序時只重算這層)
        combine(
            calcResultFlow,
            settingsRepository.includeDividendsFlow,
            repository.allAccounts,
            queryAndSortFlow,
            settingsRepository.accountProfitModesFlow
        ) { (accId, accountTx, calcResult), includeDiv, accounts, (rawQuery, sort), profitModes ->
            val isCum = profitModes.isCumulative(accId)
            val query = rawQuery.trim()
            val currentAccount = accounts.find { it.id == accId }

            val fullStockList = calcResult.positions.values.map { pos ->
                // 持股中與已清倉各自用自己的損益公式 (與目前選中哪個分頁無關)
                val isActive = pos.shares > 0
                val currentProfit = if (isActive) {
                    // 持股中：基礎 (未實現 + 若累積則加已實現) + 若含息則加股息
                    val base = pos.unrealizedProfit + (if (isCum) pos.realizedProfit else 0.0)
                    if (includeDiv) base + pos.dividendAmount else base
                } else {
                    // 已清倉：已實現 + 若含息則加股息
                    if (includeDiv) pos.realizedProfit + pos.dividendAmount else pos.realizedProfit
                }

                StockDisplayItem(
                    symbol = pos.symbol,
                    name = pos.name,
                    shares = pos.shares,
                    currentPrice = pos.currentPrice,
                    change = pos.currentPrice - pos.yesterdayPrice,
                    changePercent = if (pos.yesterdayPrice > 0) ((pos.currentPrice - pos.yesterdayPrice) / pos.yesterdayPrice) * 100 else 0.0,
                    avgCost = pos.avgCost,
                    profit = currentProfit,
                    profitPercent = when {
                        isActive -> {
                            val denominator = if (isCum) {
                                pos.totalBuyAmount
                            } else {
                                if (pos.shares > 0.0001) pos.totalCost else pos.totalBuyAmount
                            }
                            if (denominator > 0.01) (currentProfit / denominator) * 100 else 0.0
                        }
                        else -> {
                            if (pos.totalBuyAmount > 0.01) (currentProfit / pos.totalBuyAmount) * 100 else 0.0
                        }
                    },
                    marketValue = pos.marketValue
                )
            }

            // 搜尋：代號或名稱包含關鍵字 (不分大小寫)，空白關鍵字則全部顯示
            val matchedList = (if (query.isEmpty()) fullStockList else fullStockList.filter {
                it.symbol.contains(query, ignoreCase = true) || it.name.contains(query, ignoreCase = true)
            }).applySort(sort)
            val activeList = matchedList.filter { it.shares > 0 }
            val closedList = matchedList.filter { it.shares <= 0 }

            val initialBalance = currentAccount?.initialBalance ?: 0.0
            val cashEnabled = currentAccount?.isCashManagementEnabled ?: false
            isCashManagementEnabled.value = cashEnabled
            val cashBalance = if (cashEnabled) calcResult.cashBalance(initialBalance) else 0.0
            
            val holdingsGrossValue = calcResult.positions.values
                .filter { it.shares > 0 }
                .sumOf { it.marketValue }
            
            val totalAssets = holdingsGrossValue + cashBalance

            val summary = PortfolioSummary(
                totalAssets = totalAssets,
                cashBalance = cashBalance,
                unrealizedProfit = calcResult.positions.values.filter { it.shares > 0 }.sumOf { pos ->
                    val base = pos.unrealizedProfit + (if (isCum) pos.realizedProfit else 0.0)
                    if (includeDiv) base + pos.dividendAmount else base
                },
                cumulativeProfit = calcResult.portfolioUnrealizedProfit + calcResult.totalRealizedProfit + 
                    (if (includeDiv) calcResult.positions.values.sumOf { it.dividendAmount } else 0.0),
                dailyProfit = calcResult.portfolioDailyProfit,
                dailyRate = if (totalAssets - calcResult.portfolioDailyProfit > 0) 
                    (calcResult.portfolioDailyProfit / (totalAssets - calcResult.portfolioDailyProfit)) * 100 else 0.0
            )

            assetDistribution.value = calcResult.positions.values
                .filter { it.shares > 0 }
                .associate { it.name to it.marketValue }

            HomeUiState(
                summary = summary,
                activeList = activeList,
                closedList = closedList,
                activeTotalCount = fullStockList.count { it.shares > 0 },
                closedTotalCount = fullStockList.count { it.shares <= 0 },
                // 更新股價要涵蓋全部持股，不受搜尋篩選影響
                heldSymbols = calcResult.positions.values.filter { it.shares > 0 }.map { it.symbol },
                isLoading = false,
                currentAccountId = accId,
                isCumulative = isCum,
                transactions = accountTx
            )
        }.flowOn(Dispatchers.Default)
        .onEach { newState ->
            _uiState.update { newState }
        }.launchIn(viewModelScope)
    }

    fun updateSearchQuery(query: String) { _searchQuery.value = query }

    val homeSort: StateFlow<HomeSort> = settingsRepository.homeSortFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeSort())

    fun setHomeSort(sort: HomeSort) {
        viewModelScope.launch { settingsRepository.setHomeSort(sort) }
    }

    // 依排序設定排列清單；DEFAULT 維持原本順序，數值相同時保留原本的先後
    private fun List<StockDisplayItem>.applySort(sort: HomeSort): List<StockDisplayItem> {
        val selector: (StockDisplayItem) -> Double = when (sort.order) {
            HomeSortOrder.DEFAULT -> return this
            HomeSortOrder.MARKET_VALUE -> { item -> item.marketValue }
            HomeSortOrder.PROFIT -> { item -> item.profit }
            HomeSortOrder.PROFIT_PERCENT -> { item -> item.profitPercent }
        }
        return if (sort.descending) sortedByDescending(selector) else sortedBy(selector)
    }

    fun updateAllPrices() {
        if (isUpdating.value) return
        isUpdating.value = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val symbols = _uiState.value.heldSymbols
                if (symbols.isNotEmpty()) {
                    // 抓到的價格由 use case 寫進快取，畫面透過 stockPricesFlow 更新
                    refreshQuotes(symbols)
                    val now = System.currentTimeMillis()
                    lastFullUpdate = now
                    lastUpdateTimestamp.value = now
                }
                // 雜項 24：flavor 順便更新自己的資料（personal：期貨價格與原始保證金，1 小時內不重抓）
                quoteRefreshHooks.forEach { hook ->
                    try {
                        hook.onQuotesRefreshed()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        android.util.Log.w("StockViewModel", "報價更新插入點失敗", e)
                    }
                }
            } finally {
                isUpdating.value = false
            }
        }
    }

    /**
     * 盤中輪詢台股報價，由首頁在看得到的時候執行（離開首頁或切到背景就取消）。
     * 不顯示更新中的轉圈；美股與抓不到的代號由 5 分鐘一次的 updateAllPrices() 處理。
     */
    suspend fun pollQuotes() {
        while (true) {
            var misDate: LocalDate? = null
            if (TwTradingSession.isOpen(taipeiNow())) {
                val symbols = _uiState.value.heldSymbols.filter { TwSymbol.code(it) != null }
                // 還沒有持股資料，或手動更新正在跑：這一輪跳過，等一般的間隔
                misDate = if (symbols.isEmpty() || isUpdating.value) taipeiNow().date else pollOnce(symbols)
            }
            delay(QuotePolling.nextDelay(taipeiNow(), misDate))
        }
    }

    private suspend fun pollOnce(symbols: List<String>): LocalDate? = try {
        val result = refreshQuotes(symbols, useFallback = false)
        if (result.misDate == taipeiNow().date && result.quotes.isNotEmpty()) {
            lastUpdateTimestamp.value = System.currentTimeMillis()
        }
        result.misDate
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    private fun taipeiNow(): LocalDateTime = clock.now().toLocalDateTime(TwTradingSession.ZONE)

    private fun loadInitialData() {
        // 跟著快取走：避險頁更新的報價，首頁也會看到
        repository.stockPricesFlow.onEach { _stockQuotes.value = it }.launchIn(viewModelScope)
    }

    private fun startAutoUpdateCycle() {
        viewModelScope.launch {
            // 只在 App 位於前景時執行，切到背景就暫停，回到前景時會立刻檢查一次
            ProcessLifecycleOwner.get().lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    val lastUpdate = lastFullUpdate.takeIf { it > 0 }
                        ?.let { Instant.ofEpochMilli(it).atZone(TwMarketHours.ZONE) }
                    // 盤中每 5 分鐘更新，收盤後補抓一次收盤價，其他時間不更新
                    if (TwMarketHours.shouldAutoUpdate(ZonedDateTime.now(TwMarketHours.ZONE), lastUpdate)) {
                        updateAllPrices()
                    }
                    delay(60 * 1000)
                }
            }
        }
    }
    
    fun setCurrentAccount(id: Long) {
        viewModelScope.launch { settingsRepository.setCurrentAccountId(id) }
    }
    
    // 只取目前帳戶的交易，避免刪除或移動時動到其他帳戶的同代號紀錄
    private suspend fun currentAccountTransactions(): List<TransactionItem> =
        repository.transactionsByAccount(settingsRepository.currentAccountIdFlow.first()).first()

    fun deleteStock(symbol: String) {
        viewModelScope.launch {
            val txs = currentAccountTransactions().filter { it.symbol == symbol }
            repository.deleteTransactionsByIds(txs.map { it.id })
            toastMessage.emit("已刪除 $symbol 的所有紀錄")
        }
    }

    fun deleteTransaction(item: TransactionItem) {
        viewModelScope.launch { repository.deleteTransactionsByIds(listOf(item.id)) }
    }

    fun toggleIncludeDividends(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setIncludeDividends(enabled) }
    }

    fun enterSelectionMode(symbol: String) {
        isSelectionMode = true
        _selectedSymbols.value = setOf(symbol)
    }

    fun exitSelectionMode() {
        isSelectionMode = false
        _selectedSymbols.value = emptySet()
    }

    fun toggleSelection(symbol: String) {
        val current = _selectedSymbols.value.toMutableSet()
        if (current.contains(symbol)) {
            current.remove(symbol)
            if (current.isEmpty()) exitSelectionMode()
        } else {
            current.add(symbol)
        }
        _selectedSymbols.value = current
    }

    fun deleteSelectedStocks() {
        viewModelScope.launch {
            val symbols = selectedSymbols.toList()
            val txs = currentAccountTransactions().filter { symbols.contains(it.symbol) }
            repository.deleteTransactionsByIds(txs.map { it.id })
            exitSelectionMode()
            toastMessage.emit("已刪除 ${symbols.size} 支股票")
        }
    }

    /** 確認移動的視窗要顯示的內容，還沒寫入 */
    suspend fun previewMove(targetAccountId: Long): StockMovePreview? {
        val symbols = selectedSymbols.toSet()
        return moveTransactions.preview(settingsRepository.currentAccountIdFlow.first(), targetAccountId) { it.symbol in symbols }
    }

    /** 買賣紀錄、成本、日期跟著股票走，兩邊的現金維持不變（2026-12-30） */
    fun moveSelectedStocks(targetAccountId: Long) {
        viewModelScope.launch {
            val symbols = selectedSymbols.toSet()
            val result = moveTransactions(settingsRepository.currentAccountIdFlow.first(), targetAccountId) { it.symbol in symbols }
            exitSelectionMode()
            toastMessage.emit(
                when (result) {
                    StockMoveResult.NOTHING -> "沒有可以移動的股票"
                    StockMoveResult.MOVED -> "已將 ${symbols.size} 支股票移動至目標帳戶，兩邊現金不變"
                    StockMoveResult.MOVED_WITHOUT_RECORD -> StockMoveTexts.RECORD_FAILED
                }
            )
        }
    }
}
