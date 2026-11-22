package com.example.stock.core.domain.hedge.fake

import com.example.stock.core.domain.hedge.model.FuturesQuote
import com.example.stock.core.domain.hedge.repository.FuturesQuoteRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** 和正式的表一樣以「契約＋月份」為鍵：再存就覆蓋，沒傳的保留 */
class FakeFuturesQuoteRepository : FuturesQuoteRepository {
    val quotes = MutableStateFlow<List<FuturesQuote>>(emptyList())

    override fun observeAll(): Flow<List<FuturesQuote>> = quotes

    override suspend fun saveAll(quotes: List<FuturesQuote>) {
        val keys = quotes.map { it.contractCode to it.contractMonth }.toSet()
        this.quotes.value = this.quotes.value.filterNot { (it.contractCode to it.contractMonth) in keys } + quotes
    }
}
