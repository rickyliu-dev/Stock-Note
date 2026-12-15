package com.example.stock.core.data.hedge

import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.model.FuturesSide
import com.example.stock.core.domain.hedge.repository.FuturesPositionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FuturesPositionRepositoryImpl @Inject constructor(
    private val dao: FuturesPositionDao
) : FuturesPositionRepository {

    override fun observeAll(): Flow<List<FuturesPosition>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getById(id: Long): FuturesPosition? = dao.getById(id)?.toDomain()

    override suspend fun countByContract(contractCode: String): Int = dao.countByContract(contractCode)

    override suspend fun insert(position: FuturesPosition): Long = dao.insert(position.toEntity())

    override suspend fun update(position: FuturesPosition) {
        dao.update(position.toEntity())
    }

    override suspend fun delete(id: Long) {
        dao.deleteById(id)
    }

    override suspend fun splitClose(closedPart: FuturesPosition, remainingPart: FuturesPosition) {
        dao.splitClose(closedPart.toEntity(), remainingPart.toEntity())
    }
}

private fun FuturesPositionEntity.toDomain() = FuturesPosition(
    id = id,
    contractCode = contractCode,
    contractMonth = contractMonth,
    // 只認得 LONG；其餘（SHORT，或日後資料出錯的值）一律當成空單。
    // 寧可多算空方曝險、讓比例看起來偏高而去檢查，也不要默默少算
    side = if (side == FuturesSide.LONG.name) FuturesSide.LONG else FuturesSide.SHORT,
    lots = lots,
    openDate = parseStoredDate(openDate),
    openPriceTimes100 = openPriceTimes100,
    openFeeAndTax = openFeeAndTax,
    closeDate = closeDate?.let { parseStoredDate(it) },
    closePriceTimes100 = closePriceTimes100,
    closeFeeAndTax = closeFeeAndTax,
    note = note,
    dividendAdjustment = dividendAdjustment
)

private fun FuturesPosition.toEntity() = FuturesPositionEntity(
    id = id,
    contractCode = contractCode,
    contractMonth = contractMonth,
    side = side.name,
    lots = lots,
    openDate = openDate.toString(),
    openPriceTimes100 = openPriceTimes100,
    openFeeAndTax = openFeeAndTax,
    closeDate = closeDate?.toString(),
    closePriceTimes100 = closePriceTimes100,
    closeFeeAndTax = closeFeeAndTax,
    note = note,
    dividendAdjustment = dividendAdjustment
)
