package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.repository.HedgeWithdrawPresetRepository
import javax.inject.Inject

/**
 * 刪除出金門檻預設組。規則參數的三個維持率數字不動（刪掉選中的那組時，計算仍用現在的數字），
 * 只是之後讀到的選中組變成沒有選（見 [ObserveHedgeWithdrawPresetsUseCase]），下次儲存規則時清掉。
 */
class DeleteHedgeWithdrawPresetUseCase @Inject constructor(
    private val presetRepository: HedgeWithdrawPresetRepository
) {
    suspend operator fun invoke(id: Long) {
        presetRepository.delete(id)
    }
}
