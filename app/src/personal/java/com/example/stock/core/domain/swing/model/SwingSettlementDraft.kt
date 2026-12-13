package com.example.stock.core.domain.swing.model

import kotlinx.datetime.LocalDate

/**
 * 結算頁／到期對話框要顯示的預設值（卡 41）：App 自動帶入，使用者可以修改後再存。
 *
 * @param isFirst 還沒有任何結算紀錄（補登第一季）：B 要手動輸入，E 為 0
 * @param endValuesDate 季末現金與市值取自哪一天的快照；找不到快照時為 null（F、G 帶 0，要手動填）
 * @param debtRepaid 這一季在結算以外償還的欠帳（已經從 E 扣掉，雜項 28）
 */
data class SwingSettlementDraft(
    val quarter: SwingQuarter,
    val input: SwingSettlementInput,
    val result: SwingSettlementResult,
    val benchmarkStartPriceTimes100: Long?,
    val benchmarkEndPriceTimes100: Long?,
    val isFirst: Boolean,
    val endValuesDate: LocalDate?,
    val debtRepaid: Long = 0L
)
