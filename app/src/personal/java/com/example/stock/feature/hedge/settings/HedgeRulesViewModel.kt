package com.example.stock.feature.hedge.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.hedge.repository.FuturesContractSpecRepository
import com.example.stock.core.domain.hedge.repository.HedgeRatioPresetRepository
import com.example.stock.core.domain.hedge.repository.HedgeRulesRepository
import com.example.stock.core.domain.hedge.usecase.DeleteHedgeRatioPresetUseCase
import com.example.stock.core.domain.hedge.usecase.SaveHedgeRatioPresetUseCase
import com.example.stock.core.domain.hedge.usecase.UpdateHedgeRulesUseCase
import com.example.stock.feature.hedge.common.HedgeInputParser
import com.example.stock.feature.hedge.common.launchHedgeInput
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HedgeRulesViewModel @Inject constructor(
    private val rulesRepository: HedgeRulesRepository,
    specRepository: FuturesContractSpecRepository,
    presetRepository: HedgeRatioPresetRepository,
    private val updateHedgeRules: UpdateHedgeRulesUseCase,
    private val saveRatioPreset: SaveHedgeRatioPresetUseCase,
    private val deleteRatioPreset: DeleteHedgeRatioPresetUseCase
) : ViewModel() {

    val uiState: StateFlow<HedgeRulesUiState> = combine(
        rulesRepository.observe(),
        specRepository.observeAll(),
        presetRepository.observeAll()
    ) { rules, specs, presets ->
        HedgeRulesUiState(rules = rules, specs = specs, presets = presets)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HedgeRulesUiState())

    /**
     * 儲存規則。百分比文字在這裡轉成 bp，大小關係由 UseCase 驗證。
     * 從目前的規則 copy，畫面上沒有的欄位（例如停用的 reserveRatioBp、卡 53 起停用的 reserveMultipleTimes100）保持原值。
     * 有選中空單比例預設組時，三個比例也一起存回那一組（UseCase 處理）。
     */
    fun save(form: HedgeRulesForm, onResult: (String?) -> Unit) {
        launchHedgeInput(onResult) {
            updateHedgeRules(
                rulesRepository.observe().first().copy(
                    lowerBandBp = HedgeInputParser.percentToBp(form.lowerBandText, "區間下限"),
                    upperBandBp = HedgeInputParser.percentToBp(form.upperBandText, "區間上限"),
                    targetBp = HedgeInputParser.percentToBp(form.targetText, "目標"),
                    rebalanceTriggerBp = HedgeInputParser.percentToBp(form.rebalanceTriggerText, "觸發幅度"),
                    maintenanceFloorPct = HedgeInputParser.wholeNumber(form.maintenanceFloorText, "維持率下限"),
                    maintenanceBasePct = HedgeInputParser.wholeNumber(form.maintenanceBaseText, "維持率基準"),
                    withdrawTriggerPct = HedgeInputParser.wholeNumber(form.withdrawTriggerText, "出金門檻"),
                    defaultContractCode = form.defaultContractCode,
                    reserveTargetBp = HedgeInputParser.percentToBp(form.reserveTargetText, "備用金池目標"),
                    resetSellBelowTargetBp = HedgeInputParser.percentToBp(form.resetSellBelowTargetText, "重置賣出比例（未達目標）"),
                    resetSellAtTargetBp = HedgeInputParser.percentToBp(form.resetSellAtTargetText, "重置賣出比例（已達目標）"),
                    sellCapBp = HedgeInputParser.percentToBp(form.sellCapText, "賣出上限"),
                    sellSymbol = form.sellSymbol,
                    optionThreeMaxBp = HedgeInputParser.percentToBp(form.optionThreeMaxText, "選擇 3 開放門檻"),
                    defaultBuySymbol = form.defaultBuySymbol,
                    shortProfitRewardPct = HedgeInputParser.wholeNumber(form.shortProfitRewardText, "空單取利獎勵比例"),
                    selectedRatioPresetId = form.selectedPresetId
                )
            )
        }
    }

    /**
     * 把畫面上的三個比例存成新的一組（2026-12-17）。成功時 onAdded 帶新那一組的 id，
     * 畫面把它設成選中，離開時跟著規則一起存。
     */
    fun addPreset(name: String, form: HedgeRulesForm, onResult: (String?) -> Unit, onAdded: (Long) -> Unit) {
        launchHedgeInput(onResult) {
            val id = saveRatioPreset.add(
                name = name,
                lowerBandBp = HedgeInputParser.percentToBp(form.lowerBandText, "區間下限"),
                targetBp = HedgeInputParser.percentToBp(form.targetText, "目標"),
                upperBandBp = HedgeInputParser.percentToBp(form.upperBandText, "區間上限")
            )
            onAdded(id)
        }
    }

    fun renamePreset(id: Long, name: String, onResult: (String?) -> Unit) {
        launchHedgeInput(onResult) { saveRatioPreset.rename(id, name) }
    }

    /** 刪除預設組；三個比例保持畫面上的值 */
    fun deletePreset(id: Long) {
        viewModelScope.launch { deleteRatioPreset(id) }
    }

    /** 恢復預設：刪掉資料庫裡的那一列，之後讀到的就是預設值（預設組不刪，變成沒有選） */
    fun resetToDefault() {
        viewModelScope.launch { rulesRepository.reset() }
    }
}
