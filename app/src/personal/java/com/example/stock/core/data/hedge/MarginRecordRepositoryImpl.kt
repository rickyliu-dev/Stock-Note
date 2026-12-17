package com.example.stock.core.data.hedge

import com.example.stock.core.domain.hedge.model.MarginRecord
import com.example.stock.core.domain.hedge.repository.MarginRecordRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MarginRecordRepositoryImpl @Inject constructor(
    private val dao: MarginRecordDao
) : MarginRecordRepository {

    override fun observeAll(): Flow<List<MarginRecord>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun add(record: MarginRecord): Long = dao.insert(record.toEntity())

    override suspend fun delete(id: Long) {
        dao.deleteById(id)
    }

    override suspend fun deleteAllExcept(id: Long) {
        dao.deleteAllExcept(id)
    }
}

private fun MarginRecordEntity.toDomain() = MarginRecord(
    id = id,
    date = parseStoredDate(date),
    equity = equity,
    originalMarginTotal = originalMarginTotal,
    note = note,
    futuresPnlAtRecord = futuresPnlAtRecord,
    netTransfersAtRecord = netTransfersAtRecord
)

private fun MarginRecord.toEntity() = MarginRecordEntity(
    id = id,
    date = date.toString(),
    equity = equity,
    originalMarginTotal = originalMarginTotal,
    note = note,
    futuresPnlAtRecord = futuresPnlAtRecord,
    netTransfersAtRecord = netTransfersAtRecord
)
