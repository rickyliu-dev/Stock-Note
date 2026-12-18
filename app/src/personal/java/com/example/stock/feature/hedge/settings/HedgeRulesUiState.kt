package com.example.stock.feature.hedge.settings

import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.model.HedgeRatioPreset
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.HedgeWithdrawPreset

/**
 * 規則參數頁的狀態。
 *
 * @param rules 資料庫裡目前的規則；null 代表還在讀取
 * @param specs 契約清單（選預設契約用）
 * @param presets 空單比例預設組（2026-12-17）
 * @param withdrawPresets 出金門檻預設組（2026-12-18）
 */
data class HedgeRulesUiState(
    val rules: HedgeRules? = null,
    val specs: List<FuturesContractSpec> = emptyList(),
    val presets: List<HedgeRatioPreset> = emptyList(),
    val withdrawPresets: List<HedgeWithdrawPreset> = emptyList()
)
