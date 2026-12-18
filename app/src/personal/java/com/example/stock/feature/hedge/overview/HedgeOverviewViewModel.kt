package com.example.stock.feature.hedge.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.hedge.HedgeSymbolConfig
import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import com.example.stock.core.domain.hedge.model.FuturesMarginRefreshResult
import com.example.stock.core.domain.hedge.model.MarginPrefill
import com.example.stock.core.domain.hedge.model.FuturesQuoteRefreshResult
import com.example.stock.core.domain.hedge.model.QuoteRefreshResult
import com.example.stock.core.domain.hedge.model.RebalanceReason
import com.example.stock.core.domain.hedge.model.SuffixedSymbolConflict
import com.example.stock.core.domain.hedge.repository.SpotQuoteRefresher
import com.example.stock.core.domain.hedge.usecase.AddMarginRecordUseCase
import com.example.stock.core.domain.hedge.usecase.GetDefaultTransferAccountUseCase
import com.example.stock.core.domain.hedge.usecase.GetTransferMarginPrefillUseCase
import com.example.stock.core.domain.hedge.usecase.ObserveHedgeCashAccountsUseCase
import com.example.stock.core.domain.hedge.usecase.ObserveHedgeOverviewUseCase
import com.example.stock.core.domain.hedge.usecase.RecordFuturesCashTransferUseCase
import com.example.stock.core.domain.hedge.usecase.ObserveShortProfitRewardBalanceUseCase
import com.example.stock.core.domain.hedge.usecase.ObserveSuffixedSymbolConflictsUseCase
import com.example.stock.core.domain.hedge.usecase.RecordRebalanceUseCase
import com.example.stock.core.domain.hedge.usecase.RefreshFuturesDataUseCase
import com.example.stock.core.domain.hedge.usecase.PollFuturesIntradayUseCase
import com.example.stock.core.domain.hedge.usecase.RefreshHedgeQuotesUseCase
import com.example.stock.core.domain.hedge.usecase.ResolveSuffixedSymbolConflictUseCase
import com.example.stock.core.domain.hedge.usecase.SaveHedgeSnapshotUseCase
import com.example.stock.feature.hedge.common.HedgeInputParser
import com.example.stock.feature.hedge.common.launchHedgeInput
import com.example.stock.feature.hedge.transfers.FuturesCashTransferInput
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import javax.inject.Inject

