package com.example.stock.feature.swing.settlement

import com.example.stock.core.domain.swing.model.SwingAccountValues
import com.example.stock.core.domain.swing.model.SwingAllocation
import com.example.stock.core.domain.swing.model.SwingQuarter
import com.example.stock.core.domain.swing.model.SwingSellCost
import com.example.stock.core.domain.swing.model.SwingSettlementResult
import kotlinx.datetime.LocalDate

/**
 * 結算頁的狀態（卡 41）。
 * @param isFirst 第一季（B、E 可以手動輸入；其他季由上一季帶入，不能改）
 * @param startBaseDate 第一季的 B 是帶入哪一天的錢（新結算才有）；null = 找不到，要手動填
 * @param startSellCost 第一季的 B 取自資產快照時，已經從 B 扣掉的預估賣出成本
 * @param isBackfill 補登很久以前就開始的帳戶（標題寫「補登」，預設不記提領）
 * @param endValues 季末的現金、市值與預估賣出成本（新結算才有）；null 且 endValuesMissing 時要手動填
 * @param debtRepaid 本季在結算以外償還的欠帳，已經從 E 扣掉（新結算才有，雜項 28）
 * @param movedStocks C 裡有多少是換帳戶的股票（移入 +、移出 −；新結算才有，2026-12-30）
 * @param result、allocation 依目前欄位即時計算；欄位不是數字時為 null，原因在 formError
 */
data class SwingSettlementUiState(
    val quarter: SwingQuarter,
    val mode: SwingSettlementMode,
    val isLoading: Boolean = true,
    val loadError: String? = null,
    val form: SwingSettlementForm = SwingSettlementForm(),
    val isFirst: Boolean = false,
    val startBaseDate: LocalDate? = null,
    val startSellCost: SwingSellCost = SwingSellCost.NONE,
    val isBackfill: Boolean = false,
    val profitShareBp: Long = 0L,
    val cashCapBp: Long = 0L,
    val endValues: SwingAccountValues? = null,
    val endValuesMissing: Boolean = false,
    val debtRepaid: Long = 0L,
    val movedStocks: Long = 0L,
    val result: SwingSettlementResult? = null,
    val allocation: SwingAllocation? = null,
    val formError: String? = null,
    val saveError: String? = null,
    val isSaving: Boolean = false,
    val saved: Boolean = false
)
