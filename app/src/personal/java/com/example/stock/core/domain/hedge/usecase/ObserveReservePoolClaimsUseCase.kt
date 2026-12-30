package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.calc.OptionIncomeAllocationCalculator
import com.example.stock.core.domain.hedge.calc.OptionSpreadCalculator
import com.example.stock.core.domain.hedge.model.OptionSpreadRow
import com.example.stock.core.domain.hedge.model.ReservePoolClaims
import com.example.stock.core.domain.hedge.repository.HedgeClock
import com.example.stock.core.domain.hedge.repository.OptionIncomeTransferRepository
import com.example.stock.core.domain.hedge.repository.OptionRentConfigRepository
import com.example.stock.core.domain.hedge.repository.OptionSpreadRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * 備用金池裡已經有用途的收租錢（2026-12-30）：還沒花的可花和未平倉的預留金。
 * 和可用資金頁用同一份 [OptionIncomeAllocationCalculator]，兩邊數字一致。
 */
class ObserveReservePoolClaimsUseCase @Inject constructor(
    private val spreadRepository: OptionSpreadRepository,
    private val configRepository: OptionRentConfigRepository,
    private val transferRepository: OptionIncomeTransferRepository,
    private val clock: HedgeClock
) {

    operator fun invoke(): Flow<ReservePoolClaims> = combine(
        spreadRepository.observeAll(),
        configRepository.observe(),
        transferRepository.observeAll()
    ) { spreads, config, transfers ->
        val rows = spreads.map { OptionSpreadRow(it, OptionSpreadCalculator.figures(it, config.pointValue)) }
        val allocation = OptionIncomeAllocationCalculator.allocate(rows, transfers, config, clock.today().year)
        ReservePoolClaims(unspent = maxOf(0L, allocation.spendOwed), reserved = allocation.reserved)
    }.distinctUntilChanged()
}
