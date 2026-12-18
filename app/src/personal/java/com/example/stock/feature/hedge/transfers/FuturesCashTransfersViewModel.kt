package com.example.stock.feature.hedge.transfers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import com.example.stock.core.domain.hedge.model.MarginPrefill
import com.example.stock.core.domain.hedge.repository.HedgeClock
import com.example.stock.core.domain.hedge.repository.HedgeRulesRepository
import com.example.stock.core.domain.hedge.usecase.AddMarginRecordUseCase
import com.example.stock.core.domain.hedge.usecase.DeleteFuturesCashTransferUseCase
import com.example.stock.core.domain.hedge.usecase.GetDefaultTransferAccountUseCase
import com.example.stock.core.domain.hedge.usecase.GetTransferMarginPrefillUseCase
import com.example.stock.core.domain.hedge.usecase.ObserveFuturesCashTransfersUseCase
import com.example.stock.core.domain.hedge.usecase.ObserveHedgeCashAccountsUseCase
import com.example.stock.core.domain.hedge.usecase.ObserveShortProfitRewardBalanceUseCase
import com.example.stock.core.domain.hedge.usecase.RecordFuturesCashTransferUseCase
import com.example.stock.core.domain.hedge.usecase.UpdateFuturesCashTransferUseCase
import com.example.stock.feature.hedge.common.HedgeInputParser
import com.example.stock.feature.hedge.common.launchHedgeInput
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

@HiltViewModel
class FuturesCashTransfersViewModel @Inject constructor(
    observeTransfers: ObserveFuturesCashTransfersUseCase,
    observeCashAccounts: ObserveHedgeCashAccountsUseCase,
    private val recordTransfer: RecordFuturesCashTransferUseCase,
    private val updateTransfer: UpdateFuturesCashTransferUseCase,
    private val deleteTransfer: DeleteFuturesCashTransferUseCase,
    private val getDefaultAccount: GetDefaultTransferAccountUseCase,
    private val getMarginPrefill: GetTransferMarginPrefillUseCase,
    private val addMarginRecord: AddMarginRecordUseCase,
    private val clock: HedgeClock,
    rulesRepository: HedgeRulesRepository,
    observeRewardBalance: ObserveShortProfitRewardBalanceUseCase
) : ViewModel() {

    val uiState: StateFlow<FuturesCashTransfersUiState> = combine(
        observeTransfers(),
        observeCashAccounts(),
        rulesRepository.observe(),
        observeRewardBalance()
    ) { rows, accounts, rules, rewardBalance ->
        FuturesCashTransfersUiState(
            rows = rows,
            accounts = accounts.filter { it.included },
            rewardPct = rules.shortProfitRewardPct,
            rewardBalance = rewardBalance
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FuturesCashTransfersUiState())

    fun today(): LocalDate = clock.today()

    /** 新增時預設帶入的帳戶（已確認 3） */
    fun loadDefaultAccount(onLoaded: (Long?) -> Unit) {
        viewModelScope.launch { onLoaded(getDefaultAccount()) }
    }

    /** 新增一筆；成功後用 onPrefill 交出「同時更新維持率紀錄？」的預設值（沒有維持率紀錄時 null） */
    fun record(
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
            prefill = getMarginPrefill(direction, amount, date)
        }
    }

    /** 修改一筆（核心那筆一起改）；修改不跳「同時更新維持率紀錄？」 */
    fun update(
        id: Long,
        date: LocalDate,
        amountText: String,
        accountId: Long?,
        note: String,
        isShortProfit: Boolean,
        onResult: (String?) -> Unit
    ) {
        launchHedgeInput(onResult) {
            updateTransfer(
                id,
                date,
                FuturesCashTransferInput.amount(amountText),
                FuturesCashTransferInput.account(accountId),
                note,
                isShortProfit
            )
        }
    }

    /** 刪除一筆（核心那筆一起刪） */
    fun delete(id: Long) {
        viewModelScope.launch { deleteTransfer(id) }
    }

    /** 「同時更新維持率紀錄？」按儲存 */
    fun addMargin(date: LocalDate, equityText: String, originalMarginText: String, note: String, onResult: (String?) -> Unit) {
        launchHedgeInput(onResult) {
            addMarginRecord(
                date = date,
                equity = HedgeInputParser.wholeNumber(equityText, "權益總值"),
                originalMarginTotal = HedgeInputParser.wholeNumber(originalMarginText, "原始保證金合計"),
                note = note
            )
        }
    }
}
