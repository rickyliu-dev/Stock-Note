package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.model.FuturesDataRefreshResult
import javax.inject.Inject

/**
 * 期貨價格（卡 3-6）＋原始保證金（卡 30）一起更新（雜項 24）。
 * 週檢視頁的按鈕、打開週檢視頁、首頁「更新」都走這裡；期貨價格 1 小時內已抓過時兩者都不送請求。
 */
class RefreshFuturesDataUseCase @Inject constructor(
    private val refreshFuturesQuotes: RefreshFuturesQuotesUseCase,
    private val refreshFuturesMargins: RefreshFuturesMarginsUseCase
) {
    suspend operator fun invoke(): FuturesDataRefreshResult {
        val futures = refreshFuturesQuotes()
        val margins = refreshFuturesMargins(skip = futures.skippedAsFresh)
        return FuturesDataRefreshResult(futures, margins)
    }
}
