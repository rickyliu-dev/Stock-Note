package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.OptionExpiryKind
import com.example.stock.core.domain.hedge.model.OptionRentConfig
import com.example.stock.core.domain.hedge.repository.OptionRentConfigRepository
import javax.inject.Inject

/** 改選擇權收租的參數（卡 57）：每點金額 > 0，距離與虧損佔比 1–10000 bp，取利倍數 > 0，取利可花比例 0–10000 bp，收租留存＋買回 ≤ 10000 bp，捐款目標 ≥ 0，履約價間距 > 0，捐款起始年 2000–2100 或不填，每口手續費 ≥ 0 */
class UpdateOptionRentConfigUseCase @Inject constructor(
    private val repository: OptionRentConfigRepository
) {

    suspend operator fun invoke(config: OptionRentConfig) {
        if (config.pointValue <= 0L) throw HedgeInputException("每點金額要大於 0")
        if (config.strikeDistanceBp !in 1L..10_000L) throw HedgeInputException("履約價距離幅度要在 0.01%～100% 之間")
        if (config.lossShareBp !in 1L..10_000L) throw HedgeInputException("虧損佔比上限要在 0.01%～100% 之間")
        if (config.takeProfitMultipleTimes100 <= 0L) throw HedgeInputException("取利倍數要大於 0")
        if (config.takeProfitSpendBp !in 0L..10_000L) throw HedgeInputException("取利可花比例要在 0%～100% 之間")
        if (config.rentKeepBp < 0L || config.rentBuyBackBp < 0L || config.rentSpendBp < 0L) {
            throw HedgeInputException("收租留存和買回比例加起來要在 0%～100% 之間")
        }
        if (config.donationYearlyTarget < 0L) throw HedgeInputException("每年捐款目標不能是負數")
        if (config.strikeIntervalPoints <= 0L) throw HedgeInputException("履約價間距要大於 0")
        config.donationStartYear?.let {
            if (it !in 2000..2100) throw HedgeInputException("捐款起始年要填西元年，例如 2027")
        }
        if (OptionExpiryKind.entries.any { config.feePerLot(it) < 0L }) throw HedgeInputException("每口手續費不能是負數")
        repository.save(config)
    }
}
