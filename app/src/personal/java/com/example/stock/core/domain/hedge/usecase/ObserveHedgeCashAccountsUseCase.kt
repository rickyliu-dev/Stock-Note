package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.calc.HedgeCashAccountCalculator
import com.example.stock.core.domain.hedge.model.HedgeCashAccountRow
import com.example.stock.core.domain.hedge.repository.HedgeCashAccountConfigRepository
import com.example.stock.core.domain.hedge.repository.SpotHoldingsSource
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** 現金帳戶頁的清單：所有帳戶、目前現金、有沒有勾選、不能勾的原因（卡 29） */
class ObserveHedgeCashAccountsUseCase @Inject constructor(
    private val spotHoldingsSource: SpotHoldingsSource,
    private val configRepository: HedgeCashAccountConfigRepository
) {

    operator fun invoke(): Flow<List<HedgeCashAccountRow>> = combine(
        spotHoldingsSource.observeAccounts(),
        spotHoldingsSource.observeCashBalances(),
        configRepository.observeAll()
    ) { accounts, balances, configs ->
        HedgeCashAccountCalculator.rows(accounts, balances, configs)
    }
}
