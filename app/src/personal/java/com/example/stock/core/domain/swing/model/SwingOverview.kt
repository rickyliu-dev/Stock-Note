package com.example.stock.core.domain.swing.model

/** 季結算總覽頁（卡 41）。每個波段帳戶各自一條結算（2026-12-30） */
data class SwingOverview(
    val settings: SwingSettings,
    /** 目前選的波段帳戶；沒選或帳戶已刪除時為 null */
    val account: SwingAccount?,
    /** 可以看的帳戶：目前的波段帳戶，加上其他有結算紀錄的 */
    val tabs: List<SwingAccountTab>,
    /** 現在看的是哪個帳戶；沒選帳戶也沒有紀錄時為 null */
    val viewedAccountId: Long?,
    /** 現在看的那個帳戶的結算，由舊到新 */
    val history: List<SwingSettlementRow>,
    /** 已結束還沒結算的季，由舊到新；看其他帳戶時是空的 */
    val dueQuarters: List<SwingQuarter>,
    /** 進行中這一季的即時試算；看其他帳戶、有到期未結算的季、還沒開始結算的舊帳戶時為 null */
    val currentPreview: SwingQuarterPreview?,
    /** 償還欠帳（雜項 28）；看其他帳戶或還沒有結算紀錄時為 null */
    val debtStatus: SwingDebtStatus? = null,
    /** 目前的波段帳戶從哪一季開始；還沒有任何交易時為 null */
    val startQuarter: SwingQuarter? = null,
    /** 還沒確認是哪個帳戶的舊紀錄；都確認了就是 null */
    val legacy: SwingLegacyRecords? = null
) {
    /** 看的是目前的波段帳戶：才能結算、修改、刪除、記償還 */
    val isViewingSelected: Boolean get() = account != null && viewedAccountId == account.id

    /** 目前的波段帳戶還沒有任何結算紀錄 */
    val hasNoSettlement: Boolean get() = isViewingSelected && legacy == null && history.isEmpty()

    /** 很久以前就有的帳戶第一次用季結算：由使用者選從哪一季補登 */
    val needsFirstSettlement: Boolean
        get() = hasNoSettlement && startQuarter != null && dueQuarters.isEmpty() && currentPreview == null
}
