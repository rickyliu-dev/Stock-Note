package com.example.stock.feature.hedge.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.hedge.model.HedgeWithdrawPresetState
import com.example.stock.core.domain.hedge.decision.SwitchHedgeWithdrawPresetUseCase
import com.example.stock.core.domain.hedge.usecase.ObserveHedgeWithdrawPresetsUseCase
import com.example.stock.feature.hedge.common.launchHedgeInput
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * 避險頁期貨分頁的出金門檻預設組（2026-12-18）：點一下就切換。
 * 新增、改名、刪除在齒輪 →「規則參數」的維持率區塊。
 *
 * @param state null 代表還在讀取
 */
data class HedgeWithdrawPresetUiState(val state: HedgeWithdrawPresetState? = null)

@HiltViewModel
class HedgeWithdrawPresetViewModel @Inject constructor(
    observePresets: ObserveHedgeWithdrawPresetsUseCase,
    private val switchPreset: SwitchHedgeWithdrawPresetUseCase
) : ViewModel() {

    val uiState: StateFlow<HedgeWithdrawPresetUiState> = observePresets()
        .map { HedgeWithdrawPresetUiState(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HedgeWithdrawPresetUiState())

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
