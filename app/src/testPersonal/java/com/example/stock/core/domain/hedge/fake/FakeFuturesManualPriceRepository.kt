package com.example.stock.core.domain.hedge.fake

import com.example.stock.core.domain.hedge.model.FuturesManualPrice
import com.example.stock.core.domain.hedge.repository.FuturesManualPriceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeFuturesManualPriceRepository : FuturesManualPriceRepository {
    val prices = MutableStateFlow<List<FuturesManualPrice>>(emptyList())

    override fun observeAll(): Flow<List<FuturesManualPrice>> = prices

    override suspend fun upsert(price: FuturesManualPrice) {
        prices.value = prices.value
            .filterNot { it.contractCode == price.contractCode && it.contractMonth == price.contractMonth } + price
    }

    override suspend fun delete(contractCode: String, contractMonth: String) {
        prices.value = prices.value
            .filterNot { it.contractCode == contractCode && it.contractMonth == contractMonth }
    }
}
