package com.example.stock.feature.hedge.symbols

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.hedge.HedgeSymbolConfigRepository
import com.example.stock.core.domain.hedge.calc.HedgeWeightParser
import com.example.stock.core.domain.hedge.model.HedgeSymbolRow
import com.example.stock.core.domain.hedge.usecase.ObserveHedgeSymbolsUseCase
import com.example.stock.core.domain.hedge.usecase.UpdateHedgeSymbolConfigUseCase
import com.example.stock.feature.hedge.common.launchHedgeInput
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HedgeSymbolsViewModel @Inject constructor(
    observeHedgeSymbols: ObserveHedgeSymbolsUseCase,
    private val updateHedgeSymbolConfig: UpdateHedgeSymbolConfigUseCase,
    private val configRepository: HedgeSymbolConfigRepository
) : ViewModel() {

    val uiState: StateFlow<HedgeSymbolsUiState> = observeHedgeSymbols()
        .map { HedgeSymbolsUiState(symbols = it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HedgeSymbolsUiState())

    /** 勾選／取消勾選：使用者動到才寫入資料庫，權重沿用目前顯示的值 */
    fun setIncluded(row: HedgeSymbolRow, included: Boolean) {
        launchHedgeInput(onResult = {}) {
            updateHedgeSymbolConfig(row.accountId, row.symbol, included, row.weightTimes100)
        }
    }

    /** 修改權重：輸入 0.9 存成 90；不合法時不儲存，原因由 onResult 回報 */
    fun setWeight(row: HedgeSymbolRow, weightText: String, onResult: (String?) -> Unit) {
        launchHedgeInput(onResult) {
            val weightTimes100 = HedgeWeightParser.parse(weightText)
            updateHedgeSymbolConfig(row.accountId, row.symbol, row.includeInExposure, weightTimes100)
        }
    }

    /** 刪除設定（給「已無持股」的列用） */
    fun deleteConfig(row: HedgeSymbolRow) {
        viewModelScope.launch {
            configRepository.deleteConfig(row.accountId, row.symbol)
        }
    }
}
