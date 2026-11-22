package com.example.stock.feature.hedge.simulation

import com.example.stock.core.domain.hedge.model.HedgeOverview
import com.example.stock.core.domain.hedge.model.HedgeSymbolRow
import com.example.stock.core.domain.hedge.model.OptionThreeEligibility
import com.example.stock.core.domain.hedge.model.OptionThreeResult
import com.example.stock.core.domain.hedge.model.OptionTwoResult

/**
 * 下跌獲利試算頁的狀態（輔助 B）。
 *
 * @param candidates 選擇 2 可以選的標的：新台幣帳戶中有持股的「帳戶＋代號」，權重取避險標的頁的設定
 * @param accountNames 帳戶 id → 名稱（同一代號在多個帳戶時顯示用）
 * @param purchases 選擇 2 的輸入列
 * @param optionTwoResult／[optionTwoError] 兩者最多一個有值；輸入還沒填完時兩個都是 null
 * @param closableLots 選擇 3 可以平的空單口數合計
 */
data class HedgeSimulationUiState(
    val overview: HedgeOverview? = null,
    val candidates: List<HedgeSymbolRow> = emptyList(),
    val accountNames: Map<Long, String> = emptyMap(),
    val purchases: List<PurchaseInput> = emptyList(),
    val optionTwoResult: OptionTwoResult? = null,
    val optionTwoError: String? = null,
    val eligibility: OptionThreeEligibility? = null,
    val closableLots: Long = 0L,
    val closeLotsText: String = "",
    val optionThreeResult: OptionThreeResult? = null,
    val optionThreeError: String? = null
)
