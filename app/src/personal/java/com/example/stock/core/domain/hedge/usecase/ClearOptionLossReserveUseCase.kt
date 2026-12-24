package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.model.OptionReserveClear
import com.example.stock.core.domain.hedge.repository.HedgeClock
import com.example.stock.core.domain.hedge.repository.OptionReserveClearRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 虧損準備歸零（2026-12-24 Ricky：不再留虧損準備，舊的餘額直接歸零）：把現在的餘額記成一筆歸零紀錄。
 * 餘額是 0 或負數時不記：負數代表虧損比留存多，要留著提醒。連按兩次只會記一筆。
 */
class ClearOptionLossReserveUseCase @Inject constructor(
    private val observeOptionRent: ObserveOptionRentUseCase,
    private val repository: OptionReserveClearRepository,
    private val clock: HedgeClock
) {
    private val mutex = Mutex()

    suspend operator fun invoke() {
        mutex.withLock {
            val balance = observeOptionRent().first().allocation.lossReserveBalance
            if (balance > 0L) repository.add(OptionReserveClear(date = clock.today(), amount = balance))
        }
    }
}
