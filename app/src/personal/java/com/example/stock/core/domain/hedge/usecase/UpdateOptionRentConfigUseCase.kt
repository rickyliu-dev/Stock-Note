package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.OptionRentConfig
import com.example.stock.core.domain.hedge.repository.OptionRentConfigRepository
import javax.inject.Inject

/** 改選擇權收租的參數（卡 57）：每點金額 > 0，距離與虧損佔比 1–10000 bp，可花比例 0–10000 bp，取利倍數 > 0 */
class UpdateOptionRentConfigUseCase @Inject constructor(
    private val repository: OptionRentConfigRepository
) {

    suspend operator fun invoke(config: OptionRentConfig) {
        if (config.pointValue <= 0L) throw HedgeInputException("每點金額要大於 0")
        if (config.strikeDistanceBp !in 1L..10_000L) throw HedgeInputException("履約價距離幅度要在 0.01%～100% 之間")
        if (config.lossShareBp !in 1L..10_000L) throw HedgeInputException("虧損佔比上限要在 0.01%～100% 之間")
        if (config.takeProfitMultipleTimes100 <= 0L) throw HedgeInputException("取利倍數要大於 0")
        if (config.spendBp !in 0L..10_000L) throw HedgeInputException("可花比例要在 0%～100% 之間")
        repository.save(config)
    }
}
