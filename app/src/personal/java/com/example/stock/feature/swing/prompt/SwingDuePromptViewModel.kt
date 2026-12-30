package com.example.stock.feature.swing.prompt

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.swing.model.SwingInputException
import com.example.stock.core.domain.swing.model.SwingQuarter
import com.example.stock.core.domain.swing.model.SwingSettlementCommand
import com.example.stock.core.domain.swing.usecase.ObserveDueSwingQuartersUseCase
import com.example.stock.core.domain.swing.usecase.PrepareSwingSettlementUseCase
import com.example.stock.core.domain.swing.usecase.SettleSwingQuarterUseCase
import com.example.stock.feature.swing.common.SwingInputParser
import com.example.stock.feature.swing.common.launchSwingInput
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 到期詢問（卡 41）。ViewModel 掛在首頁的 back stack entry 上，所以從其他頁面返回首頁時狀態還在：
 * - 進入帳戶（打開 App、切換到這個帳戶）時重新允許詢問；
 * - 按取消後，直到下次進入帳戶前都不再問；
 * - 按確認後那一季結算完成，有下一個到期的季會接著問。
 */
@HiltViewModel
class SwingDuePromptViewModel @Inject constructor(
    observeDueQuarters: ObserveDueSwingQuartersUseCase,
    private val prepareSettlement: PrepareSwingSettlementUseCase,
    private val settleQuarter: SettleSwingQuarterUseCase
) : ViewModel() {

    private val accountId = MutableStateFlow<Long?>(null)
    private val dismissed = MutableStateFlow(false)
    private val _uiState = MutableStateFlow(SwingDuePromptUiState())
    val uiState: StateFlow<SwingDuePromptUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            @OptIn(ExperimentalCoroutinesApi::class)
            val question = accountId.filterNotNull().flatMapLatest { id ->
                // 帳戶也放進來比較：換了波段帳戶、剛好是同一季時才會重新帶入數字
                observeDueQuarters(id).map { Question(id, it.quarters.firstOrNull(), it.needsLegacyOwner) }
            }
            combine(question, dismissed) { asked, isDismissed -> if (isDismissed) null else asked }
                .distinctUntilChanged()
                .collectLatest { asked -> show(asked) }
        }
    }

    private data class Question(val accountId: Long, val quarter: SwingQuarter?, val needsLegacyOwner: Boolean)

    private suspend fun show(question: Question?) {
        val quarter = question?.quarter
        if (quarter == null) {
            _uiState.value = SwingDuePromptUiState(needsLegacyOwner = question?.needsLegacyOwner == true)
            return
        }
        try {
            val draft = prepareSettlement(quarter)
            _uiState.value = SwingDuePromptUiState(draft = draft, amount = draft.input.withdrawn.toString())
        } catch (e: SwingInputException) {
            // 例如設定剛被改掉：這次不問
            _uiState.value = SwingDuePromptUiState()
        }
    }

    /** 首頁進入某個帳戶（打開 App 或切換帳戶）時呼叫；同一個帳戶重複呼叫不會重置「已取消」 */
    fun onAccountEntered(id: Long) {
        if (accountId.value != id) {
            accountId.value = id
            dismissed.value = false
        }
    }

    fun setAmount(text: String) = _uiState.update { it.copy(amount = text, error = null) }

    fun dismiss() {
        dismissed.value = true
    }

    fun confirm() {
        val state = _uiState.value
        val draft = state.draft ?: return
        if (state.isSaving) return
        _uiState.update { it.copy(isSaving = true, error = null) }
        launchSwingInput(onResult = { error -> _uiState.update { it.copy(isSaving = false, error = error) } }) {
            val amount = SwingInputParser.money(state.amount, "提領金額")
            settleQuarter(
                SwingSettlementCommand(
                    accountId = draft.accountId,
                    quarter = draft.quarter,
                    input = draft.input.copy(withdrawn = amount),
                    benchmarkStartPriceTimes100 = draft.benchmarkStartPriceTimes100,
                    benchmarkEndPriceTimes100 = draft.benchmarkEndPriceTimes100,
                    recordWithdrawal = true
                )
            )
        }
    }
}
