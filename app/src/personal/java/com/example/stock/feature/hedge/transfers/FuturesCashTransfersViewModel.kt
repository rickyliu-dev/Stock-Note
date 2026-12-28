package com.example.stock.feature.hedge.transfers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import com.example.stock.core.domain.hedge.repository.FuturesDisplayPreferences
import com.example.stock.core.domain.hedge.repository.HedgeClock
import com.example.stock.core.domain.hedge.repository.HedgeRulesRepository
import com.example.stock.core.domain.hedge.usecase.DeleteFuturesCashTransferUseCase
import com.example.stock.core.domain.hedge.usecase.GetDefaultTransferAccountUseCase
import com.example.stock.core.domain.hedge.usecase.ObserveFuturesCashTransfersUseCase
import com.example.stock.core.domain.hedge.usecase.ObserveHedgeCashAccountsUseCase
import com.example.stock.core.domain.hedge.usecase.ObserveShortProfitRewardBalanceUseCase
import com.example.stock.core.domain.hedge.usecase.RecordFuturesCashTransferUseCase
import com.example.stock.core.domain.hedge.usecase.UpdateFuturesCashTransferUseCase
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
    private val clock: HedgeClock,
    rulesRepository: HedgeRulesRepository,
    observeRewardBalance: ObserveShortProfitRewardBalanceUseCase,
    private val displayPreferences: FuturesDisplayPreferences
) : ViewModel() {

    val uiState: StateFlow<FuturesCashTransfersUiState> = combine(
        observeTransfers(),
        observeCashAccounts(),
        rulesRepository.observe(),
        observeRewardBalance(),
        displayPreferences.cashTransferGroupedFlow
    ) { rows, accounts, rules, rewardBalance, grouped ->
        FuturesCashTransfersUiState(
            rows = rows,
            accounts = accounts.filter { it.included },
            rewardPct = rules.shortProfitRewardPct,
            rewardBalance = rewardBalance,
            grouped = grouped
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FuturesCashTransfersUiState())

    fun today(): LocalDate = clock.today()

    /** 清單的彙總／明細，記在設定裡 */
    fun setGrouped(grouped: Boolean) {
        viewModelScope.launch { displayPreferences.setCashTransferGrouped(grouped) }
    }

    /** 新增時預設帶入的帳戶（已確認 3） */
    fun loadDefaultAccount(onLoaded: (Long?) -> Unit) {
        viewModelScope.launch { onLoaded(getDefaultAccount()) }
    }

    /** 新增一筆；維持率會直接跟著加減（2026-12-23），修改、刪除也一樣 */
    fun record(
        date: LocalDate,
        direction: FuturesCashTransferDirection,
        amountText: String,
        accountId: Long?,
        note: String,
        isShortProfit: Boolean,
        onResult: (String?) -> Unit
    ) {
        launchHedgeInput(onResult) {
            val amount = FuturesCashTransferInput.amount(amountText)
            recordTransfer(date, direction, amount, FuturesCashTransferInput.account(accountId), note, isShortProfit)
        }
    }

    /** 修改一筆（核心那筆一起改） */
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
}
