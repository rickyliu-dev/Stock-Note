package com.example.stock.core.domain.hedge.fake

import com.example.stock.core.domain.hedge.HedgeSymbolConfig
import com.example.stock.core.domain.hedge.HedgeSymbolConfigRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeHedgeSymbolConfigRepository : HedgeSymbolConfigRepository {
    val configs = MutableStateFlow<List<HedgeSymbolConfig>>(emptyList())

    override fun getConfigsByAccount(accountId: Long): Flow<List<HedgeSymbolConfig>> =
        configs.map { list -> list.filter { it.accountId == accountId } }

    override fun getAllConfigs(): Flow<List<HedgeSymbolConfig>> = configs

    override suspend fun upsertConfig(config: HedgeSymbolConfig) {
        configs.value = configs.value
            .filterNot { it.accountId == config.accountId && it.symbol == config.symbol } + config
    }

    override suspend fun deleteConfig(accountId: Long, symbol: String) {
        configs.value = configs.value.filterNot { it.accountId == accountId && it.symbol == symbol }
    }

    override suspend fun replaceConfigs(removeSymbols: List<String>, config: HedgeSymbolConfig) {
        configs.value = configs.value.filterNot { it.accountId == config.accountId && it.symbol in removeSymbols }
        upsertConfig(config)
    }
}
