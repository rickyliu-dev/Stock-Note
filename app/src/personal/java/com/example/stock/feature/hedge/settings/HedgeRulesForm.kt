package com.example.stock.feature.hedge.settings

import com.example.stock.core.domain.hedge.model.HedgeRatioPreset
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.HedgeWithdrawPreset
import com.example.stock.feature.hedge.common.HedgeFormat
import kotlinx.serialization.Serializable

/**
 * 規則參數頁的輸入內容：比例用百分比文字輸入（25 代表 25%；備用金池目標 33.33 存 3333），送出時才轉換與驗證。
 * 卡 53 起不再顯示 T 倍數（reserveMultipleTimes100 停用，儲存時保持原值）。
 */
@Serializable
data class HedgeRulesForm(
    val lowerBandText: String,
    val upperBandText: String,
    val targetText: String,
    val rebalanceTriggerText: String,
    val maintenanceFloorText: String,
    val maintenanceBaseText: String,
    val withdrawTriggerText: String,
    val defaultContractCode: String,
    val reserveTargetText: String,
    val resetSellBelowTargetText: String,
    val resetSellAtTargetText: String,
    val sellCapText: String,
    val sellSymbol: String,
    val optionThreeMaxText: String,
    val defaultBuySymbol: String,
    val shortProfitRewardText: String,
    /** 選中的空單比例預設組（2026-12-17）；null 代表沒有選 */
    val selectedPresetId: Long? = null,
    /** 選中的出金門檻預設組（2026-12-18）；null 代表沒有選 */
    val selectedWithdrawPresetId: Long? = null
) {
    /** 點了某一組：三個比例換成那一組的值 */
    fun withPreset(preset: HedgeRatioPreset) = copy(
        lowerBandText = HedgeFormat.bpNumber(preset.lowerBandBp),
        targetText = HedgeFormat.bpNumber(preset.targetBp),
        upperBandText = HedgeFormat.bpNumber(preset.upperBandBp),
        selectedPresetId = preset.id
    )

    /** 點了某一組出金門檻：維持率下限、基準、出金門檻換成那一組的值 */
    fun withWithdrawPreset(preset: HedgeWithdrawPreset) = copy(
        maintenanceFloorText = preset.maintenanceFloorPct.toString(),
        maintenanceBaseText = preset.maintenanceBasePct.toString(),
        withdrawTriggerText = preset.withdrawTriggerPct.toString(),
        selectedWithdrawPresetId = preset.id
    )

    companion object {
        fun from(rules: HedgeRules) = HedgeRulesForm(
            lowerBandText = HedgeFormat.bpNumber(rules.lowerBandBp),
            upperBandText = HedgeFormat.bpNumber(rules.upperBandBp),
            targetText = HedgeFormat.bpNumber(rules.targetBp),
            rebalanceTriggerText = HedgeFormat.bpNumber(rules.rebalanceTriggerBp),
            maintenanceFloorText = rules.maintenanceFloorPct.toString(),
            maintenanceBaseText = rules.maintenanceBasePct.toString(),
            withdrawTriggerText = rules.withdrawTriggerPct.toString(),
            defaultContractCode = rules.defaultContractCode,
            reserveTargetText = HedgeFormat.bpNumber(rules.reserveTargetBp),
            resetSellBelowTargetText = HedgeFormat.bpNumber(rules.resetSellBelowTargetBp),
            resetSellAtTargetText = HedgeFormat.bpNumber(rules.resetSellAtTargetBp),
            sellCapText = HedgeFormat.bpNumber(rules.sellCapBp),
            sellSymbol = rules.sellSymbol,
            optionThreeMaxText = HedgeFormat.bpNumber(rules.optionThreeMaxBp),
            defaultBuySymbol = rules.defaultBuySymbol,
            shortProfitRewardText = rules.shortProfitRewardPct.toString(),
            selectedPresetId = rules.selectedRatioPresetId,
            selectedWithdrawPresetId = rules.selectedWithdrawPresetId
        )
    }
}
