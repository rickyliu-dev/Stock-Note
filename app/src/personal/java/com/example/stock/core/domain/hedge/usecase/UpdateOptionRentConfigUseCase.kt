package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.OptionRentConfig
import com.example.stock.core.domain.hedge.repository.OptionRentConfigRepository
import javax.inject.Inject

/** 改選擇權收租的參數（卡 57）：每點金額 > 0，三個比例 1–10000 bp（提領比例可以是 0） */
class UpdateOptionRentConfigUseCase @Inject constructor(
    private val repository: OptionRentConfigRepository
) {

    suspend operator fun invoke(config: OptionRentConfig) {
        if (config.pointValue <= 0L) throw HedgeInputException("每點金額要大於 0")
        if (config.strikeDistanceBp !in 1L..10_000L) throw HedgeInputException("履約價距離幅度要在 0.01%～100% 之間")
        if (config.lossShareBp !in 1L..10_000L) throw HedgeInputException("虧損佔比上限要在 0.01%～100% 之間")
        if (config.withdrawBp !in 0L..10_000L) throw HedgeInputException("提領比例要在 0%～100% 之間")
        repository.save(config)
    }
}
