package com.example.stock.core.domain.quote

import kotlinx.datetime.LocalDate

/**
 * @param quotes 這次抓到的報價
 * @param failed 抓不到的代號（快取維持原值）
 * @param misDate 見 [TwQuotes.misDate]
 */
data class RefreshQuotesResult(
    val quotes: Map<String, PriceQuote>,
    val failed: Set<String>,
    val misDate: LocalDate?
)
