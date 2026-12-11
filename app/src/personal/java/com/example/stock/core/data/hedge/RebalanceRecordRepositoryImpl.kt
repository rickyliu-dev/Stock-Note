package com.example.stock.core.data.hedge

import com.example.stock.core.domain.hedge.model.RebalanceReason
import com.example.stock.core.domain.hedge.model.RebalanceRecord
import com.example.stock.core.domain.hedge.repository.RebalanceRecordRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RebalanceRecordRepositoryImpl @Inject constructor(
    private val dao: RebalanceRecordDao
) : RebalanceRecordRepository {

    override fun observeAll(): Flow<List<RebalanceRecord>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun add(record: RebalanceRecord): Long = dao.insert(record.toEntity())

    override suspend fun delete(id: Long) {
        dao.deleteById(id)
    }
}

private fun RebalanceRecordEntity.toDomain() = RebalanceRecord(
    id = id,
    date = parseStoredDate(date),
    // 不認得的原因（例如新版寫入的值）當成建立基準，不讓整個清單讀取失敗
    reason = RebalanceReason.entries.firstOrNull { it.name == reason } ?: RebalanceReason.INITIAL,
    weightedBaseValue = weightedBaseValue,
    shortNotional = shortNotional,
    lotsBefore = lotsBefore,
    lotsAfter = lotsAfter,
    ratioBeforeBp = ratioBeforeBp,
    ratioAfterBp = ratioAfterBp,
    note = note,
    actualMarketValue = actualMarketValue,
    shortPriceTimes100 = shortPriceTimes100
)

private fun RebalanceRecord.toEntity() = RebalanceRecordEntity(
    id = id,
    date = date.toString(),
    reason = reason.name,
    weightedBaseValue = weightedBaseValue,
    shortNotional = shortNotional,
    lotsBefore = lotsBefore,
    lotsAfter = lotsAfter,
    ratioBeforeBp = ratioBeforeBp,
    ratioAfterBp = ratioAfterBp,
    note = note,
    actualMarketValue = actualMarketValue,
    shortPriceTimes100 = shortPriceTimes100
)
