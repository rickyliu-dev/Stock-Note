package com.example.stock.core.domain.hedge.fake

import com.example.stock.core.domain.hedge.model.SpotAccount
import com.example.stock.core.domain.hedge.model.SpotHolding
import com.example.stock.core.domain.hedge.model.SpotTrade
import com.example.stock.core.domain.hedge.repository.SpotHoldingsSource
import java.math.BigDecimal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** 測試用：直接改 MutableStateFlow 的值來模擬核心的持股與報價變動 */
class FakeSpotHoldingsSource : SpotHoldingsSource {
    val accounts = MutableStateFlow<List<SpotAccount>>(emptyList())
    val holdings = MutableStateFlow<List<SpotHolding>>(emptyList())
    val quotePrices = MutableStateFlow<Map<String, BigDecimal>>(emptyMap())
    val cashBalances = MutableStateFlow<Map<Long, BigDecimal>>(emptyMap())
    val trades = MutableStateFlow<List<SpotTrade>>(emptyList())

    override fun observeAccounts(): Flow<List<SpotAccount>> = accounts
    override fun observeHoldings(): Flow<List<SpotHolding>> = holdings
    override fun observeQuotePrices(): Flow<Map<String, BigDecimal>> = quotePrices
    override fun observeCashBalances(): Flow<Map<Long, BigDecimal>> = cashBalances
    override fun observeTrades(): Flow<List<SpotTrade>> = trades
}
