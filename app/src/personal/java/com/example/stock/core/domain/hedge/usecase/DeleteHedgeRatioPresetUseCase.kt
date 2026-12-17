package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.repository.HedgeRatioPresetRepository
import javax.inject.Inject

/**
 * 刪除空單比例預設組。規則參數的三個比例不動（刪掉選中的那組時，計算仍用現在的比例），
 * 只是之後讀到的選中組變成沒有選（見 [ObserveHedgeRatioPresetsUseCase]），下次儲存規則時清掉。
 */
class DeleteHedgeRatioPresetUseCase @Inject constructor(
    private val presetRepository: HedgeRatioPresetRepository
) {
    suspend operator fun invoke(id: Long) {
        presetRepository.delete(id)
    }
}
