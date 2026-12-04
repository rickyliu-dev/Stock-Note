package com.example.stock.core.data.quote

import com.example.stock.core.data.dataClass.StockQuote
import com.example.stock.core.data.repository.TransactionRepository
import com.example.stock.core.domain.quote.PriceQuote
import com.example.stock.core.domain.quote.QuoteStore
import javax.inject.Inject

/** 用核心既有的 stock_prices 快取 */
class StockPriceQuoteStore @Inject constructor(
    private val transactionRepository: TransactionRepository
) : QuoteStore {

    override suspend fun load(): Map<String, PriceQuote> =
        transactionRepository.getPriceCache().mapValues { (_, q) -> PriceQuote(q.currentPrice, q.change, q.changePercent) }

    override suspend fun save(quotes: Map<String, PriceQuote>) =
        transactionRepository.savePriceCache(quotes.mapValues { (_, q) -> StockQuote(q.price, q.change, q.changePercent) })
}
