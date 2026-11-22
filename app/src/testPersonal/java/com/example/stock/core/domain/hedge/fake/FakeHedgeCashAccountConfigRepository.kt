package com.example.stock.core.domain.hedge.fake

import com.example.stock.core.domain.hedge.model.HedgeCashAccountConfig
import com.example.stock.core.domain.hedge.repository.HedgeCashAccountConfigRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeHedgeCashAccountConfigRepository : HedgeCashAccountConfigRepository {
    val configs = MutableStateFlow<List<HedgeCashAccountConfig>>(emptyList())

    override fun observeAll(): Flow<List<HedgeCashAccountConfig>> = configs

    override suspend fun save(config: HedgeCashAccountConfig) {
        configs.value = configs.value.filter { it.accountId != config.accountId } + config
    }
}
