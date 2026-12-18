package com.example.stock.feature.hedge.debt

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.debt.DebtCalculator
import com.example.stock.core.domain.debt.DebtRepository
import com.example.stock.core.domain.debt.DebtType
import com.example.stock.core.domain.debt.DeleteDebtRecordUseCase
import com.example.stock.core.domain.debt.SaveDebtRecordUseCase
import com.example.stock.core.domain.hedge.repository.HedgeClock
import com.example.stock.core.domain.hedge.repository.SpotHoldingsSource
import com.example.stock.feature.hedge.common.launchHedgeInput
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/** 質押和貸款頁（2026-12-18）：清單、新增、點一筆修改或刪除 */
@HiltViewModel
class DebtsViewModel @Inject constructor(
    repository: DebtRepository,
    spotHoldingsSource: SpotHoldingsSource,
    private val saveDebt: SaveDebtRecordUseCase,
    private val deleteDebt: DeleteDebtRecordUseCase,
    private val clock: HedgeClock
) : ViewModel() {

    val uiState: StateFlow<DebtsUiState> = combine(
        repository.observeAll(),
        spotHoldingsSource.observeQuotePrices()
    ) { records, quotes ->
        val today = clock.today()
        val rows = records.map { DebtRow.of(it, today, quotes) }
        DebtsUiState(
            isLoaded = true,
            today = today,
            pledges = rows.filter { it.record.type == DebtType.PLEDGE },
            loans = rows.filter { it.record.type == DebtType.LOAN },
            totalDebt = DebtCalculator.totalDebt(records, today),
            monthlyOutflow = DebtCalculator.monthlyOutflow(records, today)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DebtsUiState())

    fun today(): LocalDate = clock.today()

    /** id = 0 新增，否則修改 */
    fun save(id: Long, form: DebtForm, onResult: (String?) -> Unit) {
        launchHedgeInput(onResult) { saveDebt(form.parse(id)) }
    }

    fun delete(id: Long) {
        viewModelScope.launch { deleteDebt(id) }
    }
}
