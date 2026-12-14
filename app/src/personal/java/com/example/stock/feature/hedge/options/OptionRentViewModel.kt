package com.example.stock.feature.hedge.options

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.hedge.model.OptionIncomeTransfer
import com.example.stock.core.domain.hedge.model.OptionIncomeTransferKind
import com.example.stock.core.domain.hedge.model.OptionRentConfig
import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.repository.HedgeClock
import com.example.stock.core.domain.hedge.repository.OptionIncomeTransferRepository
import com.example.stock.core.domain.hedge.repository.OptionRentConfigRepository
import com.example.stock.core.domain.hedge.repository.OptionSpreadRepository
import com.example.stock.core.domain.hedge.usecase.AddOptionIncomeTransferUseCase
import com.example.stock.core.domain.hedge.usecase.ObserveOptionRentUseCase
import com.example.stock.core.domain.hedge.usecase.SaveOptionSpreadUseCase
import com.example.stock.core.domain.hedge.usecase.UpdateOptionRentConfigUseCase
import com.example.stock.feature.hedge.common.HedgeInputParser
import com.example.stock.feature.hedge.common.launchHedgeInput
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/** 選擇權收租頁（卡 57） */
@HiltViewModel
class OptionRentViewModel @Inject constructor(
    observeOptionRent: ObserveOptionRentUseCase,
    private val saveSpread: SaveOptionSpreadUseCase,
    private val updateConfig: UpdateOptionRentConfigUseCase,
    private val addTransfer: AddOptionIncomeTransferUseCase,
    private val spreadRepository: OptionSpreadRepository,
    private val configRepository: OptionRentConfigRepository,
    private val transferRepository: OptionIncomeTransferRepository,
    private val clock: HedgeClock
) : ViewModel() {

    val uiState: StateFlow<OptionRentUiState> = observeOptionRent()
        .map { OptionRentUiState(overview = it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), OptionRentUiState())

    fun today(): LocalDate = clock.today()

    /** 新增、修改或平倉一筆價差 */
    fun save(input: OptionSpreadInput, onResult: (String?) -> Unit) {
        launchHedgeInput(onResult) { saveSpread(input.toSpread()) }
    }

    fun deleteSpread(id: Long) {
        viewModelScope.launch { spreadRepository.delete(id) }
    }

    fun saveConfig(form: OptionRentConfigForm, onResult: (String?) -> Unit) {
        launchHedgeInput(onResult) {
            updateConfig(
                OptionRentConfig(
                    pointValue = HedgeInputParser.wholeNumber(form.pointValue, "每點金額"),
                    strikeDistanceBp = HedgeInputParser.percentToBp(form.distance, "履約價距離幅度"),
                    lossShareBp = HedgeInputParser.percentToBp(form.lossShare, "虧損佔比上限"),
                    takeProfitMultipleTimes100 = HedgeInputParser.priceTimes100(form.multiple, "取利倍數"),
                    takeProfitSpendBp = HedgeInputParser.percentToBp(form.takeProfitSpend, "取利可花比例"),
                    rentKeepBp = HedgeInputParser.percentToBp(form.rentKeep, "收租留存比例"),
                    rentBuyBackBp = HedgeInputParser.percentToBp(form.rentBuyBack, "收租買回比例"),
                    donationYearlyTarget = HedgeInputParser.wholeNumber(form.donationTarget, "每年捐款目標")
                )
            )
        }
    }

    /** 記錄（或修改）這組的取利；每組只有一筆取利 */
    fun recordTakeProfit(spread: OptionSpread, date: LocalDate, amountText: String, onResult: (String?) -> Unit) {
        launchHedgeInput(onResult) {
            saveSpread(
                spread.copy(
                    takeProfitDate = date,
                    takeProfitAmount = HedgeInputParser.wholeNumber(amountText, "取利實收")
                )
            )
        }
    }

    /** 清掉這組的取利（記錯時用） */
    fun clearTakeProfit(spread: OptionSpread, onResult: (String?) -> Unit) {
        launchHedgeInput(onResult) {
            saveSpread(spread.copy(takeProfitDate = null, takeProfitAmount = null))
        }
    }

    fun resetConfig() {
        viewModelScope.launch { configRepository.reset() }
    }

    fun recordTransfer(
        date: LocalDate,
        kind: OptionIncomeTransferKind,
        amountText: String,
        note: String,
        onResult: (String?) -> Unit
    ) {
        launchHedgeInput(onResult) {
            addTransfer(
                OptionIncomeTransfer(
                    date = date,
                    kind = kind,
                    amount = HedgeInputParser.wholeNumber(amountText, "金額"),
                    note = note.trim()
                )
            )
        }
    }

    fun deleteTransfer(id: Long) {
        viewModelScope.launch { transferRepository.delete(id) }
    }
}
