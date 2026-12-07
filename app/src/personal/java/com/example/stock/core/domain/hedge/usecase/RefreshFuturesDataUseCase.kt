package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.model.FuturesDataRefreshResult
import javax.inject.Inject

/**
 * 期貨價格（卡 3-6 日行情、雜項 24 MIS 即時價）＋原始保證金（卡 30）一起更新（雜項 24）。
 * 週檢視頁的按鈕、打開週檢視頁、首頁「更新」都走這裡。
 *
 * 順序：日行情（1 小時節流）→ 原始保證金（日行情跳過時也跳過）→ MIS 即時價（每次都抓，最新的寫在最後）。
 * 日行情不會蓋掉 MIS 寫入的較新交易日價格（見 RefreshFuturesQuotesUseCase）。
 */
class RefreshFuturesDataUseCase @Inject constructor(
    private val refreshFuturesQuotes: RefreshFuturesQuotesUseCase,
    private val refreshFuturesMargins: RefreshFuturesMarginsUseCase,
    private val refreshFuturesIntraday: RefreshFuturesIntradayUseCase
) {
    suspend operator fun invoke(): FuturesDataRefreshResult {
        val futures = refreshFuturesQuotes()
        val margins = refreshFuturesMargins(skip = futures.skippedAsFresh)
        val intraday = refreshFuturesIntraday()
        return FuturesDataRefreshResult(futures, margins, intraday)
    }
}
