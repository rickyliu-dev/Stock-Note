package com.example.stock.core.domain.hedge.fake

import com.example.stock.core.domain.hedge.repository.SpotQuoteRefresher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.datetime.Instant

/** 測試用：記下被要求更新的代號，[failing] 裡的代號回報為抓不到 */
class FakeSpotQuoteRefresher(
    var failing: Set<String> = emptySet()
) : SpotQuoteRefresher {
    val requests = mutableListOf<List<String>>()
    override val lastRefreshedAt: Flow<Instant?> = MutableStateFlow(null)

    override suspend fun refresh(symbols: Collection<String>): Set<String> {
        requests += symbols.toList()
        return symbols.filter { it in failing }.toSet()
    }
}
