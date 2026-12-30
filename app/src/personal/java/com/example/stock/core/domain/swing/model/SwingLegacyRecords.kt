package com.example.stock.core.domain.swing.model

/**
 * 還沒確認是哪個帳戶的舊紀錄（v41 以前，2026-12-30）。確認之前不能結算，避免接到錯的帳戶。
 *
 * @param quarters 有結算的季，由舊到新
 * @param candidates 可能的帳戶：那時候就已經有交易的
 * @param suggestedAccountId 目前選的波段帳戶（在 [candidates] 裡才有），畫面先選好
 */
data class SwingLegacyRecords(
    val quarters: List<SwingQuarter>,
    val candidates: List<SwingAccountTab>,
    val suggestedAccountId: Long?
)
