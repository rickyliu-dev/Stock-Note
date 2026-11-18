package com.example.stock.feature.hedge.settings

import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.feature.hedge.common.HedgeFormat

/**
 * 規則參數頁的輸入內容：全部用百分比文字輸入（25 代表 25%），送出時才轉成 bp 與驗證。
 */
data class HedgeRulesForm(
    val lowerBandText: String,
    val upperBandText: String,
    val targetText: String,
    val rebalanceTriggerText: String,
    val maintenanceFloorText: String,
    val maintenanceBaseText: String,
    val defaultContractCode: String
) {
    companion object {
        fun from(rules: HedgeRules) = HedgeRulesForm(
            lowerBandText = HedgeFormat.bpNumber(rules.lowerBandBp),
            upperBandText = HedgeFormat.bpNumber(rules.upperBandBp),
            targetText = HedgeFormat.bpNumber(rules.targetBp),
            rebalanceTriggerText = HedgeFormat.bpNumber(rules.rebalanceTriggerBp),
            maintenanceFloorText = rules.maintenanceFloorPct.toString(),
            maintenanceBaseText = rules.maintenanceBasePct.toString(),
            defaultContractCode = rules.defaultContractCode
        )
    }
}
