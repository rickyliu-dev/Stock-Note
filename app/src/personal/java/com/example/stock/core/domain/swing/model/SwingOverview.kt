package com.example.stock.core.domain.swing.model

/** 季結算總覽頁（卡 41） */
data class SwingOverview(
    val settings: SwingSettings,
    /** 目前選的波段帳戶；沒選或帳戶已刪除時為 null */
    val account: SwingAccount?,
    /** 由舊到新 */
    val history: List<SwingSettlementRow>,
    /** 已結束還沒結算的季，由舊到新 */
    val dueQuarters: List<SwingQuarter>,
    /** 進行中這一季的即時試算；還沒有結算紀錄、有到期未結算的季或沒選帳戶時為 null */
    val currentPreview: SwingQuarterPreview?,
    /** 償還欠帳（雜項 28）；還沒有結算紀錄或沒選帳戶時為 null */
    val debtStatus: SwingDebtStatus? = null
) {
    /** 還沒有任何結算紀錄：要先補登第一季 */
    val needsFirstSettlement: Boolean get() = history.isEmpty()
}
