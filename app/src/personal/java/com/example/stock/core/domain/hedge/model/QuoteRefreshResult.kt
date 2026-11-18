package com.example.stock.core.domain.hedge.model

/**
 * 避險頁更新報價的結果。
 *
 * @param requestedSymbols 這次要更新的代號（所有帳戶的持股＋契約設定的 proxySymbol），已排序
 * @param failedSymbols 抓不到報價的代號，已排序；這些代號仍沿用舊報價或平均成本，畫面要列出來
 */
data class QuoteRefreshResult(
    val requestedSymbols: List<String>,
    val failedSymbols: List<String>
) {
    val succeededCount: Int get() = requestedSymbols.size - failedSymbols.size
}
