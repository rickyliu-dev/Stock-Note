package com.example.stock.core.domain.hedge.fake

import com.example.stock.core.domain.hedge.model.HedgeCashBalance
import com.example.stock.core.domain.hedge.repository.HedgeCashBalanceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeHedgeCashBalanceRepository : HedgeCashBalanceRepository {
    val balance = MutableStateFlow<HedgeCashBalance?>(null)

    override fun observe(): Flow<HedgeCashBalance?> = balance

    override suspend fun save(balance: HedgeCashBalance) {
        this.balance.value = balance
    }
}
