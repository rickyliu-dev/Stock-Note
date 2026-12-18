package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.calc.HedgeRatioValidator
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.repository.HedgeRatioPresetRepository
import com.example.stock.core.domain.hedge.repository.HedgeRulesRepository
import com.example.stock.core.domain.hedge.repository.HedgeWithdrawPresetRepository
import javax.inject.Inject

/**
 * 修改避險規則參數，含驗證。
 *
 * 空單比例預設組（2026-12-17）：有選中某一組時，三個比例（區間下限、目標、區間上限）一起存回那一組，
 * 兩邊保持一致；選的那組已經被刪掉就改成沒有選。
 * 出金門檻預設組（2026-12-18）同樣做法：有選中某一組時，維持率下限、基準、出金門檻一起存回那一組。
 */
class UpdateHedgeRulesUseCase @Inject constructor(
    private val rulesRepository: HedgeRulesRepository,
    private val presetRepository: HedgeRatioPresetRepository,
    private val withdrawPresetRepository: HedgeWithdrawPresetRepository
) {

    /** @throws HedgeInputException 參數之間的大小關係不對 */
    suspend operator fun invoke(rules: HedgeRules) {
        HedgeRatioValidator.validate(rules.lowerBandBp, rules.targetBp, rules.upperBandBp)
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

        val selected = rules.selectedRatioPresetId?.let { presetRepository.getById(it) }
        if (selected != null && !selected.matches(rules)) {
            presetRepository.update(
                selected.copy(
                    lowerBandBp = rules.lowerBandBp,
                    targetBp = rules.targetBp,
                    upperBandBp = rules.upperBandBp
                )
            )
        }
        val selectedWithdraw = rules.selectedWithdrawPresetId?.let { withdrawPresetRepository.getById(it) }
        if (selectedWithdraw != null && !selectedWithdraw.matches(rules)) {
            withdrawPresetRepository.update(
                selectedWithdraw.copy(
                    maintenanceFloorPct = rules.maintenanceFloorPct,
                    maintenanceBasePct = rules.maintenanceBasePct,
                    withdrawTriggerPct = rules.withdrawTriggerPct
                )
            )
        }
        rulesRepository.save(
            rules.copy(
                sellSymbol = rules.sellSymbol.trim().uppercase(),
                defaultBuySymbol = rules.defaultBuySymbol.trim().uppercase(),
                selectedRatioPresetId = selected?.id,
                selectedWithdrawPresetId = selectedWithdraw?.id
            )
        )
    }
}
