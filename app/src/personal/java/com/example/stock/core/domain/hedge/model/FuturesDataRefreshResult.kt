package com.example.stock.core.domain.hedge.model

/**
 * 期貨價格與原始保證金一起更新的結果（雜項 24）。
 *
 * @param futures 期交所日行情（約落後一個交易日，1 小時節流）
 * @param margins 原始保證金
 * @param intraday 期交所 MIS 盤中／夜盤價格（第二段）
 */
data class FuturesDataRefreshResult(
    val futures: FuturesQuoteRefreshResult,
    val margins: FuturesMarginRefreshResult,
    val intraday: FuturesIntradayRefreshResult = FuturesIntradayRefreshResult()
) {
    /**
     * 合併日行情與 MIS，給畫面顯示用：MIS 抓到的不算抓不到；
     * MIS 有更新時不算「1 小時內已更新過」（日行情的節流只代表日行情沒重抓）。
     */
    fun mergedFutures(): FuturesQuoteRefreshResult = futures.copy(
        updated = (futures.updated + intraday.updated).distinct(),
        failed = futures.failed.filter { it !in intraday.updated },
        skippedAsFresh = futures.skippedAsFresh && intraday.updated.isEmpty()
    )
}
