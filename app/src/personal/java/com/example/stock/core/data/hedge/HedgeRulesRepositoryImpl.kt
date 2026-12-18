package com.example.stock.core.data.hedge

import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.repository.HedgeRulesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HedgeRulesRepositoryImpl @Inject constructor(
    private val dao: HedgeRulesDao
) : HedgeRulesRepository {

    // 沒有資料列時回傳預設值；第一次修改才寫入
    override fun observe(): Flow<HedgeRules> =
        dao.observe().map { entity -> entity?.toDomain() ?: HedgeRules.DEFAULT }

    override suspend fun save(rules: HedgeRules) {
        dao.upsert(rules.toEntity())
    }

    override suspend fun reset() {
        dao.clear()
    }
}

private fun HedgeRulesEntity.toDomain() = HedgeRules(
    lowerBandBp = lowerBandBp,
    upperBandBp = upperBandBp,
    targetBp = targetBp,
    rebalanceTriggerBp = rebalanceTriggerBp,
    maintenanceFloorPct = maintenanceFloorPct,
    maintenanceBasePct = maintenanceBasePct,
    defaultContractCode = defaultContractCode,
    reserveRatioBp = reserveRatioBp,
    sellCapBp = sellCapBp,
    sellSymbol = sellSymbol,
    optionThreeMaxBp = optionThreeMaxBp,
    defaultBuySymbol = defaultBuySymbol,
    reserveMultipleTimes100 = reserveMultipleTimes100,
    reserveTargetBp = reserveTargetBp,
    withdrawTriggerPct = withdrawTriggerPct,
    resetSellBelowTargetBp = resetSellBelowTargetBp,
    resetSellAtTargetBp = resetSellAtTargetBp,
    shortProfitRewardPct = shortProfitRewardPct,
    selectedRatioPresetId = selectedRatioPresetId,
    selectedWithdrawPresetId = selectedWithdrawPresetId
)

private fun HedgeRules.toEntity() = HedgeRulesEntity(
    id = HedgeRulesEntity.SINGLE_ROW_ID,
    lowerBandBp = lowerBandBp,
    upperBandBp = upperBandBp,
    targetBp = targetBp,
    rebalanceTriggerBp = rebalanceTriggerBp,
    maintenanceFloorPct = maintenanceFloorPct,
    maintenanceBasePct = maintenanceBasePct,
    defaultContractCode = defaultContractCode,
    reserveRatioBp = reserveRatioBp,
    sellCapBp = sellCapBp,
    sellSymbol = sellSymbol,
    optionThreeMaxBp = optionThreeMaxBp,
    defaultBuySymbol = defaultBuySymbol,
    reserveMultipleTimes100 = reserveMultipleTimes100,
    reserveTargetBp = reserveTargetBp,
    withdrawTriggerPct = withdrawTriggerPct,
    resetSellBelowTargetBp = resetSellBelowTargetBp,
    resetSellAtTargetBp = resetSellAtTargetBp,
    shortProfitRewardPct = shortProfitRewardPct,
    selectedRatioPresetId = selectedRatioPresetId,
    selectedWithdrawPresetId = selectedWithdrawPresetId
)
