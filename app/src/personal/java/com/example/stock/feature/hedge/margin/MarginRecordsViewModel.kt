package com.example.stock.feature.hedge.margin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.hedge.calc.MaintenanceEvaluator
import com.example.stock.core.domain.hedge.repository.HedgeClock
import com.example.stock.core.domain.hedge.repository.MarginRecordRepository
import com.example.stock.core.domain.hedge.usecase.AddMarginRecordUseCase
import com.example.stock.core.domain.hedge.usecase.ObserveHedgeOverviewUseCase
import com.example.stock.feature.hedge.common.HedgeInputParser
import com.example.stock.feature.hedge.common.launchHedgeInput
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import javax.inject.Inject

@HiltViewModel
class MarginRecordsViewModel @Inject constructor(
    observeHedgeOverview: ObserveHedgeOverviewUseCase,
    private val marginRecordRepository: MarginRecordRepository,
    private val addMarginRecord: AddMarginRecordUseCase,
    clock: HedgeClock
) : ViewModel() {

    val uiState: StateFlow<MarginRecordsUiState> = combine(
        marginRecordRepository.observeAll(),
        observeHedgeOverview()
    ) { records, overview ->
        MarginRecordsUiState(
            isLoading = false,
            // 歷史紀錄的狀態用「目前的規則」重新判斷，改了 200% / 300% 之後清單會跟著變
            items = records.map { record ->
                MarginRecordItem(
                    record = record,
                    maintenance = MaintenanceEvaluator.evaluate(
                        record.equity, record.originalMarginTotal, overview.rules
                    )
                )
            },
            defaultOriginalMarginTotal = overview.defaultOriginalMarginTotal,
            hasOpenPositions = overview.openValuations.isNotEmpty(),
            rules = overview.rules,
            today = overview.today
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        MarginRecordsUiState(today = clock.today())
    )

    fun addRecord(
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

    fun deleteRecord(id: Long) {
        viewModelScope.launch { marginRecordRepository.delete(id) }
    }
}
