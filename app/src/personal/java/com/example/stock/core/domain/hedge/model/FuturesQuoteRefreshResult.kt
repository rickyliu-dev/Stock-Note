package com.example.stock.core.domain.hedge.model

/**
 * 期貨價格自動更新的結果（卡 3-6）。
 *
 * @param updated 這次更新到的「契約 月份」，例如 "SRF 202612"
 * @param nearMonth 順便存下的各契約近月價格「契約 月份」（雜項 23；已在 updated 的不重複列）
 * @param failed 抓不到的「契約 月份」（契約沒設定期交所代碼、資料裡找不到、或整個抓取失敗），舊價格保留
 * @param error 整個抓取失敗時的原因；部分成功時為 null
 * @param skippedAsFresh 每個要抓的契約月份在 1 小時內都已經抓過，這次沒有送出請求
 * @param expired 已過預估結算日仍未平倉的「契約 月份」：期交所已經沒有這個月份，沒有送請求、也不算抓不到（雜項 21）
 * @param clearedManual 手動現價比這次抓到的期交所價格舊而被清除的「契約 月份」（見 ManualPriceExpiry）
 */
data class FuturesQuoteRefreshResult(
    val updated: List<String>,
    val failed: List<String>,
    val nearMonth: List<String> = emptyList(),
    val error: String? = null,
    val skippedAsFresh: Boolean = false,
    val clearedManual: List<String> = emptyList(),
    val expired: List<String> = emptyList()
)
