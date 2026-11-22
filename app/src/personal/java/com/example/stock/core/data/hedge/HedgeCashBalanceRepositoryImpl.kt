package com.example.stock.core.data.hedge

import com.example.stock.core.domain.hedge.model.HedgeCashBalance
import com.example.stock.core.domain.hedge.repository.HedgeCashBalanceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.Instant
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HedgeCashBalanceRepositoryImpl @Inject constructor(
    private val dao: HedgeCashBalanceDao
) : HedgeCashBalanceRepository {

    override fun observe(): Flow<HedgeCashBalance?> = dao.observe().map { it?.toDomain() }

    override suspend fun save(balance: HedgeCashBalance) {
        dao.upsert(balance.toEntity())
    }
}

private fun HedgeCashBalanceEntity.toDomain() = HedgeCashBalance(
    demandDeposit = demandDeposit,
    shortProfitUnspent = shortProfitUnspent,
    updatedAt = Instant.fromEpochMilliseconds(updatedAt)
)

private fun HedgeCashBalance.toEntity() = HedgeCashBalanceEntity(
    id = HedgeCashBalanceEntity.SINGLE_ROW_ID,
    demandDeposit = demandDeposit,
    shortProfitUnspent = shortProfitUnspent,
    updatedAt = updatedAt.toEpochMilliseconds()
)
