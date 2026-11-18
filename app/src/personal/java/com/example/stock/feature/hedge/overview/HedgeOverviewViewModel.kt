package com.example.stock.feature.hedge.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.hedge.model.QuoteRefreshResult
import com.example.stock.core.domain.hedge.model.RebalanceReason
import com.example.stock.core.domain.hedge.repository.SpotQuoteRefresher
import com.example.stock.core.domain.hedge.usecase.AddMarginRecordUseCase
import com.example.stock.core.domain.hedge.usecase.ObserveHedgeOverviewUseCase
import com.example.stock.core.domain.hedge.usecase.RecordRebalanceUseCase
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
    quoteRefresher: SpotQuoteRefresher
) : ViewModel() {

    private val isRefreshingQuotes = MutableStateFlow(false)
    private val failedQuoteSymbols = MutableStateFlow<List<String>>(emptyList())

    val uiState: StateFlow<HedgeOverviewUiState> = combine(
        observeHedgeOverview(),
        isRefreshingQuotes,
        quoteRefresher.lastRefreshedAt,
        failedQuoteSymbols
    ) { overview, refreshing, refreshedAt, failed ->
        HedgeOverviewUiState(
            overview = overview,
            isRefreshingQuotes = refreshing,
            lastQuotesRefreshedAt = refreshedAt,
            failedQuoteSymbols = failed
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HedgeOverviewUiState())

    /**
     * 更新所有帳戶持股與 0050 的報價（雜項 9）。報價寫回核心快取後，週檢視的數字會自動重算。
     * 完成後用 onDone 回報結果，讓畫面顯示成功幾檔、哪些抓不到。
     */
    fun refreshQuotes(onDone: (QuoteRefreshResult) -> Unit) {
        if (isRefreshingQuotes.value) return
        isRefreshingQuotes.value = true
        viewModelScope.launch {
            try {
                val result = refreshHedgeQuotes()
                failedQuoteSymbols.value = result.failedSymbols
                onDone(result)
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
