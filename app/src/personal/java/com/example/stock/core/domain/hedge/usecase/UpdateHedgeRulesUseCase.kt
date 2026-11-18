package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.repository.HedgeRulesRepository
import javax.inject.Inject

/** 修改避險規則參數，含驗證 */
class UpdateHedgeRulesUseCase @Inject constructor(
    private val rulesRepository: HedgeRulesRepository
) {

    /** @throws HedgeInputException 參數之間的大小關係不對 */
    suspend operator fun invoke(rules: HedgeRules) {
        if (rules.lowerBandBp <= 0L) throw HedgeInputException("區間下限要大於 0%")
        if (rules.lowerBandBp >= rules.targetBp) throw HedgeInputException("區間下限要小於目標")
        if (rules.targetBp >= rules.upperBandBp) throw HedgeInputException("目標要小於區間上限")
        if (rules.rebalanceTriggerBp <= 0L) throw HedgeInputException("觸發幅度要大於 0%")
        if (rules.maintenanceFloorPct <= 0L) throw HedgeInputException("維持率下限要大於 0%")
        if (rules.maintenanceFloorPct >= rules.maintenanceBasePct) {
            throw HedgeInputException("維持率下限要小於基準")
        }
        if (rules.defaultContractCode.isBlank()) throw HedgeInputException("請選擇預設契約")
        rulesRepository.save(rules)
    }
}
