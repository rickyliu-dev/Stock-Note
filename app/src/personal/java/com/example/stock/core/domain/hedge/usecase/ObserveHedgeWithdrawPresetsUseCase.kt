package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.model.HedgeWithdrawPresetState
import com.example.stock.core.domain.hedge.repository.HedgeRulesRepository
import com.example.stock.core.domain.hedge.repository.HedgeWithdrawPresetRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

/** 出金門檻預設組清單和目前選中的那一組（選的那組被刪掉時當作沒有選） */
class ObserveHedgeWithdrawPresetsUseCase @Inject constructor(
    private val presetRepository: HedgeWithdrawPresetRepository,
    private val rulesRepository: HedgeRulesRepository
) {
    operator fun invoke(): Flow<HedgeWithdrawPresetState> =
        combine(presetRepository.observeAll(), rulesRepository.observe()) { presets, rules ->
            HedgeWithdrawPresetState(
                presets = presets,
                selectedId = rules.selectedWithdrawPresetId?.takeIf { id -> presets.any { it.id == id } },
                rules = rules
            )
        }
}
