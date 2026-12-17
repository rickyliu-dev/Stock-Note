package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.model.HedgeRatioPresetState
import com.example.stock.core.domain.hedge.repository.HedgeRatioPresetRepository
import com.example.stock.core.domain.hedge.repository.HedgeRulesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

/** 空單比例預設組清單和目前選中的那一組（選的那組被刪掉時當作沒有選） */
class ObserveHedgeRatioPresetsUseCase @Inject constructor(
    private val presetRepository: HedgeRatioPresetRepository,
    private val rulesRepository: HedgeRulesRepository
) {
    operator fun invoke(): Flow<HedgeRatioPresetState> =
        combine(presetRepository.observeAll(), rulesRepository.observe()) { presets, rules ->
            HedgeRatioPresetState(
                presets = presets,
                selectedId = rules.selectedRatioPresetId?.takeIf { id -> presets.any { it.id == id } },
                rules = rules
            )
        }
}
