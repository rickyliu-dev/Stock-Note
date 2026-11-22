package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.calc.FuturesValuationCalculator
import com.example.stock.core.domain.hedge.model.FuturesPositionValuation
import com.example.stock.core.domain.hedge.repository.FuturesContractSpecRepository
import com.example.stock.core.domain.hedge.repository.FuturesManualPriceRepository
import com.example.stock.core.domain.hedge.repository.FuturesPositionRepository
import com.example.stock.core.domain.hedge.repository.FuturesQuoteRepository
import com.example.stock.core.domain.hedge.repository.SpotHoldingsSource
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** 期貨部位頁的資料：所有部位（未平倉＋已平倉）加上現價、名目與損益 */
class ObserveFuturesPositionsUseCase @Inject constructor(
    private val positionRepository: FuturesPositionRepository,
    private val specRepository: FuturesContractSpecRepository,
    private val manualPriceRepository: FuturesManualPriceRepository,
    private val spotHoldingsSource: SpotHoldingsSource,
    private val futuresQuoteRepository: FuturesQuoteRepository
) {

    operator fun invoke(): Flow<List<FuturesPositionValuation>> = combine(
        positionRepository.observeAll(),
        specRepository.observeAll(),
        manualPriceRepository.observeAll(),
        spotHoldingsSource.observeQuotePrices(),
        futuresQuoteRepository.observeAll()
    ) { positions, specs, manualPrices, quotePrices, autoQuotes ->
        FuturesValuationCalculator.valuate(positions, specs, manualPrices, quotePrices, autoQuotes)
    }
}
