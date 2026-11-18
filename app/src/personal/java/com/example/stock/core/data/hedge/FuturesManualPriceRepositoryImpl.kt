package com.example.stock.core.data.hedge

import com.example.stock.core.domain.hedge.model.FuturesManualPrice
import com.example.stock.core.domain.hedge.repository.FuturesManualPriceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.Instant
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FuturesManualPriceRepositoryImpl @Inject constructor(
    private val dao: FuturesManualPriceDao
) : FuturesManualPriceRepository {

    override fun observeAll(): Flow<List<FuturesManualPrice>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun upsert(price: FuturesManualPrice) {
        dao.upsert(price.toEntity())
    }

    override suspend fun delete(contractCode: String, contractMonth: String) {
        dao.delete(contractCode, contractMonth)
    }
}

private fun FuturesManualPriceEntity.toDomain() = FuturesManualPrice(
    contractCode = contractCode,
    contractMonth = contractMonth,
    priceTimes100 = priceTimes100,
    updatedAt = Instant.fromEpochMilliseconds(updatedAt)
)

private fun FuturesManualPrice.toEntity() = FuturesManualPriceEntity(
    contractCode = contractCode,
    contractMonth = contractMonth,
    priceTimes100 = priceTimes100,
    updatedAt = updatedAt.toEpochMilliseconds()
)
