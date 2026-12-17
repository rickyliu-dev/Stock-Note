package com.example.stock.feature.hedge.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.hedge.model.HedgeRatioPresetState
import com.example.stock.core.domain.hedge.usecase.ApplyHedgeRatioPresetUseCase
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
    private val applyPreset: ApplyHedgeRatioPresetUseCase
) : ViewModel() {

    val uiState: StateFlow<HedgeRatioPresetUiState> = observePresets()
        .map { HedgeRatioPresetUiState(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HedgeRatioPresetUiState())

    /** 切換到這一組；失敗時 onResult 帶原因 */
    fun select(presetId: Long, onResult: (String?) -> Unit) {
        if (uiState.value.state?.selectedId == presetId) {
            onResult(null)
            return
        }
        launchHedgeInput(onResult) { applyPreset(presetId) }
    }
}
