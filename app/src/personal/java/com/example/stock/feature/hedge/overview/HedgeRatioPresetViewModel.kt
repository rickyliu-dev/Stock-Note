package com.example.stock.feature.hedge.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.hedge.model.HedgeRatioPresetState
import com.example.stock.core.domain.hedge.decision.SwitchHedgeRatioPresetUseCase
import com.example.stock.core.domain.hedge.usecase.ObserveHedgeRatioPresetsUseCase
import com.example.stock.feature.hedge.common.launchHedgeInput
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * 避險頁期貨分頁的空單比例預設組（2026-12-17）：點一下就切換。
 * 新增、改名、刪除在齒輪 →「規則參數」。
 *
 * @param state null 代表還在讀取
 */
data class HedgeRatioPresetUiState(val state: HedgeRatioPresetState? = null)

@HiltViewModel
class HedgeRatioPresetViewModel @Inject constructor(
    observePresets: ObserveHedgeRatioPresetsUseCase,
    private val switchPreset: SwitchHedgeRatioPresetUseCase
) : ViewModel() {

    val uiState: StateFlow<HedgeRatioPresetUiState> = observePresets()
        .map { HedgeRatioPresetUiState(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HedgeRatioPresetUiState())

    /**
     * 切換到這一組，並記一筆避險決策紀錄（2026-12-19，[reason] 選填）；失敗時 onResult 帶原因
     */
    fun select(presetId: Long, reason: String = "", onResult: (String?) -> Unit) {
        if (uiState.value.state?.selectedId == presetId) {
            onResult(null)
            return
        }
        launchHedgeInput(onResult) { switchPreset(presetId, reason) }
    }
}
