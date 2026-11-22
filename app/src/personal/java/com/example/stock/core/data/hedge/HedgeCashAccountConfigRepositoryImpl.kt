package com.example.stock.core.data.hedge

import com.example.stock.core.domain.hedge.model.HedgeCashAccountConfig
import com.example.stock.core.domain.hedge.repository.HedgeCashAccountConfigRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HedgeCashAccountConfigRepositoryImpl @Inject constructor(
    private val dao: HedgeCashAccountConfigDao
) : HedgeCashAccountConfigRepository {

    override fun observeAll(): Flow<List<HedgeCashAccountConfig>> =
        dao.observeAll().map { list -> list.map { HedgeCashAccountConfig(it.accountId, it.includeInPool) } }

    override suspend fun save(config: HedgeCashAccountConfig) {
        dao.upsert(HedgeCashAccountConfigEntity(config.accountId, config.includeInPool))
    }
}
