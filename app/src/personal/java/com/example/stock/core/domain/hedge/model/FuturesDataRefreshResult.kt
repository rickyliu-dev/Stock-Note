package com.example.stock.core.domain.hedge.model

/** 期貨價格與原始保證金一起更新的結果（雜項 24） */
data class FuturesDataRefreshResult(
    val futures: FuturesQuoteRefreshResult,
    val margins: FuturesMarginRefreshResult
)
