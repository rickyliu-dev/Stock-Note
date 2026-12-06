package com.example.stock.core.domain.swing.model

/**
 * 使用者在結算頁／到期對話框按確認時送出的內容（卡 41）。
 * @param recordWithdrawal 是否同時在核心記一筆分紅提領的出金（M > 0 才會記）；補登歷史季時通常不記
 */
data class SwingSettlementCommand(
    val quarter: SwingQuarter,
    val input: SwingSettlementInput,
    val benchmarkStartPriceTimes100: Long?,
    val benchmarkEndPriceTimes100: Long?,
    val recordWithdrawal: Boolean
)
