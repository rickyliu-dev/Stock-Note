package com.example.stock.core.domain.swing.model

import kotlinx.datetime.LocalDate

/**
 * 結算頁／到期對話框要顯示的預設值（卡 41）：App 自動帶入，使用者可以修改後再存。
 *
 * @param isFirst 這個帳戶還沒有任何結算紀錄（第一季）：B 帶入帳戶開始時的錢或上季末的資產，可以改；E 為 0
 * @param startBaseDate 第一季的 B 取自哪一天；找不到時為 null（B 帶 0，要手動填），不是第一季時也是 null
 * @param startSellCost 第一季的 B 取自資產快照時，已經從 B 扣掉的預估賣出成本；其他情況是 0
 * @param isBackfill 補登很久以前就開始的帳戶：提領早就發生了，預設不在核心再記一筆
 * @param endValues 季末（或之前最近一天）的現金、市值與預估賣出成本；找不到快照時為 null（F、G 帶 0，要手動填）
 * @param debtRepaid 這一季在結算以外償還的欠帳（已經從 E 扣掉，雜項 28）
 * @param movedStocks C 裡有多少是換帳戶的股票（移入 +、移出 −，照移動當天市值預扣賣出成本）
 */
data class SwingSettlementDraft(
    val accountId: Long,
    val quarter: SwingQuarter,
    val input: SwingSettlementInput,
    val result: SwingSettlementResult,
    val benchmarkStartPriceTimes100: Long?,
    val benchmarkEndPriceTimes100: Long?,
    val isFirst: Boolean,
    val startBaseDate: LocalDate? = null,
    val startSellCost: SwingSellCost = SwingSellCost.NONE,
    val isBackfill: Boolean = false,
    val endValues: SwingAccountValues?,
    val debtRepaid: Long = 0L,
    val movedStocks: Long = 0L
) {
    /** 季末現金與市值取自哪一天的快照；找不到快照時為 null */
    val endValuesDate: LocalDate? get() = endValues?.date
}
