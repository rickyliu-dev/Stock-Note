package com.example.stock.core.data.hedge

import com.example.stock.core.domain.hedge.model.OptionRentConfig
import com.example.stock.core.domain.hedge.repository.OptionRentConfigRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class OptionRentConfigRepositoryImpl @Inject constructor(
    private val dao: OptionRentConfigDao
) : OptionRentConfigRepository {

    // 沒有資料列時回傳預設值；第一次修改才寫入
    override fun observe(): Flow<OptionRentConfig> =
        dao.observe().map { entity -> entity?.toDomain() ?: OptionRentConfig.DEFAULT }

    override suspend fun save(config: OptionRentConfig) {
        dao.upsert(config.toEntity())
    }

    override suspend fun reset() {
        dao.clear()
    }
}

private fun OptionRentConfigEntity.toDomain() = OptionRentConfig(
    pointValue = pointValue,
    strikeDistanceBp = strikeDistanceBp,
    lossShareBp = lossShareBp,
    takeProfitMultipleTimes100 = takeProfitMultipleTimes100,
    takeProfitSpendBp = takeProfitSpendBp,
    rentKeepBp = rentKeepBp,
    rentBuyBackBp = rentBuyBackBp,
    donationYearlyTarget = donationYearlyTarget,
    strikeIntervalPoints = strikeIntervalPoints,
    donationStartYear = donationStartYear,
    feeWednesday = feeWednesday,
    feeFriday = feeFriday,
    feeMonthly = feeMonthly
)

private fun OptionRentConfig.toEntity() = OptionRentConfigEntity(
    id = OptionRentConfigEntity.SINGLE_ROW_ID,
    pointValue = pointValue,
    strikeDistanceBp = strikeDistanceBp,
    lossShareBp = lossShareBp,
    takeProfitMultipleTimes100 = takeProfitMultipleTimes100,
    takeProfitSpendBp = takeProfitSpendBp,
    rentKeepBp = rentKeepBp,
    rentBuyBackBp = rentBuyBackBp,
    donationYearlyTarget = donationYearlyTarget,
    strikeIntervalPoints = strikeIntervalPoints,
    donationStartYear = donationStartYear,
    feeWednesday = feeWednesday,
    feeFriday = feeFriday,
    feeMonthly = feeMonthly
)
