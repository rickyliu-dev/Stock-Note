package com.example.stock.feature.swing.prompt

import com.example.stock.core.domain.swing.model.SwingSettlementDraft

/**
 * 到期詢問對話框的狀態（卡 41）。draft 為 null 時不顯示對話框。
 * @param amount 提領金額欄位文字，預設等於可提領 K
 */
data class SwingDuePromptUiState(
    val draft: SwingSettlementDraft? = null,
    val amount: String = "",
    val error: String? = null,
    val isSaving: Boolean = false
)
