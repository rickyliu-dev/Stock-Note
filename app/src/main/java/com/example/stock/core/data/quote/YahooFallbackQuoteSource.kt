package com.example.stock.core.data.quote

import com.example.stock.core.domain.repository.StockRepository
import com.example.stock.core.domain.quote.FallbackQuoteSource
import com.example.stock.core.domain.quote.PriceQuote
import javax.inject.Inject

/** 走核心既有的 StockRepository.fetchStockDetail()（Yahoo） */
class YahooFallbackQuoteSource @Inject constructor(
    private val stockRepository: StockRepository
) : FallbackQuoteSource {

    override suspend fun fetch(symbol: String): PriceQuote? =
        stockRepository.fetchStockDetail(symbol)?.let { PriceQuote(it.currentPrice, it.change, it.changePercent) }
}
