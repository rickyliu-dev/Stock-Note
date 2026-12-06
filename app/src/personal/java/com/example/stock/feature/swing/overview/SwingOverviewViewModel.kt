package com.example.stock.feature.swing.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.swing.calc.SwingQuarterCalendar
import com.example.stock.core.domain.swing.model.SwingQuarter
import com.example.stock.core.domain.swing.repository.SwingClock
import com.example.stock.core.domain.swing.usecase.DeleteLastSwingSettlementUseCase
import com.example.stock.core.domain.swing.usecase.ObserveSwingOverviewUseCase
import com.example.stock.feature.swing.common.launchSwingInput
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class SwingOverviewViewModel @Inject constructor(
    observeOverview: ObserveSwingOverviewUseCase,
    private val deleteLastSettlement: DeleteLastSwingSettlementUseCase,
    private val clock: SwingClock
) : ViewModel() {

    private val latestEnded = SwingQuarterCalendar.previous(SwingQuarterCalendar.quarterOf(clock.today()))
    private val firstQuarter = MutableStateFlow(latestEnded)

    val uiState: StateFlow<SwingOverviewUiState> = combine(observeOverview(), firstQuarter) { overview, first ->
        SwingOverviewUiState(overview = overview, firstQuarter = first)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SwingOverviewUiState())

    /** 補登第一季：往前一季 */
    fun previousFirstQuarter() {
        firstQuarter.value = SwingQuarterCalendar.previous(firstQuarter.value)
    }

    /** 補登第一季：往後一季，最多到最近一個已結束的季 */
    fun nextFirstQuarter() {
        val next = SwingQuarterCalendar.next(firstQuarter.value)
        if (next <= latestEnded) firstQuarter.value = next
    }

    fun deleteLast(quarter: SwingQuarter, onResult: (String?) -> Unit) {
        launchSwingInput(onResult) { deleteLastSettlement(quarter) }
    }
}
