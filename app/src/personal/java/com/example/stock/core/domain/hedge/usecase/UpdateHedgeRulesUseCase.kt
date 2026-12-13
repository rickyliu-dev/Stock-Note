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
        if (rules.reserveRatioBp !in 0L..10_000L) throw HedgeInputException("備用金保留水位要在 0% 到 100% 之間")
        if (rules.sellCapBp !in 1L..10_000L) throw HedgeInputException("賣出上限要大於 0%，最多 100%")
        if (rules.sellSymbol.isBlank()) throw HedgeInputException("請輸入可賣出補資金的標的代號")
        if (rules.optionThreeMaxBp !in 1L..10_000L) throw HedgeInputException("選擇 3 開放門檻要大於 0%，最多 100%")
        if (rules.defaultBuySymbol.isBlank()) throw HedgeInputException("請輸入選擇 2 預設的買進標的代號")
        if (rules.reserveMultipleTimes100 <= 0L) throw HedgeInputException("T 倍數要大於 0")
        // 卡 53（資金規則 v1.0）：下限 < 基準 < 出金門檻；三個比例都在 0.01%～100%
        if (rules.withdrawTriggerPct <= rules.maintenanceBasePct) {
            throw HedgeInputException("出金門檻要大於基準")
        }
        if (rules.reserveTargetBp !in 1L..10_000L) throw HedgeInputException("備用金池目標要大於 0%，最多 100%")
        if (rules.resetSellBelowTargetBp !in 1L..10_000L) throw HedgeInputException("未達目標的重置賣出比例要大於 0%，最多 100%")
        if (rules.resetSellAtTargetBp !in 1L..10_000L) throw HedgeInputException("已達目標的重置賣出比例要大於 0%，最多 100%")
        if (rules.shortProfitRewardPct !in 0L..100L) throw HedgeInputException("空單取利獎勵比例要在 0% 到 100% 之間")
        rulesRepository.save(
            rules.copy(
                sellSymbol = rules.sellSymbol.trim().uppercase(),
                defaultBuySymbol = rules.defaultBuySymbol.trim().uppercase()
            )
        )
    }
}
