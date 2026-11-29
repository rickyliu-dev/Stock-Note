package com.example.stock.feature.hedge.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.hedge.model.FuturesMarginRefreshResult
import com.example.stock.core.domain.hedge.model.FuturesQuoteRefreshResult
import com.example.stock.core.domain.hedge.model.QuoteRefreshResult
import com.example.stock.core.domain.hedge.model.RebalanceReason
import com.example.stock.core.domain.hedge.repository.SpotQuoteRefresher
import com.example.stock.core.domain.hedge.usecase.AddMarginRecordUseCase
import com.example.stock.core.domain.hedge.usecase.ObserveHedgeOverviewUseCase
import com.example.stock.core.domain.hedge.usecase.RecordRebalanceUseCase
import com.example.stock.core.domain.hedge.usecase.RefreshFuturesMarginsUseCase
import com.example.stock.core.domain.hedge.usecase.RefreshFuturesQuotesUseCase
import com.example.stock.core.domain.hedge.usecase.RefreshHedgeQuotesUseCase
import com.example.stock.core.domain.hedge.usecase.SaveHedgeSnapshotUseCase
import com.example.stock.feature.hedge.common.HedgeInputParser
import com.example.stock.feature.hedge.common.launchHedgeInput
import dagger.hilt.android.lifecycle.HiltViewModel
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
    private val refreshFuturesQuotes: RefreshFuturesQuotesUseCase,
    private val refreshFuturesMargins: RefreshFuturesMarginsUseCase,
    quoteRefresher: SpotQuoteRefresher
) : ViewModel() {

    private val isRefreshingQuotes = MutableStateFlow(false)
    private val failedQuoteSymbols = MutableStateFlow<List<String>>(emptyList())
    private val futuresQuoteError = MutableStateFlow<String?>(null)

    val uiState: StateFlow<HedgeOverviewUiState> = combine(
        observeHedgeOverview(),
        isRefreshingQuotes,
        quoteRefresher.lastRefreshedAt,
        failedQuoteSymbols,
        futuresQuoteError
    ) { overview, refreshing, refreshedAt, failed, futuresError ->
        HedgeOverviewUiState(
            overview = overview,
            isRefreshingQuotes = refreshing,
            lastQuotesRefreshedAt = refreshedAt,
            failedQuoteSymbols = failed,
            futuresQuoteError = futuresError
        )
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
                // 卡 3-6：一起從期交所抓有未平倉部位的期貨價格（不抓選擇權）
                val futures = refreshFuturesQuotes()
                // 卡 30：一起更新契約設定的原始保證金；期貨價格 1 小時內已抓過時保證金也不抓
                val margins = refreshFuturesMargins(skip = futures.skippedAsFresh)
                failedQuoteSymbols.value = spot.failedSymbols + futures.failed
                val marginNotFound = if (margins.error == null && margins.failed.isNotEmpty()) {
                    "期交所保證金表裡找不到：${margins.failed.joinToString("、")}（原始保證金維持原值）"
                } else null
                futuresQuoteError.value = listOfNotNull(futures.error, margins.error, marginNotFound)
                    .joinToString("\n").ifEmpty { null }
                onDone(spot, futures, margins)
            } finally {
                isRefreshingQuotes.value = false
            }
        }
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
                equity = HedgeInputParser.wholeNumber(equityText, "權益數"),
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

    /** 儲存本週快照（同一天再存就覆蓋）；完成後用 onSaved 回報快照的日期 */
    fun saveSnapshot(onSaved: (LocalDate) -> Unit) {
        viewModelScope.launch {
            onSaved(saveHedgeSnapshot().date)
        }
    }
}
