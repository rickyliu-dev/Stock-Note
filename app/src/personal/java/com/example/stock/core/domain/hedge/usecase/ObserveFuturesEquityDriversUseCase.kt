package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.calc.FuturesValuationCalculator
import com.example.stock.core.domain.hedge.calc.MaintenanceEstimateCalculator
import com.example.stock.core.domain.hedge.model.FuturesEquityDrivers
import com.example.stock.core.domain.hedge.repository.FuturesCashTransferRepository
import com.example.stock.core.domain.hedge.repository.FuturesContractSpecRepository
import com.example.stock.core.domain.hedge.repository.FuturesManualPriceRepository
import com.example.stock.core.domain.hedge.repository.FuturesPositionRepository
import com.example.stock.core.domain.hedge.repository.FuturesQuoteRepository
import com.example.stock.core.domain.hedge.repository.OptionSpreadRepository
import com.example.stock.core.domain.hedge.repository.SpotHoldingsSource
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * 估算維持率用的期貨累計損益與淨入金（2026-12-17）。
 * 輸入本週維持率時存一份快照，之後週檢視頁用「現在 − 快照」推算權益數變了多少。
 * 損益和期貨部位頁一樣用 [FuturesValuationCalculator] 算，兩邊數字一致。
 */
class ObserveFuturesEquityDriversUseCase @Inject constructor(
    private val positionRepository: FuturesPositionRepository,
    private val specRepository: FuturesContractSpecRepository,
    private val manualPriceRepository: FuturesManualPriceRepository,
    private val spotHoldingsSource: SpotHoldingsSource,
    private val futuresQuoteRepository: FuturesQuoteRepository,
    private val optionSpreadRepository: OptionSpreadRepository,
    private val transferRepository: FuturesCashTransferRepository
) {

    operator fun invoke(): Flow<FuturesEquityDrivers> {
        val valuationsFlow = combine(
            positionRepository.observeAll(),
            specRepository.observeAll(),
            manualPriceRepository.observeAll(),
            spotHoldingsSource.observeQuotePrices(),
            futuresQuoteRepository.observeAll()
        ) { positions, specs, manualPrices, quotePrices, autoQuotes ->
            FuturesValuationCalculator.valuate(positions, specs, manualPrices, quotePrices, autoQuotes)
        }
        return combine(
            valuationsFlow,
            optionSpreadRepository.observeAll(),
            transferRepository.observeAll()
        ) { valuations, spreads, transfers ->
            FuturesEquityDrivers(
                totalPnl = MaintenanceEstimateCalculator.totalPnl(valuations, spreads),
                netTransfers = MaintenanceEstimateCalculator.netTransfers(transfers),
                spreads = spreads
            )
        }
    }
}
