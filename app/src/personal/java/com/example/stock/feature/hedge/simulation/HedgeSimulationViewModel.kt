package com.example.stock.feature.hedge.simulation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.HedgeOverview
import com.example.stock.core.domain.hedge.model.HedgeSymbolRow
import com.example.stock.core.domain.hedge.model.OptionThreeResult
import com.example.stock.core.domain.hedge.model.OptionTwoResult
import com.example.stock.core.domain.hedge.model.SpotPurchase
import com.example.stock.core.domain.hedge.usecase.ObserveHedgeOverviewUseCase
import com.example.stock.core.domain.hedge.usecase.ObserveHedgeSymbolsUseCase
import com.example.stock.core.domain.hedge.usecase.SimulateOptionThreeUseCase
import com.example.stock.core.domain.hedge.usecase.SimulateOptionTwoUseCase
import com.example.stock.feature.hedge.common.HedgeInputParser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/**
 * 下跌獲利試算（輔助 B）。只做試算，不寫入任何部位或交易。
 * 輸入一改就用週檢視當下的資料重算一次。
 */
@HiltViewModel
class HedgeSimulationViewModel @Inject constructor(
    observeHedgeOverview: ObserveHedgeOverviewUseCase,
    observeHedgeSymbols: ObserveHedgeSymbolsUseCase,
    private val simulateOptionTwo: SimulateOptionTwoUseCase,
    private val simulateOptionThree: SimulateOptionThreeUseCase
) : ViewModel() {

    private val purchases = MutableStateFlow<List<PurchaseInput>>(emptyList())
    private val closeLotsText = MutableStateFlow("")
    private var nextKey = 0

    /** 第一列只在第一次拿到資料時自動帶入預設買進標的；之後使用者刪掉也不會再冒出來 */
    private var defaultRowInitialized = false

    val uiState: StateFlow<HedgeSimulationUiState> = combine(
        observeHedgeOverview(),
        observeHedgeSymbols(),
        purchases,
        closeLotsText
    ) { overview, symbols, inputs, lotsText ->
        val candidates = symbols.groups
            .flatMap { it.rows }
            .filter { it.hasHolding && it.isHedgeCurrency }
        val rows = initializeDefaultRow(inputs, candidates, overview)
        build(overview, candidates, rows, lotsText)
            .copy(accountNames = symbols.groups.associate { it.accountId to it.accountName })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HedgeSimulationUiState())

    fun addPurchase() {
        purchases.update { it + PurchaseInput(key = nextKey++) }
    }

    fun removePurchase(key: Int) {
        purchases.update { list -> list.filterNot { it.key == key } }
    }

    fun selectSymbol(key: Int, candidate: HedgeSymbolRow) {
        purchases.update { list ->
            list.map { if (it.key == key) it.copy(accountId = candidate.accountId, symbol = candidate.symbol) else it }
        }
    }

    fun updateAmount(key: Int, text: String) {
        purchases.update { list -> list.map { if (it.key == key) it.copy(amountText = text) else it } }
    }

    fun updateCloseLots(text: String) {
        closeLotsText.value = text
    }

    /**
     * 第一列自動帶入規則參數的預設買進標的（2026-11-18 決定）；其餘列不主動帶入。
     * 同一代號在多個帳戶都有時，優先選有勾選計入避險的那一個。
     */
    private fun initializeDefaultRow(
        inputs: List<PurchaseInput>,
        candidates: List<HedgeSymbolRow>,
        overview: HedgeOverview
    ): List<PurchaseInput> {
        if (defaultRowInitialized) return inputs
        defaultRowInitialized = true
        val defaultSymbol = overview.rules.defaultBuySymbol
        val match = candidates
            .filter { it.symbol.equals(defaultSymbol, ignoreCase = true) }
            .sortedByDescending { it.includeInExposure }
            .firstOrNull()
        val first = PurchaseInput(key = nextKey++, accountId = match?.accountId, symbol = match?.symbol ?: defaultSymbol)
        val rows = listOf(first) + inputs
        purchases.value = rows
        return rows
    }

    private fun build(
        overview: HedgeOverview,
        candidates: List<HedgeSymbolRow>,
        rows: List<PurchaseInput>,
        lotsText: String
    ): HedgeSimulationUiState {
        var optionTwoResult: OptionTwoResult? = null
        var optionTwoError: String? = null
        // 每一列都選了標的、填了金額才試算；還在填的時候不顯示錯誤
        val ready = rows.isNotEmpty() && rows.all { it.symbol != null && it.amountText.isNotBlank() }
        if (ready) {
            try {
                val list = rows.map { row -> toPurchase(row, candidates) }
                optionTwoResult = simulateOptionTwo(overview, list)
            } catch (e: HedgeInputException) {
                optionTwoError = e.reason
            }
        }

        var optionThreeResult: OptionThreeResult? = null
        var optionThreeError: String? = null
        if (lotsText.isNotBlank()) {
            try {
                optionThreeResult = simulateOptionThree(overview, HedgeInputParser.wholeNumber(lotsText, "平倉口數"))
            } catch (e: HedgeInputException) {
                optionThreeError = e.reason
            }
        }

        return HedgeSimulationUiState(
            overview = overview,
            candidates = candidates,
            purchases = rows,
            optionTwoResult = optionTwoResult,
            optionTwoError = optionTwoError,
            eligibility = simulateOptionThree.eligibility(overview),
            closableLots = simulateOptionThree.closableLots(overview),
            closeLotsText = lotsText,
            optionThreeResult = optionThreeResult,
            optionThreeError = optionThreeError
        )
    }

    /** 一列輸入轉成試算用的買進資料；找不到對應持股（例如預設標的目前沒有持股）時權重視為 0 */
    private fun toPurchase(row: PurchaseInput, candidates: List<HedgeSymbolRow>): SpotPurchase {
        val symbol = row.symbol.orEmpty()
        val candidate = candidates.firstOrNull { it.accountId == row.accountId && it.symbol == row.symbol }
        return SpotPurchase(
            accountId = row.accountId ?: 0L,
            symbol = symbol,
            amount = HedgeInputParser.wholeNumber(row.amountText, "$symbol 的買進金額"),
            weightTimes100 = candidate?.weightTimes100 ?: 0L,
            countsTowardBase = candidate?.includeInExposure ?: false
        )
    }
}
