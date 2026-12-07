package com.example.stock.core.domain.hedge.model

/**
 * 期交所 MIS 盤中／夜盤報價更新的結果（雜項 24 第二段）。
 *
 * @param updated 這次寫入的「契約 月份」，例如 "TX 202612"
 * @param failed MIS 沒有的「契約 月份」或整個契約都抓不到（照舊用日行情）
 * @param error 全部都抓不到時的原因；有抓到任何一筆時為 null
 */
data class FuturesIntradayRefreshResult(
    val updated: List<String> = emptyList(),
    val failed: List<String> = emptyList(),
    val error: String? = null
)