@HiltViewModel
class HedgeOverviewViewModel @Inject constructor(
    observeHedgeOverview: ObserveHedgeOverviewUseCase,
    private val addMarginRecord: AddMarginRecordUseCase,
    private val recordRebalanceUseCase: RecordRebalanceUseCase,
    private val saveHedgeSnapshot: SaveHedgeSnapshotUseCase,
    private val refreshHedgeQuotes: RefreshHedgeQuotesUseCase,
    private val refreshFuturesData: RefreshFuturesDataUseCase,
    private val pollIntraday: PollFuturesIntradayUseCase,
    quoteRefresher: SpotQuoteRefresher,
    observeSymbolConflicts: ObserveSuffixedSymbolConflictsUseCase,
    private val resolveSymbolConflict: ResolveSuffixedSymbolConflictUseCase,
    observeCashAccounts: ObserveHedgeCashAccountsUseCase,
    private val recordTransfer: RecordFuturesCashTransferUseCase,
    private val getDefaultTransferAccount: GetDefaultTransferAccountUseCase,
    private val getTransferMarginPrefill: GetTransferMarginPrefillUseCase,
    observeRewardBalance: ObserveShortProfitRewardBalanceUseCase
) : ViewModel() {

    private val isRefreshingQuotes = MutableStateFlow(false)
    private val failedQuoteSymbols = MutableStateFlow<List<String>>(emptyList())
    private val futuresMessages = MutableStateFlow(FuturesRefreshMessages.Messages())

    /** 按過「稍後再說」的衝突（帳戶 to 代號）；只記在這個 ViewModel，下次進週檢視頁會再問 */
    private val postponedConflicts = MutableStateFlow<Set<Pair<Long, String>>>(emptySet())

    val uiState: StateFlow<HedgeOverviewUiState> = combine(
        observeHedgeOverview(),
        isRefreshingQuotes,
        quoteRefresher.lastRefreshedAt,
        failedQuoteSymbols,
        futuresMessages
    ) { overview, refreshing, refreshedAt, failed, messages ->
        HedgeOverviewUiState(
            overview = overview,
            isRefreshingQuotes = refreshing,
            lastQuotesRefreshedAt = refreshedAt,
            failedQuoteSymbols = failed,
            futuresQuoteError = messages.error,
            futuresIntradayNotice = messages.notice
        )
    }.combine(combine(observeSymbolConflicts(), postponedConflicts, ::Pair)) { state, (conflicts, postponed) ->
        state.copy(
            symbolConflicts = conflicts,
            conflictToAsk = conflicts.firstOrNull { (it.accountId to it.code) !in postponed }
        )
    }.combine(observeCashAccounts()) { state, accounts ->
        state.copy(transferAccounts = accounts.filter { it.included })
    }.combine(observeRewardBalance()) { state, rewardBalance ->
        state.copy(rewardBalance = rewardBalance)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HedgeOverviewUiState())

    /**
     * 更新所有帳戶持股與 0050 的報價（雜項 9）。報價寫回核心快取後，週檢視的數字會自動重算。
     * 完成後用 onDone 回報結果，讓畫面顯示成功幾檔、哪些抓不到。
     */
    fun refreshQuotes(
        onDone: (spot: QuoteRefreshResult, futures: FuturesQuoteRefreshResult, margins: FuturesMarginRefreshResult) -> Unit
    ) {
        if (isRefreshingQuotes.value) return
        isRefreshingQuotes.value = true
        viewModelScope.launch {
            try {
                val spot = refreshHedgeQuotes()
                // 卡 3-6、卡 30：一起從期交所抓期貨價格與原始保證金（1 小時內已抓過就不送請求）
                val result = refreshFuturesData()
                val futures = result.mergedFutures()
                failedQuoteSymbols.value = spot.failedSymbols + futures.failed
                futuresMessages.value = FuturesRefreshMessages.of(result)
                onDone(spot, futures, result.margins)
            } finally {
                isRefreshingQuotes.value = false
            }
        }
    }

    init {
        autoRefreshFutures()
    }

    /**
     * 雜項 24：打開週檢視頁時自動更新一次期貨價格與原始保證金（不更新現貨、不跳訊息；1 小時內已抓過就不送請求）。
     * 失敗原因顯示在報價區，和按鈕更新一樣。
     */
    private fun autoRefreshFutures() {
        viewModelScope.launch {
            val result = try {
                refreshFuturesData()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                futuresMessages.value = FuturesRefreshMessages.Messages(error = "自動更新期貨價格失敗：${e.message ?: e.javaClass.simpleName}")
                return@launch
            }
            // 按鈕更新正在跑時，以按鈕的結果為準
            if (!isRefreshingQuotes.value) {
                failedQuoteSymbols.value = result.mergedFutures().failed
                futuresMessages.value = FuturesRefreshMessages.of(result)
            }
        }
    }

    /**
     * 雜項 24 第二段：週檢視頁看得到的時候，期貨交易時段每 1 分鐘抓一次 MIS 即時價。
     * 由畫面用 repeatOnLifecycle(STARTED) 呼叫，離開畫面或切到背景就停止。
     */
    suspend fun pollFuturesIntraday() {
        pollIntraday(skip = { isRefreshingQuotes.value })
    }

    /** 輸入本週維持率 */
    fun addMargin(
        date: LocalDate,
        equityText: String,
        originalMarginText: String,
        note: String,
        onResult: (String?) -> Unit
    ) {
        launchHedgeInput(onResult) {
            addMarginRecord(
                date = date,
                equity = HedgeInputParser.wholeNumber(equityText, "權益總值"),
                originalMarginTotal = HedgeInputParser.wholeNumber(originalMarginText, "原始保證金合計"),
                note = note
            )
        }
    }

    /** 記錄再平衡：以當下的避險基礎與部位寫入，之後的市值變動從這裡起算 */
    fun recordRebalance(reason: RebalanceReason, lotsBeforeText: String, note: String, onResult: (String?) -> Unit) {
        launchHedgeInput(onResult) {
            recordRebalanceUseCase(
                reason = reason,
                lotsBefore = HedgeInputParser.wholeNumber(lotsBeforeText, "調整前口數"),
                note = note
            )
        }
    }

    /** 卡 56：記錄出入金時預設帶入的帳戶（已確認 3） */
    fun loadDefaultTransferAccount(onLoaded: (Long?) -> Unit) {
        viewModelScope.launch { onLoaded(getDefaultTransferAccount()) }
    }

    /**
     * 卡 56：從維持率區的「記錄出金／記錄補回」記錄一筆期貨出入金（核心現金帳戶那筆一起寫）。
     * 成功後用 onPrefill 交出「同時更新維持率紀錄？」的預設值（沒有維持率紀錄時 null）。
     */
    fun recordTransfer(
        date: LocalDate,
        direction: FuturesCashTransferDirection,
        amountText: String,
        accountId: Long?,
        note: String,
        isShortProfit: Boolean,
        onResult: (String?) -> Unit,
        onPrefill: (MarginPrefill?) -> Unit
    ) {
        var prefill: MarginPrefill? = null
        launchHedgeInput({ error ->
            onResult(error)
            if (error == null) onPrefill(prefill)
        }) {
            val amount = FuturesCashTransferInput.amount(amountText)
            recordTransfer(date, direction, amount, FuturesCashTransferInput.account(accountId), note, isShortProfit)
            prefill = getTransferMarginPrefill(direction, amount, date)
        }
    }

    /** 代號衝突按「稍後再說」：這次不再問這一筆，換問下一筆 */
    fun postponeConflict(conflict: SuffixedSymbolConflict) {
        postponedConflicts.value += conflict.accountId to conflict.code
    }

    /** 比例區的「現在確認」：把按過「稍後再說」的重新拿出來問 */
    fun askConflictsAgain() {
        postponedConflicts.value = emptySet()
    }

    /** 代號衝突選好保留哪一筆（雜項 19）；寫入後衝突清單會自動更新、問下一筆 */
    fun resolveConflict(conflict: SuffixedSymbolConflict, keep: HedgeSymbolConfig, onDone: () -> Unit) {
        viewModelScope.launch {
            resolveSymbolConflict(conflict, keep)
            onDone()
        }
    }

    /** 儲存本週快照（同一天再存就覆蓋）；完成後用 onSaved 回報快照的日期 */
    fun saveSnapshot(onSaved: (LocalDate) -> Unit) {
        viewModelScope.launch {
            onSaved(saveHedgeSnapshot().date)
        }
    }
}
