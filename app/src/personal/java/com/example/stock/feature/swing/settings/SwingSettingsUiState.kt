package com.example.stock.feature.swing.settings

import com.example.stock.core.domain.swing.model.SwingAccount

/**
 * 季結算設定頁的狀態（卡 41）。欄位是文字，按儲存才轉成數字並檢查。
 * @param accountId 選的波段帳戶；null 代表不選
 */
data class SwingSettingsUiState(
    val isLoading: Boolean = true,
    val accounts: List<SwingAccount> = emptyList(),
    val accountId: Long? = null,
    val profitSharePercent: String = "",
    val cashCapPercent: String = "",
    val buckets: List<SwingBucketForm> = emptyList(),
    val error: String? = null,
    val isSaving: Boolean = false,
    val saved: Boolean = false
)
