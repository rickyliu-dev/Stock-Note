package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.calc.OptionRentOverviewBuilder
import com.example.stock.core.domain.hedge.model.OptionRentOverview
import com.example.stock.core.domain.hedge.repository.OptionIncomeTransferRepository
import com.example.stock.core.domain.hedge.repository.OptionRentConfigRepository
import com.example.stock.core.domain.hedge.repository.OptionSpreadRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * 選擇權收租頁的資料（卡 57）：價差、設定、提領回補，加上週檢視頁的避險基礎與未平倉期貨多單名目（長方名目）。
 * 長方名目和週檢視頁用同一份計算，兩邊數字一致。
 */
class ObserveOptionRentUseCase @Inject constructor(
    private val spreadRepository: OptionSpreadRepository,
    private val configRepository: OptionRentConfigRepository,
    private val transferRepository: OptionIncomeTransferRepository,
    private val observeHedgeOverview: ObserveHedgeOverviewUseCase
) {

    operator fun invoke(): Flow<OptionRentOverview> {
        val longNotional = observeHedgeOverview()
            .map { it.baseValue + it.notional.grossLong }
            .distinctUntilChanged()
        return combine(
            spreadRepository.observeAll(),
            configRepository.observe(),
            transferRepository.observeAll(),
            longNotional
        ) { spreads, config, transfers, long ->
            OptionRentOverviewBuilder.build(spreads, config, transfers, long)
        }
    }
}
