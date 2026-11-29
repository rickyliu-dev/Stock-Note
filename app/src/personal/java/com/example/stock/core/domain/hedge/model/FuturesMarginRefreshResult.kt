package com.example.stock.core.domain.hedge.model

/**
 * 原始保證金自動更新的結果（卡 30）。
 *
 * @param changes 數字有變而更新的契約
 * @param failed 抓不到的契約代碼（表整個抓不到、或表裡找不到），舊值保留
 * @param error 有表整個抓不到時的原因（多張表失敗時用「；」串起來）；全部成功時 null
 * @param skipped 這次沒有送請求（期貨價格 1 小時內已更新過，保證金看同一個時間；或沒有要更新的契約）
 */
data class FuturesMarginRefreshResult(
    val changes: List<FuturesMarginChange> = emptyList(),
    val failed: List<String> = emptyList(),
    val error: String? = null,
    val skipped: Boolean = false
)
