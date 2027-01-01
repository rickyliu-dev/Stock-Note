package com.example.stock.feature.swing.settlement

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.swing.calc.SwingAllocationCalculator
import com.example.stock.core.domain.swing.calc.SwingSettlementCalculator
import com.example.stock.core.domain.swing.model.SwingAllocationBucket
import com.example.stock.core.domain.swing.model.SwingInputException
import com.example.stock.core.domain.swing.model.SwingQuarter
import com.example.stock.core.domain.swing.model.SwingRecordOwner
import com.example.stock.core.domain.swing.model.SwingSettlementCommand
import com.example.stock.core.domain.swing.model.toBuckets
import com.example.stock.core.domain.swing.usecase.ObserveSwingOverviewUseCase
import com.example.stock.core.domain.swing.usecase.ObserveSwingSettingsUseCase
import com.example.stock.core.domain.swing.usecase.PrepareSwingSettlementUseCase
import com.example.stock.core.domain.swing.usecase.SettleSwingQuarterUseCase
import com.example.stock.core.domain.swing.usecase.UpdateLastSwingSettlementUseCase
import com.example.stock.feature.swing.common.SwingInputParser
import com.example.stock.feature.swing.common.SwingRoutes
import com.example.stock.feature.swing.common.launchSwingInput
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 結算頁（卡 41）：新結算時由 PrepareSwingSettlementUseCase 帶入預設值，修改時讀已存的那一季；
 * 欄位改了就即時重算結果與分配，按儲存才寫入。
 */
@HiltViewModel
class SwingSettlementViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val prepareSettlement: PrepareSwingSettlementUseCase,
    private val observeOverview: ObserveSwingOverviewUseCase,
    private val observeSettings: ObserveSwingSettingsUseCase,
    private val settleQuarter: SettleSwingQuarterUseCase,
    private val updateLastSettlement: UpdateLastSwingSettlementUseCase
) : ViewModel() {

    private val quarter = SwingQuarter(
        checkNotNull(savedStateHandle.get<Int>(SwingRoutes.ARG_YEAR)),
        checkNotNull(savedStateHandle.get<Int>(SwingRoutes.ARG_QUARTER))
    )
    private val mode =
        if (savedStateHandle.get<String>(SwingRoutes.ARG_MODE) == SwingRoutes.MODE_EDIT) SwingSettlementMode.EDIT
        else SwingSettlementMode.NEW

    private val _uiState = MutableStateFlow(SwingSettlementUiState(quarter = quarter, mode = mode))
    val uiState: StateFlow<SwingSettlementUiState> = _uiState.asStateFlow()

    private var buckets: List<SwingAllocationBucket> = emptyList()

    /** 載入時的帳戶，存的時候一起送出去檢查 */
    private var accountId = SwingRecordOwner.UNASSIGNED

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        buckets = observeSettings().first().buckets
        try {
            when (mode) {
                SwingSettlementMode.NEW -> {
                    val draft = prepareSettlement(quarter)
                    accountId = draft.accountId
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            // 補登以前的季時實際提領早就發生了，預設不在核心再記一筆
                            form = SwingSettlementForm.from(
                                draft.input, draft.benchmarkStartPriceTimes100, draft.benchmarkEndPriceTimes100,
                                recordWithdrawal = !draft.isBackfill
                            ),
                            isFirst = draft.isFirst,
                            startBaseDate = draft.startBaseDate,
                            startSellCost = draft.startSellCost,
                            isBackfill = draft.isBackfill,
                            profitShareBp = draft.input.profitShareBp,
                            cashCapBp = draft.input.cashCapBp,
                            endValues = draft.endValues,
                            endValuesMissing = draft.endValues == null,
                            debtRepaid = draft.debtRepaid,
                            movedStocks = draft.movedStocks
                        )
                    }
                }

                SwingSettlementMode.EDIT -> {
                    val overview = observeOverview().first()
                    val history = overview.history
                    val row = history.lastOrNull()?.takeIf { overview.isViewingSelected && it.settlement.quarter == quarter }
                        ?: throw SwingInputException("只能修改最後一季")
                    val settlement = row.settlement
                    accountId = settlement.accountId
                    // 修改舊的一季：照結算當時的分配項目，不用現在設定的（和存檔一樣）
                    buckets = settlement.allocations.toBuckets()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            form = SwingSettlementForm.from(
                                settlement.input, settlement.benchmarkStartPriceTimes100, settlement.benchmarkEndPriceTimes100,
                                recordWithdrawal = false
                            ),
                            isFirst = history.size == 1,
                            profitShareBp = settlement.input.profitShareBp,
                            cashCapBp = settlement.input.cashCapBp
                        )
                    }
                }
            }
            recalculate()
        } catch (e: SwingInputException) {
            _uiState.update { it.copy(isLoading = false, loadError = e.reason) }
        }
    }

    fun updateForm(transform: (SwingSettlementForm) -> SwingSettlementForm) {
        _uiState.update { it.copy(form = transform(it.form), saveError = null) }
        recalculate()
    }

    /** 把本季實際提領設成可提領 K */
    fun useWithdrawable() {
        val withdrawable = _uiState.value.result?.withdrawable ?: return
        updateForm { it.copy(withdrawn = withdrawable.toString()) }
    }

    private fun recalculate() {
        val state = _uiState.value
        try {
            val input = state.form.toInput(state.profitShareBp, state.cashCapBp)
            _uiState.update {
                it.copy(
                    result = SwingSettlementCalculator.calculate(input),
                    allocation = SwingAllocationCalculator.allocate(input.withdrawn, buckets),
                    formError = null
                )
            }
        } catch (e: SwingInputException) {
            _uiState.update { it.copy(result = null, allocation = null, formError = e.reason) }
        }
    }

    fun save() {
        val state = _uiState.value
        if (state.isSaving) return
        _uiState.update { it.copy(isSaving = true, saveError = null) }
        launchSwingInput(onResult = { error ->
            _uiState.update { it.copy(isSaving = false, saveError = error, saved = error == null) }
        }) {
            val command = SwingSettlementCommand(
                accountId = accountId,
                quarter = quarter,
                input = state.form.toInput(state.profitShareBp, state.cashCapBp),
                benchmarkStartPriceTimes100 = SwingInputParser.optionalPriceTimes100(state.form.benchmarkStart, "0050 季初價格"),
                benchmarkEndPriceTimes100 = SwingInputParser.optionalPriceTimes100(state.form.benchmarkEnd, "0050 季末價格"),
                recordWithdrawal = state.form.recordWithdrawal
            )
            when (mode) {
                SwingSettlementMode.NEW -> settleQuarter(command)
                SwingSettlementMode.EDIT -> updateLastSettlement(command)
            }
        }
    }
}
