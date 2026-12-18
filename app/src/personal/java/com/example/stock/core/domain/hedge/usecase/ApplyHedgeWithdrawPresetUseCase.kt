package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.repository.HedgeRulesRepository
import com.example.stock.core.domain.hedge.repository.HedgeWithdrawPresetRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * 切換出金門檻預設組（2026-12-18）：把那一組的維持率下限、基準、出金門檻複製到規則參數，並記下選中的是哪一組。
 * 空單比例、X% 獎勵比例等其他規則不動；已記錄的維持率、出金也不會改，只影響之後的計算。
 */
class ApplyHedgeWithdrawPresetUseCase @Inject constructor(
    private val presetRepository: HedgeWithdrawPresetRepository,
    private val rulesRepository: HedgeRulesRepository
) {

    /** @throws HedgeInputException 這一組已經被刪掉 */
    suspend operator fun invoke(presetId: Long) {
        val preset = presetRepository.getById(presetId) ?: throw HedgeInputException("找不到這一組，可能已經刪掉了")
        val rules = rulesRepository.observe().first()
        rulesRepository.save(
            rules.copy(
                maintenanceFloorPct = preset.maintenanceFloorPct,
                maintenanceBasePct = preset.maintenanceBasePct,
                withdrawTriggerPct = preset.withdrawTriggerPct,
                selectedWithdrawPresetId = preset.id
            )
        )
    }
}
