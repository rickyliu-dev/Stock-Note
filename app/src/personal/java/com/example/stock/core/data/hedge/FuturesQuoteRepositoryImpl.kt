package com.example.stock.core.data.hedge

import com.example.stock.core.domain.hedge.model.FuturesQuote
import com.example.stock.core.domain.hedge.repository.FuturesQuoteRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.Instant
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FuturesQuoteRepositoryImpl @Inject constructor(
    private val dao: FuturesQuoteDao
) : FuturesQuoteRepository {

    override fun observeAll(): Flow<List<FuturesQuote>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun saveAll(quotes: List<FuturesQuote>) {
        dao.upsertAll(quotes.map { it.toEntity() })
    }
}

private fun FuturesQuoteEntity.toDomain() = FuturesQuote(
    contractCode = contractCode,
    contractMonth = contractMonth,
    priceTimes100 = priceTimes100,
    isSettlement = isSettlement,
    tradingDate = parseStoredDate(tradingDate),
    fetchedAt = Instant.fromEpochMilliseconds(fetchedAt)
)

private fun FuturesQuote.toEntity() = FuturesQuoteEntity(
    contractCode = contractCode,
    contractMonth = contractMonth,
    priceTimes100 = priceTimes100,
    isSettlement = isSettlement,
    tradingDate = tradingDate.toString(),
    fetchedAt = fetchedAt.toEpochMilliseconds()
)
