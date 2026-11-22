package com.example.stock.feature.hedge.settings

import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.feature.hedge.common.HedgeFormat

/**
 * 規則參數頁的輸入內容：比例用百分比文字輸入（25 代表 25%），T 倍數用倍數文字（4.5），送出時才轉換與驗證。
 */
data class HedgeRulesForm(
    val lowerBandText: String,
    val upperBandText: String,
    val targetText: String,
    val rebalanceTriggerText: String,
    val maintenanceFloorText: String,
    val maintenanceBaseText: String,
    val defaultContractCode: String,
    val reserveMultipleText: String,
    val sellCapText: String,
    val sellSymbol: String,
    val optionThreeMaxText: String,
    val defaultBuySymbol: String
) {
    companion object {
        fun from(rules: HedgeRules) = HedgeRulesForm(
            lowerBandText = HedgeFormat.bpNumber(rules.lowerBandBp),
            upperBandText = HedgeFormat.bpNumber(rules.upperBandBp),
            targetText = HedgeFormat.bpNumber(rules.targetBp),
            rebalanceTriggerText = HedgeFormat.bpNumber(rules.rebalanceTriggerBp),
            maintenanceFloorText = rules.maintenanceFloorPct.toString(),
            maintenanceBaseText = rules.maintenanceBasePct.toString(),
            defaultContractCode = rules.defaultContractCode,
            reserveMultipleText = HedgeFormat.weight(rules.reserveMultipleTimes100),
            sellCapText = HedgeFormat.bpNumber(rules.sellCapBp),
            sellSymbol = rules.sellSymbol,
            optionThreeMaxText = HedgeFormat.bpNumber(rules.optionThreeMaxBp),
            defaultBuySymbol = rules.defaultBuySymbol
        )
    }
}
