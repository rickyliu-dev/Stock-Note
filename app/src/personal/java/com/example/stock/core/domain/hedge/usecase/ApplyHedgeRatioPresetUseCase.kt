package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.repository.HedgeRatioPresetRepository
import com.example.stock.core.domain.hedge.repository.HedgeRulesRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * 切換空單比例預設組：把那一組的三個比例複製到規則參數，並記下選中的是哪一組。
 * 其他規則參數（維持率、X% 獎勵比例等）不動；已記錄的再平衡、快照也不會改，只影響之後的計算。
 */
class ApplyHedgeRatioPresetUseCase @Inject constructor(
    private val presetRepository: HedgeRatioPresetRepository,
    private val rulesRepository: HedgeRulesRepository
) {

    /** @throws HedgeInputException 這一組已經被刪掉 */
    suspend operator fun invoke(presetId: Long) {
        val preset = presetRepository.getById(presetId) ?: throw HedgeInputException("找不到這一組，可能已經刪掉了")
        val rules = rulesRepository.observe().first()
        rulesRepository.save(
            rules.copy(
                lowerBandBp = preset.lowerBandBp,
                targetBp = preset.targetBp,
                upperBandBp = preset.upperBandBp,
                selectedRatioPresetId = preset.id
            )
        )
    }
}
