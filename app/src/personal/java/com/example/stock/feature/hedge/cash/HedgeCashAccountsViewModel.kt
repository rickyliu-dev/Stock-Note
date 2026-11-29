package com.example.stock.feature.hedge.cash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.hedge.calc.HedgeCashAccountCalculator
import com.example.stock.core.domain.hedge.model.HedgeCashAccountRow
import com.example.stock.core.domain.hedge.usecase.ObserveHedgeCashAccountsUseCase
import com.example.stock.core.domain.hedge.usecase.UpdateHedgeCashAccountConfigUseCase
import com.example.stock.feature.hedge.common.launchHedgeInput
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class HedgeCashAccountsViewModel @Inject constructor(
    observeHedgeCashAccounts: ObserveHedgeCashAccountsUseCase,
    private val updateHedgeCashAccountConfig: UpdateHedgeCashAccountConfigUseCase
) : ViewModel() {

    val uiState: StateFlow<HedgeCashAccountsUiState> = observeHedgeCashAccounts()
        .map { rows -> HedgeCashAccountsUiState(rows = rows, cashTotal = HedgeCashAccountCalculator.cashTotal(rows)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HedgeCashAccountsUiState())

    /** 勾選／取消勾選；不能勾的帳戶畫面上已停用，萬一失敗原因交給 onResult */
    fun setIncluded(row: HedgeCashAccountRow, included: Boolean, onResult: (String?) -> Unit = {}) {
        launchHedgeInput(onResult) { updateHedgeCashAccountConfig(row.accountId, included) }
    }
}
